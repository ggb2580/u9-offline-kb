<script setup>
import { ref, computed, nextTick, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { streamAgui, getAiPublicConfig } from '../api/agui'
import { feedbackApi, chatFileApi, chatSessionApi, fetchPreviewBlob, revokePreviewBlob } from '../api'
import { approvalApi, agentApi } from '../api'
import AiWidget from '../components/AiWidget.vue'

const router = useRouter()
const STORE_KEY = 'kb_ai_sessions'

const sessions = ref([])
const sessionKeepCount = ref(0)
const currentId = ref(null)
const input = ref('')
const generatingIds = ref(new Set())
const abortControllers = new Map()
const generating = computed(() => generatingIds.value.has(currentId.value))
function markGenerating(id) { const s = new Set(generatingIds.value); s.add(id); generatingIds.value = s }
function unmarkGenerating(id) { const s = new Set(generatingIds.value); s.delete(id); generatingIds.value = s }
const messageList = ref(null)
const inputEl = ref(null)
const fileInputEl = ref(null)
const attachments = ref([])
const ATTACH_UPLOAD_ENABLED = true
const ACCEPT_FILES = '.pdf,.doc,.docx,.xls,.xlsx,.csv,.md,.txt,.png,.jpg,.jpeg,.gif,.webp'
const sideCollapsed = ref(false)
const sourcePreview = ref(null)
const filePreview = ref(null)
const dragOver = ref(false)
const showAllSessions = ref(false)
const renamingId = ref(null)
const renameText = ref('')

const modeLabel = ref('智能问答')
const approvalDialog = ref(null)
const approvalBusy = ref(false)
const modeTip = ref('正在连接智能体服务…')
const embeddingDegraded = ref(false)

const toolCatalog = ref([])
const showToolPanel = ref(false)
const collapsedSteps = ref({})
function toggleStep(msgId, stepId) {
  const key = msgId + ':' + stepId
  collapsedSteps.value = { ...collapsedSteps.value, [key]: !collapsedSteps.value[key] }
}
async function loadTools() {
  try { toolCatalog.value = await agentApi.tools() || [] } catch (e) { toolCatalog.value = [] }
}

const quickQuestions = [
  '采购订单的流程是怎样的？',
  '怎么查询统计报表？',
  '费用报销如何操作？'
]

const current = computed(() => sessions.value.find(s => s.id === currentId.value) || null)
const messages = computed(() => current.value ? current.value.messages : [])
const msgQuery = ref('')
const msgMatches = computed(() => {
  const kw = msgQuery.value.trim().toLowerCase()
  if (!kw) return []
  return messages.value.filter(m => String(m.content || '').toLowerCase().includes(kw))
})
function jumpToMessage(id) {
  const el = document.getElementById('uq_' + id)
  if (el && el.scrollIntoView) el.scrollIntoView({ behavior: 'smooth', block: 'center' })
}
function exportSession() {
  const s = current.value
  if (!s) return
  const lines = ['# ' + (s.title || 'AI 会话'), '', '导出时间：' + new Date().toLocaleString(), '']
  for (const m of (s.messages || [])) {
    lines.push('## ' + (m.role === 'user' ? '用户' : '助手'))
    lines.push('')
    lines.push(String(m.content || ''))
    lines.push('')
  }
  const blob = new Blob([lines.join('\n')], { type: 'text/markdown;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = (s.title || 'ai-session').replace(/[\\/:*?"<>|]/g, '_') + '.md'
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
const hasMessages = computed(() => messages.value.length > 0)
const userQuestions = computed(() => messages.value.filter(m => m.role === 'user'))

const sessionTime = (s) => {
  const last = s.messages && s.messages.length ? s.messages[s.messages.length - 1].time : 0
  return last || s.createdAt || Date.now()
}
const sortedSessions = computed(() => sessions.value.slice().sort((a, b) => sessionTime(b) - sessionTime(a)))
const SIDE_LIMIT = 6
const sessionQuery = ref('')
const filteredSessions = computed(() => {
  const kw = sessionQuery.value.trim().toLowerCase()
  if (!kw) return sortedSessions.value
  return sortedSessions.value.filter(s => (s.title || '').toLowerCase().includes(kw))
})
const visibleSessions = computed(() => showAllSessions.value ? filteredSessions.value : filteredSessions.value.slice(0, SIDE_LIMIT))
const hiddenCount = computed(() => Math.max(0, filteredSessions.value.length - SIDE_LIMIT))

function timeAgo(ts) {
  const diff = Date.now() - Number(ts || 0)
  const min = Math.floor(diff / 60000)
  if (min < 1) return '刚刚'
  if (min < 60) return min + '分钟前'
  const h = Math.floor(min / 60)
  if (h < 24) return h + '小时前'
  const d = Math.floor(h / 24)
  if (d < 7) return d + '天前'
  const dt = new Date(Number(ts))
  return (dt.getMonth() + 1) + '月' + dt.getDate() + '日'
}

function toggleSide() {
  sideCollapsed.value = !sideCollapsed.value
  try { localStorage.setItem('kb_ai_side_collapsed', sideCollapsed.value ? '1' : '0') } catch (e) { void e }
}

function startRename(s, event) {
  event.stopPropagation()
  renamingId.value = s.id
  renameText.value = s.title
  nextTick(() => { if (inputEl.value) inputEl.value.blur() })
}

function commitRename(s) {
  if (renamingId.value !== s.id) return
  const t = renameText.value.trim()
  if (t) s.title = t
  renamingId.value = null
  scheduleSync(s)
  save()
}

function cancelRename() { renamingId.value = null }

function localLoad() {
  try {
    const raw = localStorage.getItem(STORE_KEY)
    const arr = raw ? JSON.parse(raw) : []
    sessions.value = Array.isArray(arr) ? arr : []
  } catch (e) {
    sessions.value = []
  }
}

async function load() {
  localLoad()
  try { sideCollapsed.value = localStorage.getItem('kb_ai_side_collapsed') === '1' } catch (e) { void e }
  try {
    const remote = await chatSessionApi.list()
    if (Array.isArray(remote)) {
      if (remote.length) {
        sessions.value = remote
        localStorage.setItem(STORE_KEY, JSON.stringify(sessions.value))
      } else if (sessions.value.length) {
        for (const s of sessions.value) {
          try { await chatSessionApi.save(s) } catch (e) { void e }
        }
      }
    }
  } catch (e) {
    void e
  }
  if (sessions.value.length) {
    currentId.value = sortedSessions.value[0].id
    scrollToBottom()
  }
}

let syncTimer = null
const syncPending = new Map()
function scheduleSync(session) {
  if (!session) return
  syncPending.set(session.id, session)
  if (syncTimer) clearTimeout(syncTimer)
  syncTimer = setTimeout(() => {
    syncTimer = null
    const items = Array.from(syncPending.values())
    syncPending.clear()
    for (const s of items) {
      chatSessionApi.save(s).catch(() => {})
    }
  }, 600)
}

function save() {
  try {
    const keep = Number(sessionKeepCount.value) || 0
    if (keep > 0 && sessions.value.length > keep) {
      const trimmed = sessions.value.slice().sort((a, b) => (b.updatedAt || b.createdAt || 0) - (a.updatedAt || a.createdAt || 0)).slice(0, keep)
      const keepIds = new Set(trimmed.map(s => s.id))
      sessions.value = sessions.value.filter(s => keepIds.has(s.id))
      if (currentId.value && !keepIds.has(currentId.value)) {
        currentId.value = sessions.value.length ? sessions.value[0].id : null
      }
      chatSessionApi.trim(keep).catch(() => {})
    }
    localStorage.setItem(STORE_KEY, JSON.stringify(sessions.value))
  } catch (e) {
    void e
  }
  scheduleSync(current.value)
}

function newSession() {
  const s = { id: 's_' + Date.now(), title: '新会话', createdAt: Date.now(), messages: [] }
  sessions.value.push(s)
  currentId.value = s.id
  showAllSessions.value = false
  save()
  nextTick(() => inputEl.value && inputEl.value.focus())
}

function deleteSession(id, event) {
  event.stopPropagation()
  const ctrl = abortControllers.get(id)
  if (ctrl) ctrl.abort()
  abortControllers.delete(id)
  unmarkGenerating(id)
  sessions.value = sessions.value.filter(s => s.id !== id)
  if (currentId.value === id) currentId.value = sortedSessions.value.length ? sortedSessions.value[0].id : null
  syncPending.delete(id)
  chatSessionApi.remove(id).catch(() => {})
  save()
}

function switchSession(id) {
  if (id === currentId.value) return
  currentId.value = id
  nextTick(scrollToBottom)
}

function scrollToBottom() {
  nextTick(() => {
    requestAnimationFrame(() => {
      requestAnimationFrame(() => {
        if (messageList.value) messageList.value.scrollTop = messageList.value.scrollHeight
      })
    })
  })
}

function questionLabel(m) {
  const base = String(m.content || '').replace(/\s+/g, ' ').trim()
  if (base) return base
  if (m.files && m.files.length) return '文件：' + m.files.map(f => f.name).join('、')
  return '（空问题）'
}

function scrollToQuestion(id) {
  const box = messageList.value
  const node = box && box.querySelector('#uq_' + id)
  if (!box || !node) return
  const top = node.offsetTop - box.offsetTop - 16
  box.scrollTo({ top, behavior: 'smooth' })
}

function titleFrom(text) {
  const t = String(text || '').replace(/\s+/g, ' ').trim()
  return t.length > 18 ? t.slice(0, 18) + '…' : t
}

const slashCommands = [
  { cmd: '/kb', label: '知识库检索', desc: '在我的知识库里查资料', text: '帮我在知识库中查找：' },
  { cmd: '/calc', label: '数学计算', desc: '算数/公式', text: '帮我计算：' },
  { cmd: '/chart', label: '数据图表', desc: '用图表展示数据', text: '用图表展示以下数据：' },
  { cmd: '/file', label: '文件操作', desc: '读写/列出 upload 文件', text: '帮我列出 upload 目录下的文件' },
  { cmd: '/web', label: '联网搜索', desc: '搜索外部信息', text: '帮我搜索：' },
  { cmd: '/tool', label: '查看工具', desc: '打开工具目录', text: '' }
]
const slashOpen = ref(false)
const slashMatches = computed(() => {
  const v = input.value.trim()
  if (!v.startsWith('/')) return []
  return slashCommands.filter(c => c.cmd.startsWith(v.toLowerCase()))
})
function onSlashSelect(c) {
  if (c.cmd === '/tool') { showToolPanel.value = true; input.value = ''; slashOpen.value = false; return }
  input.value = c.text
  slashOpen.value = false
  nextTick(() => inputEl.value && inputEl.value.focus())
}
function onInputChange() {
  slashOpen.value = input.value.trim().startsWith('/')
}

function onKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    onInputChange()
    if (slashOpen.value && slashMatches.value.length) return
    send()
  }
  if (event.key === 'Escape') { slashOpen.value = false }
}

function fileKind(name) {
  const ext = String(name || '').split('.').pop().toLowerCase()
  if (['pdf'].includes(ext)) return { label: 'PDF', cls: 'pdf' }
  if (['doc', 'docx'].includes(ext)) return { label: 'W', cls: 'word' }
  if (['xls', 'xlsx', 'csv'].includes(ext)) return { label: 'X', cls: 'excel' }
  if (['png', 'jpg', 'jpeg', 'gif', 'webp'].includes(ext)) return { label: 'IMG', cls: 'image' }
  if (['md', 'txt'].includes(ext)) return { label: 'TXT', cls: 'text' }
  return { label: 'FILE', cls: 'other' }
}

function formatSize(bytes) {
  const n = Number(bytes || 0)
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}

function pickFiles() {
  if (generating.value || !fileInputEl.value) return
  fileInputEl.value.click()
}

function onFilesPicked(event) {
  const files = Array.from(event.target.files || [])
  for (const file of files) {
    const kind = fileKind(file.name)
    attachments.value.push({
      id: 'f_' + Date.now() + '_' + Math.random().toString(36).slice(2, 6),
      name: file.name,
      size: file.size,
      kind: kind.cls,
      label: kind.label,
      file: file,
      status: 'local'
    })
  }
  event.target.value = ''
}

function removeAttachment(id) {
  attachments.value = attachments.value.filter(a => a.id !== id)
}

async function uploadAttachments(list, sessionId) {
  if (!list.length) return []
  const body = await chatFileApi.upload(list.map(a => a.file), sessionId)
  if (!Array.isArray(body)) return []
  return body
}

function previewUrl(docId) {
  return `/files/preview/doc/${docId}`
}

function previewTextUrl(docId) {
  return `/files/preview/doc/${docId}/text`
}

function renderUrl(docId) {
  return `/files/preview/doc/${docId}/render`
}

function previewParams(p) {
  const params = {}
  if (p && p.sessionId) params.sessionId = p.sessionId
  return params
}

async function loadPreviewText(p) {
  if (!p || !p.docId || isPdfType(p.fileType) || isImageType(p.fileType)) return
  p.loading = true
  try {
    const url = await fetchPreviewBlob(previewTextUrl(p.docId), previewParams(p))
    const res = await fetch(url)
    p.text = await res.text()
    revokePreviewBlob(url)
  } catch (e) {
    p.text = p.excerpt || '无法加载文件内容，请登录后重试'
  } finally {
    p.loading = false
  }
}

async function loadPreviewBlob(p, kind) {
  if (!p || !p.docId) return
  p[kind + 'Loading'] = true
  try {
    const path = kind === 'render' ? renderUrl(p.docId) : previewUrl(p.docId)
    const params = previewParams(p)
    if (kind === 'raw' && p.download) params.download = 'true'
    p[kind + 'Blob'] = await fetchPreviewBlob(path, params)
  } catch (e) {
    p[kind + 'Blob'] = ''
    p.previewError = '无法加载预览，请确认已登录'
  } finally {
    p[kind + 'Loading'] = false
  }
}

function releasePreview(p) {
  if (!p) return
  revokePreviewBlob(p.renderBlob)
  revokePreviewBlob(p.rawBlob)
  revokePreviewBlob(p.downloadBlob)
}

function closeSourcePreview() {
  releasePreview(sourcePreview.value)
  sourcePreview.value = null
}

function closeFilePreview() {
  releasePreview(filePreview.value)
  filePreview.value = null
}

function previewFile(f) {
  if (!f || !f.docId) return
  releasePreview(filePreview.value)
  filePreview.value = { docId: f.docId, name: f.name, title: f.name, fileType: (f.name.split('.').pop() || '').toLowerCase(),
    sessionId: currentId.value, text: '', loading: false, previewError: '', renderBlob: '', rawBlob: '', downloadBlob: '' }
  if (isPdfType(filePreview.value.fileType) || isImageType(filePreview.value.fileType)) {
    loadPreviewBlob(filePreview.value, 'raw')
  } else {
    loadPreviewText(filePreview.value)
  }
}

function openSource(src) {
  if (!src || !src.docId) return
  releasePreview(sourcePreview.value)
  sourcePreview.value = { ...src, fileType: src.fileType || (src.fileName || '').split('.').pop() || '',
    sessionId: src.sessionId || '', text: '', loading: false, previewError: '', renderBlob: '', rawBlob: '', downloadBlob: '' }
  loadPreviewBlob(sourcePreview.value, 'render')
  loadPreviewBlob(sourcePreview.value, 'raw')
}

function isImageType(t) {
  return ['png', 'jpg', 'jpeg', 'gif', 'webp'].includes((t || '').toLowerCase())
}
function isPdfType(t) {
  return 'pdf' === (t || '').toLowerCase()
}
function scrollToSources() {
  nextTick(() => scrollToBottom())
}

async function send(preset) {
  const text = (preset !== undefined ? preset : input.value).trim()
  const pending = attachments.value.slice()
  if ((!text && !pending.length) || generating.value) return
  if (!current.value) newSession()
  const session = current.value
  input.value = ''
  attachments.value = []
  const savedFiles = pending.map(a => ({ id: a.id, name: a.name, size: a.size, kind: a.kind, label: a.label, status: 'uploading' }))
  session.messages.push({ id: 'u_' + Date.now(), role: 'user', content: text, files: savedFiles, time: Date.now() })
  if (session.messages.length === 1 || session.title === '新会话') session.title = titleFrom(text || (pending[0] && pending[0].name) || '文件')
  save()
  scrollToBottom()

  if (ATTACH_UPLOAD_ENABLED && pending.length) {
    try {
      const docs = await uploadAttachments(pending, session.id)
      const msg = session.messages[session.messages.length - 1]
      for (let i = 0; i < docs.length; i++) {
        const f = (msg.files || []).find(x => x.name === docs[i].fileName) || (msg.files || [])[i]
        if (f) { f.status = docs[i].status === 'READY' ? 'done' : 'error'; f.docId = docs[i].id; f.fileType = docs[i].fileType }
      }
    } catch (e) {
      const msg = session.messages[session.messages.length - 1]
      ;(msg.files || []).forEach(f => { f.status = 'error' })
    }
    save()
  }

  const history = session.messages.slice(0, -1).map(m => ({ role: m.role, content: m.content }))
  const queryText = text || ('请分析我上传的文件：' + pending.map(a => a.name).join('、'))
  await streamAnswer(session, history, queryText)
}

async function streamAnswer(session, history, queryText, approvedApprovalId) {
  const controller = new AbortController()
  abortControllers.set(session.id, controller)
  markGenerating(session.id)
  let answerId = null
  let answer = ''
  let runId = null
  try {
    for await (const evt of streamAgui(history.concat([{ role: 'user', content: queryText }]), controller.signal, session.id, approvedApprovalId)) {
      if (evt.type === 'RUN_STARTED') {
        runId = evt.runId || null
      } else if (evt.type === 'TEXT_MESSAGE_START') {
        answerId = 'a_' + Date.now()
        answer = ''
        session.messages.push({ id: answerId, role: 'assistant', content: '', time: Date.now(), sources: [], toolSteps: [], runId: runId })
      } else if (evt.type === 'TOOL_CALL_START') {
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) {
            if (!msg.toolSteps) msg.toolSteps = []
            msg.toolSteps.push({ id: evt.toolCallId, name: evt.name, args: evt.args, status: 'running' })
          }
        }
      } else if (evt.type === 'TOOL_CALL_END') {
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) {
            const step = (msg.toolSteps || []).find(s => s.id === evt.toolCallId)
            if (step) { step.status = evt.ok ? 'done' : 'error'; step.result = evt.result }
          }
        }
      } else if (evt.type === 'TEXT_MESSAGE_CONTENT') {
        answer += evt.delta || ''
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) msg.content = answer
        }
        scrollToBottom()
      } else if (evt.type === 'SOURCES') {
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) msg.sources = evt.sources || []
        }
      } else if (evt.type === 'TIMING') {
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) { msg.elapsedMs = evt.elapsedMs; msg.sourceCount = evt.sourceCount }
        }
      } else if (evt.type === 'FILE_APPROVAL_REQUIRED') {
        approvalDialog.value = {
          id: evt.approvalId, runId: evt.runId, tool: evt.tool, op: evt.op, path: evt.path, args: evt.args, reason: evt.reason
        }
      } else if (evt.type === 'RUN_ERROR') {
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) msg.content = '抱歉，智能体服务暂时不可用：' + (evt.message || '未知错误')
        }
      }
    }
  } catch (e) {
    if (e.name !== 'AbortError') {
      if (answerId) {
        const msg = session.messages.find(m => m.id === answerId)
        if (msg) msg.content = (msg.content || '') + '\n\n[连接异常：' + e.message + ']'
      }
    }
  } finally {
    abortControllers.delete(session.id)
    unmarkGenerating(session.id)
    save()
    scrollToBottom()
  }
}

async function approveFileOp() {
  const d = approvalDialog.value
  if (!d || approvalBusy.value) return
  approvalBusy.value = true
  try {
    await approvalApi.approve(d.id)
    d.status = 'approved'
    replayAfterApproval(d)
  } catch (e) {
    d.error = e.message || '审批失败'
  } finally {
    approvalBusy.value = false
  }
}
async function rejectFileOp() {
  const d = approvalDialog.value
  if (!d || approvalBusy.value) return
  approvalBusy.value = true
  try {
    await approvalApi.reject(d.id, '用户拒绝')
    d.status = 'rejected'
  } catch (e) {
    d.error = e.message || '拒绝失败'
  } finally {
    approvalBusy.value = false
  }
}
function closeApproval() { approvalDialog.value = null }

function replayAfterApproval(d) {
  // 审批通过后，用最近的用户问题重新发起一次带审批凭证的请求
  const session = current.value
  if (!session) return
  const msgs = session.messages || []
  let lastUser = null
  for (let i = msgs.length - 1; i >= 0; i--) {
    if (msgs[i].role === 'user') { lastUser = msgs[i]; break }
  }
  if (!lastUser) return
  const history = msgs.filter(m => m.role === 'user' || m.role === 'assistant').slice(0, -1).map(m => ({ role: m.role, content: m.content }))
  streamAnswer(session, history, lastUser.content, d.id)
}

function stop() {
  const controller = abortControllers.get(currentId.value)
  if (controller) controller.abort()
}

const copiedId = ref(null)
const runDetail = ref(null)
const runDetailLoading = ref(false)
async function openRunDetail(runId) {
  if (!runId) return
  runDetailLoading.value = true
  try {
    runDetail.value = await agentApi.runDetail(runId)
  } catch (e) {
    runDetail.value = { error: e.message || '加载失败' }
  } finally {
    runDetailLoading.value = false
  }
}
function closeRunDetail() { runDetail.value = null }

function onWidgetAsk(type) {
  send('把上面这个 ' + type + ' 组件换一种更合适的组件重新展示一下')
}

function copyAnswer(msg) {
  const text = String(msg.content || '').replace(/```widget[\s\S]*?```/g, '').trim()
  copiedId.value = msg.id
  setTimeout(() => { copiedId.value = null }, 1500)
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(text).catch(() => fallbackCopy(text, () => {}))
  } else {
    fallbackCopy(text, () => {})
  }
}

function fallbackCopy(text, done) {
  const ta = document.createElement('textarea')
  ta.value = text
  ta.style.position = 'fixed'
  ta.style.opacity = '0'
  document.body.appendChild(ta)
  ta.select()
  try { document.execCommand('copy'); done() } catch (e) { void e }
  document.body.removeChild(ta)
}

async function regenerate(msg) {
  if (generating.value) return
  const session = current.value
  if (!session) return
  const idx = session.messages.findIndex(m => m.id === msg.id)
  if (idx < 0) return
  let qIdx = -1
  for (let i = idx - 1; i >= 0; i--) {
    if (session.messages[i].role === 'user') { qIdx = i; break }
  }
  if (qIdx < 0) return
  const question = session.messages[qIdx]
  const history = session.messages.slice(0, qIdx).map(m => ({ role: m.role, content: m.content }))
  const queryText = question.content || ('请分析我上传的文件：' + (question.files || []).map(f => f.name).join('、'))
  session.messages.splice(idx)
  save()
  await streamAnswer(session, history, queryText)
}

const feedbackTarget = ref(null)
const feedbackCorrection = ref('')
const feedbackSending = ref(false)

function questionBefore(msg) {
  const idx = messages.value.findIndex(m => m.id === msg.id)
  for (let i = idx - 1; i >= 0; i--) {
    if (messages.value[i].role === 'user') return messages.value[i].content
  }
  return ''
}

async function rate(msg, rating) {
  if (rating === 1) {
    try {
      await feedbackApi.submit({ sessionId: currentId.value, messageId: msg.id, question: questionBefore(msg), answer: msg.content, rating: 1 })
      msg.rated = 1
    } catch (e) { void e }
    return
  }
  feedbackTarget.value = msg
  feedbackCorrection.value = ''
}

async function submitNegative() {
  if (!feedbackTarget.value) return
  feedbackSending.value = true
  try {
    await feedbackApi.submit({
      sessionId: currentId.value,
      messageId: feedbackTarget.value.id,
      question: questionBefore(feedbackTarget.value),
      answer: feedbackTarget.value.content,
      rating: 0,
      correction: feedbackCorrection.value.trim()
    })
    feedbackTarget.value.rated = 0
    feedbackTarget.value = null
    save()
  } catch (e) {
    void e
  } finally {
    feedbackSending.value = false
  }
}

function cancelNegative() {
  feedbackTarget.value = null
  feedbackCorrection.value = ''
}

function goHome() {
  router.push('/')
}

function escapeHtml(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function escapeAttr(s) {
  return escapeHtml(s).replace(/"/g, '&quot;').replace(/'/g, '&#39;')
}

function inlineMd(s, sources) {
  const hasSources = Array.isArray(sources) && sources.length > 0
  return escapeHtml(s)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\[来源(\d+)\]/g, (full, n) => {
      if (!hasSources) return '<sup class="ai-cite">' + n + '</sup>'
      const src = sources[Number(n) - 1]
      const title = src ? (src.fileName || src.title || '知识库资料') : '知识库资料'
      return '<button type="button" class="ai-cite-btn" data-source-index="' + (Number(n) - 1) + '" title="查看来源：' + escapeAttr(title) + '">' + n + '</button>'
    })
}

function onBubbleClick(event, msg) {
  const btn = event.target.closest && event.target.closest('.ai-cite-btn')
  if (btn && msg && Array.isArray(msg.sources)) {
    const idx = Number(btn.getAttribute('data-source-index'))
    const src = msg.sources[idx]
    if (src) { openSource(src); return }
  }
  const fcard = event.target.closest && event.target.closest('.ai-file-card[data-doc-id]')
  if (fcard) {
    previewFile({ docId: Number(fcard.getAttribute('data-doc-id')), name: fcard.getAttribute('data-file-name') || '' })
  }
}

function splitRow(line) {
  let s = line.trim()
  if (s.startsWith('|')) s = s.slice(1)
  if (s.endsWith('|')) s = s.slice(0, -1)
  return s.split('|').map(c => c.trim())
}

function isTableSep(line) {
  const t = line.trim()
  return t.includes('-') && /^\|?[\s|:-]+\|?$/.test(t)
}

function formatText(text, sources) {
  const s = text == null ? '' : String(text)
  const lines = s.split('\n')
  let html = ''
  let i = 0
  while (i < lines.length) {
    const t = lines[i].trim()
    if (t.startsWith('|') && i + 1 < lines.length && isTableSep(lines[i + 1])) {
      const head = splitRow(t)
      i += 2
      const rows = []
      while (i < lines.length && lines[i].trim().startsWith('|')) {
        rows.push(splitRow(lines[i].trim()))
        i++
      }
      html += '<table class="ai-table"><thead><tr>'
      for (const c of head) html += '<th>' + inlineMd(c, sources) + '</th>'
      html += '</tr></thead><tbody>'
      for (const r of rows) {
        html += '<tr>'
        for (const c of r) html += '<td>' + inlineMd(c, sources) + '</td>'
        html += '</tr>'
      }
      html += '</tbody></table>'
      continue
    }
    if (t.startsWith('```')) {
      i++
      const buf = []
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        buf.push(lines[i])
        i++
      }
      i++
      html += '<pre class="ai-code"><code>' + escapeHtml(buf.join('\n')) + '</code></pre>'
      continue
    }
    const hm = t.match(/^(#{1,6})\s+(.*)$/)
    if (hm) {
      const lv = hm[1].length
      html += '<h' + lv + ' class="ai-h">' + inlineMd(hm[2], sources) + '</h' + lv + '>'
      i++
      continue
    }
    if (/^[-*]\s+/.test(t)) {
      html += '<ul class="ai-ul">'
      while (i < lines.length && /^[-*]\s+/.test(lines[i].trim())) {
        html += '<li>' + inlineMd(lines[i].trim().replace(/^[-*]\s+/, ''), sources) + '</li>'
        i++
      }
      html += '</ul>'
      continue
    }
    if (/^\d+\.\s+/.test(t)) {
      html += '<ol class="ai-ol">'
      while (i < lines.length && /^\d+\.\s+/.test(lines[i].trim())) {
        html += '<li>' + inlineMd(lines[i].trim().replace(/^\d+\.\s+/, ''), sources) + '</li>'
        i++
      }
      html += '</ol>'
      continue
    }
    if (!t) {
      html += '<div class="ai-blank"></div>'
      i++
      continue
    }
    html += '<div class="ai-line">' + inlineMd(lines[i], sources) + '</div>'
    i++
  }
  return html
}

function parseContent(text) {
  const s = text == null ? '' : String(text)
  const segments = []
  const re = /```widget\s*\n([\s\S]*?)```/g
  let last = 0
  let m
  while ((m = re.exec(s)) !== null) {
    if (m.index > last) segments.push({ type: 'text', text: s.slice(last, m.index) })
    let payload = null
    try { payload = JSON.parse(m[1].trim()) } catch (e) { void e }
    if (payload && typeof payload.type === 'string') {
      segments.push({ type: 'widget', widget: payload })
    } else {
      segments.push({ type: 'text', text: m[0] })
    }
    last = m.index + m[0].length
  }
  if (last < s.length) segments.push({ type: 'text', text: s.slice(last) })
  if (!segments.length) segments.push({ type: 'text', text: '' })
  return segments
}

async function loadMode() {
  const info = await getAiPublicConfig()
  sessionKeepCount.value = Number(info && info.sessionKeepCount) || 0
  embeddingDegraded.value = !!(info && info.embeddingLocal === 'true')
  if (!info || info.enabled === 'false') {
    modeLabel.value = '已关闭'
    modeTip.value = 'AI助手已在后台关闭，请联系管理员开启'
    return
  }
  if (info.mode === 'online') {
    if (info.apiKeySet === 'true') {
      modeLabel.value = '在线模式 · ' + (info.model || '大模型')
      modeTip.value = '回答由后台配置的大模型生成'
    } else {
      modeLabel.value = '在线模式 · 未配置密钥'
      modeTip.value = '后台已切到在线模式但尚未填写 API Key，请管理员到「AI配置」中填写'
    }
  } else {
    modeLabel.value = '演示模式 · 本地模拟'
    modeTip.value = '当前为演示模式，回复来自本地模拟数据。可在后台「AI配置」中填入密钥切换到在线模式'
  }
  if (embeddingDegraded.value) {
    modeTip.value = '语义检索已降级：未配置嵌入模型密钥，当前仅按关键词检索（同义改写可能匹配不到）。请管理员在「AI配置」中填写 Embedding API Key'
  }
}

onMounted(async () => {
  await load()
  if (!sessions.value.length) newSession()
  loadMode()
  nextTick(() => inputEl.value && inputEl.value.focus())
})
</script>

<template>
  <div class="ai-page">
    <header class="ai-header">
      <button class="ai-back" @click="goHome">‹ 返回知识库</button>
      <span class="ai-title">AI 助手</span>
      <span class="ai-sub">基于知识库的智能问答</span>
      <span class="ai-spacer"></span>
      <span v-if="embeddingDegraded" class="ai-degraded" title="语义检索已降级为关键词检索">检索降级</span>
      <button class="ai-toolpanel-toggle" :class="{ on: showToolPanel }" @click="showToolPanel = !showToolPanel" title="查看当前可用工具">工具 {{ toolCatalog.length }}</button>
      <span class="ai-mode">{{ modeLabel }}</span>
    </header>

    <div class="ai-body">
      <button v-if="sideCollapsed" class="ai-side-reopen" @click="toggleSide" title="展开会话列表">›</button>
      <aside class="ai-side" :class="{ collapsed: sideCollapsed }">
        <div class="ai-side-top">
          <span class="ai-side-h">会话 <b>({{ sessions.length }})</b></span>
          <button class="ai-side-fold" @click="toggleSide" title="收起侧栏">‹</button>
        </div>
        <button class="ai-new" @click="newSession"><span class="ai-new-plus">＋</span> 新建会话</button>
        <div class="ai-side-search"><input v-model="sessionQuery" placeholder="搜索会话…" /></div>
        <div class="ai-side-label">历史会话</div>
        <div class="ai-session-list">
          <div v-for="s in visibleSessions" :key="s.id" class="ai-session" :class="{ active: s.id === currentId }" @click="switchSession(s.id)">
            <template v-if="renamingId === s.id">
              <input
                v-model="renameText"
                class="ai-rename-input"
                @click.stop
                @keydown.enter.prevent="commitRename(s)"
                @keydown.esc.prevent="cancelRename"
                @blur="commitRename(s)"
              />
            </template>
            <template v-else>
              <span class="ai-session-ico"></span>
              <div class="ai-session-body">
                <span class="ai-session-title">{{ s.title }}</span>
                <span class="ai-session-time">{{ timeAgo(sessionTime(s)) }}</span>
              </div>
              <span class="ai-session-ops">
                <span class="ai-session-rename" title="重命名" @click="startRename(s, $event)">✎</span>
                <span class="ai-session-del" title="删除" @click="deleteSession(s.id, $event)">×</span>
              </span>
            </template>
          </div>
          <button v-if="hiddenCount > 0" class="ai-showmore" @click="showAllSessions = !showAllSessions">
            {{ showAllSessions ? '收起' : '查看更多 (' + hiddenCount + ')' }} <span class="ai-showmore-ar">{{ showAllSessions ? '⌃' : '⌄' }}</span>
          </button>
          <div v-if="!sessions.length" class="ai-empty-side">暂无会话</div>
        </div>
      </aside>

      <div v-if="showToolPanel" class="ai-toolpanel-mask" @click.self="showToolPanel = false">
        <div class="ai-toolpanel">
          <div class="ai-toolpanel-h"><span>当前可用工具（{{ toolCatalog.length }}）</span><button @click="showToolPanel = false">✕</button></div>
          <div class="ai-toolpanel-list">
            <div v-for="t in toolCatalog" :key="t.name" class="ai-toolpanel-item">
              <span class="ai-tp-cat">{{ t.category }}</span>
              <span class="ai-tp-name">{{ t.name }}</span>
              <div class="ai-tp-desc">{{ t.description }}</div>
            </div>
            <div v-if="!toolCatalog.length" class="ai-toolpanel-empty">暂无可用工具（请在后台 AI 配置中开启 Agent 工具循环）</div>
          </div>
        </div>
      </div>

      <main class="ai-main">
        <div v-if="hasMessages" class="ai-msgtoolbar">
          <div class="ai-msgsearch"><input v-model="msgQuery" placeholder="在当前会话中搜索…" /></div>
          <button class="ai-export-btn" @click="exportSession" title="导出当前会话为 Markdown">导出 Markdown</button>
          <span v-if="msgMatches.length" class="ai-msgsearch-count">{{ msgMatches.length }} 条匹配</span>
          <div v-if="msgMatches.length" class="ai-msgmatches">
            <button v-for="m in msgMatches" :key="m.id" @click="jumpToMessage(m.id)" class="ai-msgmatch">{{ (m.role === 'user' ? '用户：' : '助手：') + String(m.content || '').replace(/\s+/g, ' ').slice(0, 40) }}</button>
          </div>
        </div>
        <div class="ai-messages" ref="messageList">
          <div v-if="!hasMessages" class="ai-welcome">
            <div class="ai-logo">AI</div>
            <h2>有什么可以帮你？</h2>
            <p>我能检索知识库、联网、读写文件、执行命令、做计算，还能按需输出 30 种数据图表。</p>
            <div class="ai-welcome-cats">
              <button class="ai-welcome-cat" @click="send('采购订单的流程是怎样的？')"><span class="ai-wc-ic">📚</span><span class="ai-wc-t">知识库问答</span><span class="ai-wc-d">查操作流程/制度</span></button>
              <button class="ai-welcome-cat" @click="send('计算 (1284*3+56)/2 等于多少')"><span class="ai-wc-ic">🧮</span><span class="ai-wc-t">计算与日期</span><span class="ai-wc-d">算数/日期差</span></button>
              <button class="ai-welcome-cat" @click="send('列出 upload 目录下的文件')"><span class="ai-wc-ic">📁</span><span class="ai-wc-t">文件操作</span><span class="ai-wc-d">读写/搜索/删除</span></button>
              <button class="ai-welcome-cat" @click="send('用仪表盘、漏斗图、雷达图、排行榜给我展示一组示例数据')"><span class="ai-wc-ic">📊</span><span class="ai-wc-t">数据图表</span><span class="ai-wc-d">30 种组件</span></button>
              <button class="ai-welcome-cat" @click="send('用终端执行 ls 查看当前目录')"><span class="ai-wc-ic">⌨️</span><span class="ai-wc-t">终端命令</span><span class="ai-wc-d">沙箱执行</span></button>
              <button class="ai-welcome-cat" @click="send('搜索一下最新的行业新闻')"><span class="ai-wc-ic">🌐</span><span class="ai-wc-t">联网检索</span><span class="ai-wc-d">搜索/抓取</span></button>
            </div>
          </div>

          <div v-for="m in messages" :key="m.id" class="ai-msg" :class="m.role" :id="'uq_' + m.id">
            <div v-if="m.role === 'assistant'" class="ai-avatar">AI</div>
            <div class="ai-bubble" @click="onBubbleClick($event, m)">
              <div v-if="m.files && m.files.length" class="ai-sent-files">
                <button v-for="f in m.files" :key="f.id" type="button" class="ai-file-card sent" :class="'fk-' + f.kind"
                        :data-doc-id="f.docId || ''" :data-file-name="f.name"
                        :disabled="!f.docId" :title="f.docId ? '点击预览 ' + f.name : f.name"
                        @click.stop="previewFile(f)">
                  <span class="ai-file-ico">
                    <svg v-if="f.kind==='pdf'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/></svg>
                    <svg v-else-if="f.kind==='excel'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18M3 15h18M9 3v18M15 3v18"/></svg>
                    <svg v-else-if="f.kind==='image'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7"><rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/></svg>
                    <svg v-else viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M8 13h8M8 17h8"/></svg>
                  </span>
                  <span class="ai-file-meta">
                    <span class="ai-file-name" :title="f.name">{{ f.name }}</span>
                    <span class="ai-file-size">{{ formatSize(f.size) }}</span>
                  </span>
                  <span v-if="f.status === 'error'" class="ai-file-state err">失败</span>
                  <span v-else-if="f.status === 'uploading'" class="ai-file-state">解析中</span>
                  <svg v-else class="ai-file-eye" viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                </button>
              </div>
              <div v-if="m.role === 'assistant' && m.toolSteps && m.toolSteps.length" class="ai-tool-steps">
                <div v-for="step in m.toolSteps" :key="step.id" class="ai-tool-step" :class="step.status">
                  <span class="ai-tool-ico">
                    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l2.6-2.6a5 5 0 0 1-6.9 6.9l-6.9 6.9a2.1 2.1 0 0 1-3-3l6.9-6.9a5 5 0 0 1 6.9-6.9z"/></svg>
                  </span>
                  <div class="ai-tool-body">
                    <div class="ai-tool-line" @click="toggleStep(m.id, step.id)" style="cursor:pointer">
                      <span class="ai-tool-name">{{ step.name }}</span>
                      <span class="ai-tool-caret">{{ collapsedSteps[m.id + ':' + step.id] ? '▸' : '▾' }}</span>
                      <span class="ai-tool-state">{{ step.status === 'running' ? '调用中' : (step.status === 'done' ? '已完成' : '失败') }}</span>
                    </div>
                    <div v-show="!collapsedSteps[m.id + ':' + step.id]" class="ai-tool-detail">
                      <div class="ai-tool-args">{{ step.args }}</div>
                      <div v-if="step.status !== 'running' && step.result" class="ai-tool-result">{{ step.result }}</div>
                    </div>
                  </div>
                </div>
              </div>
              <template v-for="(seg, idx) in parseContent(m.content)" :key="idx">
                <div v-if="seg.type === 'text'" class="ai-bubble-text" v-html="formatText(seg.text, m.sources)"></div>
                <AiWidget v-else :type="seg.widget.type" :data="seg.widget" @ask="onWidgetAsk" />
              </template>
              <span v-if="m.role === 'assistant' && generating && m.id === messages[messages.length - 1].id" class="ai-caret"></span>
              <div v-if="m.role === 'assistant' && !generating && m.elapsedMs" class="ai-meta">
                <span class="ai-meta-time">⏱ {{ (m.elapsedMs / 1000).toFixed(1) }}s</span>
                <span v-if="m.sources && m.sources.length" class="ai-meta-src" @click="scrollToSources(m)">
                  {{ m.sources.length }} 个来源
                </span>
              </div>
              <div v-if="m.role === 'assistant' && !generating && m.sources && m.sources.length" class="ai-source-list">
                <button v-for="(s, si) in m.sources" :key="si" class="ai-source-chip" @click.stop="openSource(s)">
                  <span class="ai-source-no">{{ si + 1 }}</span>
                  <span class="ai-source-name">{{ s.fileName || s.title }}</span>
                </button>
              </div>
              <div v-if="m.role === 'assistant' && !generating && m.content" class="ai-feedback">
                <button class="ai-fb-btn" :class="{ on: copiedId === m.id }" :title="copiedId === m.id ? '已复制' : '复制回答'" @click="copyAnswer(m)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="11" height="11" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
                  <span>{{ copiedId === m.id ? '已复制' : '复制' }}</span>
                </button>
                <button class="ai-fb-btn" title="重新生成" @click="regenerate(m)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 2v6h-6"/><path d="M3 12a9 9 0 0 1 15-6.7L21 8"/><path d="M3 22v-6h6"/><path d="M21 12a9 9 0 0 1-15 6.7L3 16"/></svg>
                  <span>重新生成</span>
                </button>
                <span class="ai-fb-sep"></span>
                <button class="ai-fb-btn" :class="{ on: m.rated === 1 }" title="有帮助" @click="rate(m, 1)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 9V5a3 3 0 0 0-3-3l-4 9v11h11.3a2 2 0 0 0 2-1.7l1.4-9A2 2 0 0 0 19.7 9H14z"/><path d="M7 22H4a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2h3"/></svg>
                </button>
                <button class="ai-fb-btn" :class="{ on: m.rated === 0 }" title="有问题" @click="rate(m, 0)">
                  <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M10 15v4a3 3 0 0 0 3 3l4-9V2H5.7a2 2 0 0 0-2 1.7l-1.4 9A2 2 0 0 0 4.3 15H10z"/><path d="M17 2h3a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-3"/></svg>
                </button>
                <button v-if="m.runId" class="ai-fb-btn" title="查看本次运行详情" @click="openRunDetail(m.runId)">
                  <span>运行详情</span>
                </button>
              </div>
            </div>
            <div v-if="m.role === 'user'" class="ai-user-avatar">我</div>
          </div>
        </div>

        <div v-if="userQuestions.length" class="ai-question-rail">
          <div class="ai-question-rail-title">本会话问题</div>
          <div class="ai-question-rail-list">
            <button v-for="q in userQuestions" :key="q.id" class="ai-question-rail-item" :title="questionLabel(q)" @click="scrollToQuestion(q.id)">{{ questionLabel(q) }}</button>
          </div>
        </div>

        <div class="ai-composer">
          <div class="ai-input-wrap">
            <input ref="fileInputEl" type="file" :accept="ACCEPT_FILES" multiple class="ai-file-input" @change="onFilesPicked" />
            <button class="ai-attach-btn" title="上传文件" :disabled="generating" @click="pickFiles">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21.44 11.05l-9.19 9.19a6 6 0 0 1-8.49-8.49l9.19-9.19a4 4 0 0 1 5.66 5.66l-9.2 9.19a2 2 0 0 1-2.83-2.83l8.49-8.48"/></svg>
            </button>
            <div class="ai-input-main">
              <div v-if="attachments.length" class="ai-pending-files">
                <div v-for="a in attachments" :key="a.id" class="ai-file-card pending" :class="'fk-' + a.kind">
                  <span class="ai-file-ico">
                    <svg v-if="a.kind==='pdf'" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/></svg>
                    <svg v-else-if="a.kind==='excel'" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18M3 15h18M9 3v18M15 3v18"/></svg>
                    <svg v-else-if="a.kind==='image'" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7"><rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/></svg>
                    <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M8 13h8M8 17h8"/></svg>
                  </span>
                  <span class="ai-file-meta">
                    <span class="ai-file-name" :title="a.name">{{ a.name }}</span>
                    <span class="ai-file-size">{{ formatSize(a.size) }}</span>
                  </span>
                  <span class="ai-file-del" title="移除" @click="removeAttachment(a.id)">×</span>
                </div>
              </div>
              <textarea
                ref="inputEl"
                v-model="input"
                :placeholder="generating ? '正在生成中…' : '输入你的问题，或上传文件，Enter 发送，Shift+Enter 换行'"
                :disabled="generating"
                rows="2"
                @keydown="onKeydown"
                @input="onInputChange"
              ></textarea>
              <div v-if="slashOpen && slashMatches.length" class="ai-slash-menu">
                <div class="ai-slash-item" v-for="c in slashMatches" :key="c.cmd" @click="onSlashSelect(c)">
                  <span class="ai-slash-cmd">{{ c.cmd }}</span>
                  <span class="ai-slash-label">{{ c.label }}</span>
                  <span class="ai-slash-desc">{{ c.desc }}</span>
                </div>
              </div>
            </div>
            <button v-if="generating" class="ai-stop" @click="stop">停止</button>
            <button v-else class="ai-send" @click="send()" :disabled="!input.trim() && !attachments.length">发送</button>
          </div>
          <div class="ai-tip">{{ modeTip }}</div>
        </div>
      </main>
    </div>

    <div v-if="feedbackTarget" class="ai-fb-mask" @click.self="cancelNegative">
      <div class="ai-fb-dialog">
        <h3>反馈这个问题</h3>
        <p>你的反馈会进入后台审核队列，审核通过后才会作为知识沉淀，不会直接污染知识库。</p>
        <label>哪里可以改进？（可选）</label>
        <textarea v-model="feedbackCorrection" rows="4" placeholder="例如：正确答案应该是…… / 资料里的金额是 20 万元而不是 10 万"></textarea>
        <div class="ai-fb-actions">
          <button @click="cancelNegative">取消</button>
          <button class="primary" :disabled="feedbackSending" @click="submitNegative">{{ feedbackSending ? '提交中…' : '提交反馈' }}</button>
        </div>
      </div>
    </div>

    <div v-if="sourcePreview" class="pv-mask" @click.self="closeSourcePreview">
      <div class="pv-dialog">
        <div class="pv-head">
          <div class="pv-head-icon" :class="'pv-ico-' + fileKind(sourcePreview.fileName || sourcePreview.title).cls">
            {{ fileKind(sourcePreview.fileName || sourcePreview.title).label }}
          </div>
          <div class="pv-head-info">
            <h3>{{ sourcePreview.fileName || sourcePreview.title }}</h3>
            <p>知识库文档 · {{ sourcePreview.title }}</p>
          </div>
          <button class="pv-close" title="关闭" @click="closeSourcePreview">×</button>
        </div>
        <div class="pv-toolbar">
          <span class="pv-toolbar-label">带图原文</span>
          <a class="pv-toolbar-btn" :href="sourcePreview.rawBlob" :download="sourcePreview.fileName || sourcePreview.title || 'file'" v-if="sourcePreview.rawBlob">下载原文件</a>
          <span class="pv-toolbar-hint" v-else-if="sourcePreview.previewError">{{ sourcePreview.previewError }}</span>
          <span class="pv-toolbar-hint" v-else>预览加载中…</span>
        </div>
        <div class="pv-body">
          <div v-if="sourcePreview.previewError" class="pv-text-wrap"><pre class="pv-text">{{ sourcePreview.previewError }}</pre></div>
          <iframe v-else-if="sourcePreview.renderBlob" :src="sourcePreview.renderBlob" class="pv-frame" title="文档预览" sandbox="allow-same-origin"></iframe>
          <div v-else class="pv-loading">正在加载文档预览…</div>
        </div>
      </div>
    </div>

    <div v-if="filePreview" class="pv-mask" @click.self="closeFilePreview">
      <div class="pv-dialog">
        <div class="pv-head">
          <div class="pv-head-icon" :class="'pv-ico-' + fileKind(filePreview.name).cls">
            {{ fileKind(filePreview.name).label }}
          </div>
          <div class="pv-head-info">
            <h3>{{ filePreview.name }}</h3>
            <p>会话文件 · 本次对话临时文件</p>
          </div>
          <button class="pv-close" title="关闭" @click="closeFilePreview">×</button>
        </div>
        <div class="pv-toolbar">
          <span class="pv-toolbar-label">文档内容</span>
          <a class="pv-toolbar-btn" :href="filePreview.rawBlob" :download="filePreview.name || 'file'" v-if="filePreview.rawBlob">下载原文件</a>
        </div>
        <div class="pv-body">
          <div v-if="filePreview.previewError" class="pv-text-wrap"><pre class="pv-text">{{ filePreview.previewError }}</pre></div>
          <iframe v-else-if="isPdfType(filePreview.fileType) || isImageType(filePreview.fileType)"
                  v-show="filePreview.rawBlob" :src="filePreview.rawBlob" class="pv-frame" title="文件预览"></iframe>
          <div v-else class="pv-text-wrap">
            <div v-if="filePreview.loading" class="pv-loading">正在加载文件内容…</div>
            <pre v-else class="pv-text">{{ filePreview.text || '（此文件暂无可预览的文本内容）' }}</pre>
          </div>
        </div>
      </div>
    </div>
  </div>

  <div v-if="approvalDialog" class="ai-approval-mask">
    <div class="ai-approval-card">
      <div class="ai-approval-title">需要人工确认的敏感操作</div>
      <div class="ai-approval-row"><span>操作</span><b>{{ approvalDialog.op || approvalDialog.tool }}</b></div>
      <div class="ai-approval-row"><span>路径</span><b>{{ approvalDialog.path }}</b></div>
      <div class="ai-approval-row"><span>说明</span><b>{{ approvalDialog.reason }}</b></div>
      <div v-if="approvalDialog.error" class="ai-approval-err">{{ approvalDialog.error }}</div>
      <div v-if="approvalDialog.status === 'approved'" class="ai-approval-ok">已通过审批，请重新发送该请求以执行操作。</div>
      <div v-else-if="approvalDialog.status === 'rejected'" class="ai-approval-ok">已拒绝</div>
      <div v-else class="ai-approval-actions">
        <button class="btn" :disabled="approvalBusy" @click="rejectFileOp">拒绝</button>
        <button class="btn primary" :disabled="approvalBusy" @click="approveFileOp">允许执行</button>
      </div>
      <div class="ai-approval-actions"><button class="btn" @click="closeApproval">关闭</button></div>
    </div>
  </div>

  <div v-if="runDetail" class="ai-approval-mask" @click.self="closeRunDetail">
    <div class="ai-approval-card" style="width:560px">
      <div class="ai-approval-title">本次运行详情</div>
      <template v-if="runDetail.error">
        <div class="ai-approval-err">{{ runDetail.error }}</div>
      </template>
      <template v-else-if="runDetail.run">
        <div class="ai-approval-row"><span>运行ID</span><b>{{ runDetail.run.id }}</b></div>
        <div class="ai-approval-row"><span>模型</span><b>{{ runDetail.run.model }}</b></div>
        <div class="ai-approval-row"><span>状态</span><b>{{ runDetail.run.status }} / {{ runDetail.run.success ? '成功' : '失败' }}</b></div>
        <div class="ai-approval-row"><span>耗时</span><b>{{ runDetail.run.elapsedMs }} ms</b></div>
        <div class="ai-approval-row"><span>Token</span><b>{{ runDetail.run.totalTokens }}</b></div>
        <div v-if="runDetail.run.error" class="ai-approval-err">错误：{{ runDetail.run.error }}</div>
        <div class="ai-approval-row" v-if="runDetail.steps && runDetail.steps.length"><span>工具步骤</span><b>{{ runDetail.steps.length }} 步</b></div>
        <div v-if="runDetail.steps && runDetail.steps.length" style="max-height:220px;overflow:auto;border:1px solid #eef1f6;border-radius:8px;padding:8px;margin-top:8px">
          <div v-for="s in runDetail.steps" :key="s.id" style="font-size:12px;padding:4px 0;border-bottom:1px solid #f5f7fa">
            <b>{{ s.name }}</b> · {{ s.ok ? '成功' : '失败' }}
            <div style="color:#94a3b8;word-break:break-all">{{ s.argsJson }}</div>
            <div v-if="s.resultJson" style="color:#64748b;word-break:break-all;white-space:pre-wrap">{{ String(s.resultJson).slice(0, 200) }}</div>
          </div>
        </div>
      </template>
      <div class="ai-approval-actions"><button class="btn" @click="closeRunDetail">关闭</button></div>
    </div>
  </div>
</template>

<style scoped>
.ai-approval-mask { position: fixed; inset: 0; z-index: 2000; display: flex; align-items: center; justify-content: center; background: rgba(15,23,42,.45); }
.ai-approval-card { width: 420px; max-width: 92vw; background: #fff; border-radius: 12px; padding: 20px 22px; box-shadow: 0 20px 50px rgba(0,0,0,.25); }
.ai-approval-title { font-size: 16px; font-weight: 700; margin-bottom: 14px; }
.ai-approval-row { display: flex; gap: 10px; padding: 6px 0; font-size: 13px; }
.ai-approval-row span { color: #64748b; min-width: 44px; }
.ai-approval-row b { color: #0f172a; word-break: break-all; }
.ai-approval-actions { display: flex; gap: 10px; justify-content: flex-end; margin-top: 14px; }
.ai-approval-err { color: #b91c1c; font-size: 12px; margin-top: 8px; }
.ai-approval-ok { color: #0f766e; font-size: 13px; margin-top: 10px; }
</style>
