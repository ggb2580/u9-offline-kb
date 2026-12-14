<script setup>
import { ref, computed, nextTick, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { streamAgui, getAiPublicConfig } from '../api/agui'
import AiWidget from '../components/AiWidget.vue'

const router = useRouter()
const STORE_KEY = 'kb_ai_sessions'

const sessions = ref([])
const currentId = ref(null)
const input = ref('')
const generating = ref(false)
const abortController = ref(null)
const messageList = ref(null)
const inputEl = ref(null)

const modeLabel = ref('智能问答')
const modeTip = ref('正在连接智能体服务…')

const quickQuestions = [
  '采购订单的流程是怎样的？',
  '怎么查询统计报表？',
  '费用报销如何操作？'
]

const current = computed(() => sessions.value.find(s => s.id === currentId.value) || null)
const messages = computed(() => current.value ? current.value.messages : [])
const hasMessages = computed(() => messages.value.length > 0)

function load() {
  try {
    const raw = localStorage.getItem(STORE_KEY)
    const arr = raw ? JSON.parse(raw) : []
    sessions.value = Array.isArray(arr) ? arr : []
  } catch (e) {
    sessions.value = []
  }
  if (sessions.value.length) currentId.value = sessions.value[0].id
}

function save() {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify(sessions.value))
  } catch (e) {
    void e
  }
}

function newSession() {
  if (generating.value) return
  const s = { id: 's_' + Date.now(), title: '新会话', createdAt: Date.now(), messages: [] }
  sessions.value.unshift(s)
  currentId.value = s.id
  save()
  nextTick(() => inputEl.value && inputEl.value.focus())
}

function deleteSession(id, event) {
  event.stopPropagation()
  if (generating.value) return
  sessions.value = sessions.value.filter(s => s.id !== id)
  if (currentId.value === id) currentId.value = sessions.value.length ? sessions.value[0].id : null
  save()
}

function switchSession(id) {
  if (generating.value || id === currentId.value) return
  currentId.value = id
  nextTick(scrollToBottom)
}

function scrollToBottom() {
  nextTick(() => {
    if (messageList.value) messageList.value.scrollTop = messageList.value.scrollHeight
  })
}

function titleFrom(text) {
  const t = String(text || '').replace(/\s+/g, ' ').trim()
  return t.length > 18 ? t.slice(0, 18) + '…' : t
}

function onKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    send()
  }
}

async function send(preset) {
  const text = (preset !== undefined ? preset : input.value).trim()
  if (!text || generating.value) return
  if (!current.value) newSession()
  const session = current.value
  input.value = ''
  session.messages.push({ id: 'u_' + Date.now(), role: 'user', content: text, time: Date.now() })
  if (session.messages.length === 1 || session.title === '新会话') session.title = titleFrom(text)
  save()
  scrollToBottom()

  generating.value = true
  abortController.value = new AbortController()
  let answerId = null
  let answer = ''
  try {
    const history = session.messages.slice(0, -1).map(m => ({ role: m.role, content: m.content }))
    for await (const evt of streamAgui(history.concat([{ role: 'user', content: text }]), abortController.value.signal)) {
      if (evt.type === 'TEXT_MESSAGE_START') {
        answerId = 'a_' + Date.now()
        answer = ''
        session.messages.push({ id: answerId, role: 'assistant', content: '', time: Date.now() })
      } else if (evt.type === 'TEXT_MESSAGE_CONTENT') {
        answer += evt.delta || ''
        if (answerId) {
          const msg = session.messages.find(m => m.id === answerId)
          if (msg) msg.content = answer
        }
        scrollToBottom()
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
    generating.value = false
    abortController.value = null
    save()
    scrollToBottom()
  }
}

function stop() {
  if (abortController.value) abortController.value.abort()
}

function goHome() {
  router.push('/')
}

function escapeHtml(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function inlineMd(s) {
  return escapeHtml(s)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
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

function formatText(text) {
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
      for (const c of head) html += '<th>' + inlineMd(c) + '</th>'
      html += '</tr></thead><tbody>'
      for (const r of rows) {
        html += '<tr>'
        for (const c of r) html += '<td>' + inlineMd(c) + '</td>'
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
      html += '<h' + lv + ' class="ai-h">' + inlineMd(hm[2]) + '</h' + lv + '>'
      i++
      continue
    }
    if (/^[-*]\s+/.test(t)) {
      html += '<ul class="ai-ul">'
      while (i < lines.length && /^[-*]\s+/.test(lines[i].trim())) {
        html += '<li>' + inlineMd(lines[i].trim().replace(/^[-*]\s+/, '')) + '</li>'
        i++
      }
      html += '</ul>'
      continue
    }
    if (/^\d+\.\s+/.test(t)) {
      html += '<ol class="ai-ol">'
      while (i < lines.length && /^\d+\.\s+/.test(lines[i].trim())) {
        html += '<li>' + inlineMd(lines[i].trim().replace(/^\d+\.\s+/, '')) + '</li>'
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
    html += '<div class="ai-line">' + inlineMd(lines[i]) + '</div>'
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
}

onMounted(() => {
  load()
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
      <span class="ai-mode">{{ modeLabel }}</span>
    </header>

    <div class="ai-body">
      <aside class="ai-side">
        <button class="ai-new" @click="newSession" :disabled="generating">＋ 新建会话</button>
        <div class="ai-side-label">历史会话</div>
        <div class="ai-session-list">
          <div v-for="s in sessions" :key="s.id" class="ai-session" :class="{ active: s.id === currentId }" @click="switchSession(s.id)">
            <span class="ai-session-ico"></span>
            <span class="ai-session-title">{{ s.title }}</span>
            <span class="ai-session-del" @click="deleteSession(s.id, $event)">×</span>
          </div>
          <div v-if="!sessions.length" class="ai-empty-side">暂无会话</div>
        </div>
      </aside>

      <main class="ai-main">
        <div class="ai-messages" ref="messageList">
          <div v-if="!hasMessages" class="ai-welcome">
            <div class="ai-logo">AI</div>
            <h2>有什么可以帮你？</h2>
            <p>你可以问我知识库里的操作流程、报表查询、常见问题等</p>
            <div class="ai-quick">
              <button v-for="q in quickQuestions" :key="q" @click="send(q)">{{ q }}</button>
            </div>
          </div>

          <div v-for="m in messages" :key="m.id" class="ai-msg" :class="m.role">
            <div v-if="m.role === 'assistant'" class="ai-avatar">AI</div>
            <div class="ai-bubble">
              <template v-for="(seg, idx) in parseContent(m.content)" :key="idx">
                <div v-if="seg.type === 'text'" class="ai-bubble-text" v-html="formatText(seg.text)"></div>
                <AiWidget v-else :type="seg.widget.type" :data="seg.widget" />
              </template>
              <span v-if="m.role === 'assistant' && generating && m.id === messages[messages.length - 1].id" class="ai-caret"></span>
            </div>
            <div v-if="m.role === 'user'" class="ai-user-avatar">我</div>
          </div>
        </div>

        <div class="ai-composer">
          <div class="ai-input-wrap">
            <textarea
              ref="inputEl"
              v-model="input"
              :placeholder="generating ? '正在生成中…' : '输入你的问题，Enter 发送，Shift+Enter 换行'"
              :disabled="generating"
              rows="2"
              @keydown="onKeydown"
            ></textarea>
            <button v-if="generating" class="ai-stop" @click="stop">停止</button>
            <button v-else class="ai-send" @click="send()" :disabled="!input.trim()">发送</button>
          </div>
          <div class="ai-tip">{{ modeTip }}</div>
        </div>
      </main>
    </div>
  </div>
</template>
