<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { knowledgeApi } from '../../api'
import { scheduleToast } from '../../utils/toast'
import Pager from '../../components/Pager.vue'

const docs = ref([])
const current = ref(1)
const pageSize = ref(15)
const pagedDocs = computed(() => docs.value.slice((current.value - 1) * pageSize.value, current.value * pageSize.value))
const loading = ref(false)
const uploading = ref(false)
const toast = ref(null)
const reindexingId = ref(null)
const fileInput = ref(null)
const editingDoc = ref(null)
const editContent = ref('')
const savingContent = ref(false)
const detailDoc = ref(null)
const detailFaqs = ref([])
const detailLoading = ref(false)
const faqEditing = ref(null)
const chunksDoc = ref(null)
const chunks = ref([])
const chunksLoading = ref(false)

function notify(msg) {
  toast.value = msg
  scheduleToast(() => { toast.value = null })
}

function fmtTime(t) {
  if (!t) return '-'
  const d = new Date(t)
  return (d.getMonth() + 1) + '/' + d.getDate() + ' ' + String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0')
}

function docState(d) {
  const p = (d.parseStatus || '').toLowerCase()
  if (d.status === 'FAILED' || p === 'failed') return { label: '失败', cls: 'kw-s-failed', busy: false }
  if (p === 'pending' || p === 'processing') return { label: '解析中', cls: 'kw-s-parsing', busy: true }
  if (p === 'finalizing') return { label: '生成摘要中', cls: 'kw-s-finalizing', busy: true }
  if (d.status === 'READY' || p === 'completed') {
    const s = (d.summaryStatus || '').toLowerCase()
    if (s === 'failed') return { label: '就绪·摘要失败', cls: 'kw-s-sumfail', busy: false }
    if (s === 'pending' || s === 'processing') return { label: '就绪·摘要生成中', cls: 'kw-s-finalizing', busy: true }
    return { label: '已就绪', cls: 'kw-s-ready', busy: false }
  }
  return { label: d.status || '处理中', cls: 'kw-s-parsing', busy: true }
}

const busyIds = ref(new Set())
let pollTimer = null

function syncBusy() {
  const s = new Set()
  docs.value.forEach(d => { if (docState(d).busy) s.add(d.id) })
  busyIds.value = s
  return s.size > 0
}

async function pollUntilDone() {
  if (pollTimer) return
  pollTimer = setInterval(async () => {
    try {
      const list = await knowledgeApi.list()
      docs.value = list
      if (!syncBusy()) {
        clearInterval(pollTimer)
        pollTimer = null
      }
    } catch (e) {
      clearInterval(pollTimer)
      pollTimer = null
    }
  }, 1500)
}

onUnmounted(() => { if (pollTimer) clearInterval(pollTimer) })

async function load() {
  loading.value = true
  try {
    docs.value = await knowledgeApi.list()
    if (syncBusy()) pollUntilDone()
  } catch (e) {
    notify('加载失败：' + e.message)
  } finally {
    loading.value = false
  }
}

async function onFile(event) {
  const file = event.target.files && event.target.files[0]
  if (!file) return
  uploading.value = true
  try {
    const doc = await knowledgeApi.upload(file)
    if (doc.status === 'FAILED') {
      notify('解析失败：' + (doc.errorMsg || '未知错误'))
    } else {
      notify('已提交，正在后台解析与生成摘要')
    }
    await load()
  } catch (e) {
    notify('上传失败：' + e.message)
  } finally {
    uploading.value = false
    event.target.value = ''
  }
}

async function reindex(doc) {
  reindexingId.value = doc.id
  try {
    const r = await knowledgeApi.reindex(doc.id)
    notify(r.status === 'FAILED' ? '重建失败：' + (r.errorMsg || '未知错误') : '已提交重建索引')
    await load()
  } catch (e) {
    notify('重建失败：' + e.message)
  } finally {
    reindexingId.value = null
  }
}

async function remove(doc) {
  if (!window.confirm('确定删除文档「' + doc.title + '」及其所有知识片段？')) return
  try {
    await knowledgeApi.remove(doc.id)
    notify('已删除')
    await load()
  } catch (e) {
    notify('删除失败：' + e.message)
  }
}

function pickFile() {
  if (fileInput.value) fileInput.value.click()
}

async function openEdit(doc) {
  try {
    editContent.value = await knowledgeApi.content(doc.id)
    editingDoc.value = doc
  } catch (e) {
    notify('读取原文失败：' + e.message)
  }
}

async function saveEdit() {
  if (!editingDoc.value) return
  savingContent.value = true
  try {
    const r = await knowledgeApi.updateContent(editingDoc.value.id, editContent.value)
    notify(r.status === 'FAILED' ? '保存失败：' + (r.errorMsg || '未知错误') : '已保存，正在后台重建索引与摘要')
    editingDoc.value = null
    await load()
  } catch (e) {
    notify('保存失败：' + e.message)
  } finally {
    savingContent.value = false
  }
}

async function openDetail(doc) {
  detailDoc.value = doc
  detailFaqs.value = []
  detailLoading.value = true
  try {
    detailFaqs.value = await knowledgeApi.faqs(doc.id)
  } catch (e) {
    notify('加载 FAQ 失败：' + e.message)
  } finally {
    detailLoading.value = false
  }
}

async function regenerate(doc) {
  try {
    await knowledgeApi.enrich(doc.id)
    notify('已触发摘要/FAQ 重新生成')
    await load()
  } catch (e) {
    notify('生成失败：' + e.message)
  }
}

const testQuery = ref('')
const testResults = ref(null)
const testing = ref(false)
const previewDoc = ref(null)

async function runSearchTest() {
  const q = testQuery.value.trim()
  if (!q) return
  testing.value = true
  testResults.value = null
  try {
    const res = await knowledgeApi.search(q)
    testResults.value = res
  } catch (e) {
    notify('检索失败：' + e.message)
  } finally {
    testing.value = false
  }
}

function openPreview(doc) {
  previewDoc.value = doc
}

function isPreviewable(fileType) {
  return ['pdf', 'png', 'jpg', 'jpeg', 'gif', 'webp', 'txt'].includes((fileType || '').toLowerCase())
}

function newFaq() {
  faqEditing.value = { id: null, question: '', answer: '', enabled: 1 }
}

function editFaq(f) {
  faqEditing.value = { id: f.id, question: f.question, answer: f.answer, enabled: f.enabled ?? 1 }
}

async function saveFaq() {
  const f = faqEditing.value
  if (!f || !detailDoc.value) return
  if (!f.question.trim() || !f.answer.trim()) {
    notify('问题和答案都不能为空')
    return
  }
  try {
    await knowledgeApi.saveFaq(detailDoc.value.id, { id: f.id, question: f.question.trim(), answer: f.answer.trim(), enabled: f.enabled })
    notify(f.id ? 'FAQ 已更新' : 'FAQ 已添加')
    faqEditing.value = null
    detailFaqs.value = await knowledgeApi.faqs(detailDoc.value.id)
  } catch (e) {
    notify('保存 FAQ 失败：' + e.message)
  }
}

async function removeFaq(f) {
  if (!window.confirm('确定删除这条 FAQ？')) return
  try {
    await knowledgeApi.deleteFaq(f.id)
    detailFaqs.value = await knowledgeApi.faqs(detailDoc.value.id)
    notify('FAQ 已删除')
  } catch (e) {
    notify('删除 FAQ 失败：' + e.message)
  }
}

async function openChunks(doc) {
  chunksDoc.value = doc
  chunks.value = []
  chunksLoading.value = true
  try {
    chunks.value = await knowledgeApi.chunks(doc.id)
  } catch (e) {
    notify('加载切片失败：' + e.message)
  } finally {
    chunksLoading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="kw-page">
    <div class="kw-head">
      <div>
        <h2>知识文档</h2>
        <p>上传文档后自动解析、切块并向量化，AI 回答时会检索这些知识并标注来源</p>
      </div>
      <button class="kw-upload-btn" :disabled="uploading" @click="pickFile">
        {{ uploading ? '处理中…' : '＋ 上传文档' }}
      </button>
      <input ref="fileInput" type="file" accept=".pdf,.docx,.md,.txt,.markdown" style="display:none" @change="onFile" />
    </div>

    <div class="kw-tip">
      支持 PDF / Word(docx) / Markdown / TXT。单个文档建议不超过 10MB。
      未配置 Embedding Key 时自动使用本地向量（演示用），配置后点「重建索引」即可切换。
    </div>

    <div v-if="loading" class="kw-loading">加载中…</div>
    <div v-else-if="!docs.length" class="kw-empty">
      <div class="kw-empty-ico">▤</div>
      <div>还没有知识文档，点右上角上传第一个</div>
    </div>
    <div v-else class="kw-table">
      <table>
        <thead>
          <tr>
            <th>文档</th>
            <th>类型</th>
            <th>状态</th>
            <th>切片</th>
            <th>字数</th>
            <th>更新时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="d in pagedDocs" :key="d.id">
            <td class="kw-title">
              <span class="kw-doc-ico">▤</span>
              <div>
                <b>{{ d.title }}</b>
                <small v-if="d.errorMsg" class="kw-err">{{ d.errorMsg }}</small>
              </div>
            </td>
            <td><span class="kw-tag">{{ (d.fileType || '-').toUpperCase() }}</span></td>
            <td>
              <span class="kw-status" :class="docState(d).cls">
                <i v-if="docState(d).busy" class="kw-spin"></i>{{ docState(d).label }}
              </span>
            </td>
            <td>{{ d.chunkCount || 0 }}</td>
            <td>{{ d.charCount || 0 }}</td>
            <td class="kw-time">{{ fmtTime(d.updatedAt) }}</td>
            <td class="kw-ops">
              <button v-if="d.rawFilePath" class="kw-op" @click="openPreview(d)">预览</button>
              <button class="kw-op" @click="openChunks(d)">切片</button>
              <button class="kw-op" @click="openDetail(d)">摘要/FAQ</button>
              <button class="kw-op" @click="openEdit(d)">编辑</button>
              <button class="kw-op" @click="regenerate(d)">重新生成</button>
              <button class="kw-op" :disabled="reindexingId === d.id" @click="reindex(d)">
                {{ reindexingId === d.id ? '重建中' : '重建索引' }}
              </button>
              <button class="kw-op kw-danger" @click="remove(d)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <Pager v-if="docs.length" v-model:current="current" v-model:page-size="pageSize" :total="docs.length" storage-key="knowledge" />

    <div class="kw-test-panel">
      <div class="kw-test-head">
        <h3>检索测试</h3>
        <p>输入问题，查看系统实际命中了哪些知识片段及得分，用于验证检索效果</p>
      </div>
      <div class="kw-test-bar">
        <input v-model="testQuery" type="text" placeholder="例如：采购订单超过多少需要总经理审核？"
               @keydown.enter="runSearchTest" />
        <button class="kw-test-btn" :disabled="testing || !testQuery.trim()" @click="runSearchTest">
          {{ testing ? '检索中…' : '检索' }}
        </button>
      </div>
      <div v-if="testResults !== null" class="kw-test-results">
        <div v-if="!testResults.length" class="kw-test-empty">没有命中任何片段。可尝试换个说法，或检查文档是否已就绪、Embedding 是否配置。</div>
        <div v-for="(h, i) in testResults" :key="i" class="kw-test-item">
          <div class="kw-test-item-head">
            <span class="kw-test-rank">{{ i + 1 }}</span>
            <b>{{ h.title }}</b>
            <span class="kw-test-score">得分 {{ Number(h.score).toFixed(3) }}</span>
          </div>
          <div class="kw-test-excerpt">{{ h.content }}</div>
        </div>
      </div>
    </div>

    <div v-if="editingDoc" class="kw-mask" @click.self="editingDoc = null">
      <div class="kw-dialog wide">
        <h3>编辑原文 · {{ editingDoc.title }}</h3>
        <p>保存后会自动重新解析、切块、向量化，并重新生成摘要和 FAQ。</p>
        <textarea v-model="editContent" class="kw-editor" spellcheck="false"></textarea>
        <div class="kw-dialog-actions">
          <button @click="editingDoc = null">取消</button>
          <button class="primary" :disabled="savingContent" @click="saveEdit">{{ savingContent ? '保存中…' : '保存并重建' }}</button>
        </div>
      </div>
    </div>

    <div v-if="detailDoc" class="kw-mask" @click.self="detailDoc = null">
      <div class="kw-dialog">
        <h3>摘要与 FAQ · {{ detailDoc.title }}</h3>
        <div class="kw-detail-sec">
          <h4>自动摘要</h4>
          <p class="kw-summary">{{ detailDoc.summary || '暂无摘要（可在列表点「重新生成」）' }}</p>
        </div>
        <div class="kw-detail-sec">
          <div class="kw-faq-head">
            <h4>FAQ 问答对（{{ detailFaqs.length }}）</h4>
            <button class="kw-mini-btn" @click="newFaq">＋ 新增</button>
          </div>
          <div v-if="detailLoading" class="kw-detail-muted">加载中…</div>
          <div v-else-if="!detailFaqs.length" class="kw-detail-muted">暂无 FAQ</div>
          <div v-for="f in detailFaqs" :key="f.id" class="kw-faq">
            <div class="kw-faq-row">
              <b>问：{{ f.question }}</b>
              <span class="kw-faq-ops">
                <button @click="editFaq(f)">编辑</button>
                <button class="kw-danger-txt" @click="removeFaq(f)">删除</button>
              </span>
            </div>
            <div>答：{{ f.answer }}</div>
          </div>
        </div>
        <div v-if="faqEditing" class="kw-faq-editor">
          <h4>{{ faqEditing.id ? '编辑 FAQ' : '新增 FAQ' }}</h4>
          <label>问题</label>
          <input v-model="faqEditing.question" type="text" placeholder="输入标准问题" />
          <label>答案</label>
          <textarea v-model="faqEditing.answer" rows="3" placeholder="输入答案"></textarea>
          <div class="kw-faq-editor-actions">
            <button @click="faqEditing = null">取消</button>
            <button class="primary" @click="saveFaq">保存</button>
          </div>
        </div>
        <div class="kw-dialog-actions">
          <button @click="detailDoc = null">关闭</button>
        </div>
      </div>
    </div>

    <div v-if="previewDoc" class="kw-mask" @click.self="previewDoc = null">
      <div class="kw-dialog preview">
        <h3>文件预览 · {{ previewDoc.fileName || previewDoc.title }}</h3>
        <iframe v-if="isPreviewable(previewDoc.fileType)" :src="knowledgeApi.previewUrl(previewDoc.id)" class="kw-preview-frame"></iframe>
        <div v-else class="kw-preview-fallback">
          <p>该格式浏览器不支持内嵌预览，可下载后查看。</p>
          <a :href="knowledgeApi.previewUrl(previewDoc.id) + '?download=true'" target="_blank">下载原始文件</a>
        </div>
        <div class="kw-dialog-actions">
          <a v-if="isPreviewable(previewDoc.fileType)" :href="knowledgeApi.previewUrl(previewDoc.id) + '?download=true'" target="_blank" class="kw-download">下载</a>
          <button @click="previewDoc = null">关闭</button>
        </div>
      </div>
    </div>

    <div v-if="chunksDoc" class="kw-mask" @click.self="chunksDoc = null">
      <div class="kw-dialog wide">
        <h3>知识切片 · {{ chunksDoc.title }}</h3>
        <p>文档解析后切分出的片段，AI 检索时以这些片段为单位匹配。</p>
        <div v-if="chunksLoading" class="kw-detail-muted">加载中…</div>
        <div v-else-if="!chunks.length" class="kw-detail-muted">暂无切片</div>
        <div v-else class="kw-chunk-list">
          <div v-for="c in chunks" :key="c.id" class="kw-chunk">
            <div class="kw-chunk-head">
              <span class="kw-chunk-idx">#{{ c.chunkIndex }}</span>
              <span class="kw-chunk-type">{{ c.chunkType || 'text' }}</span>
              <span class="kw-chunk-len">{{ c.charCount || 0 }} 字</span>
            </div>
            <div v-if="c.contextHeader" class="kw-chunk-ctx">{{ c.contextHeader }}</div>
            <div class="kw-chunk-body">{{ c.content }}</div>
          </div>
        </div>
        <div class="kw-dialog-actions">
          <button @click="chunksDoc = null">关闭</button>
        </div>
      </div>
    </div>

    <div v-if="toast" class="kw-toast">{{ toast }}</div>
  </div>
</template>

<style scoped>
.kw-page { padding: 24px 28px; max-width: 1100px; }
.kw-head { display: flex; align-items: flex-start; gap: 16px; margin-bottom: 18px; }
.kw-head > div { flex: 1; }
.kw-head h2 { margin: 0 0 6px; font-size: 19px; color: #1e293b; font-weight: 600; }
.kw-head p { margin: 0; font-size: 13px; color: #94a3b8; }
.kw-upload-btn { height: 38px; padding: 0 18px; border: 0; background: #3b5bdb; color: #fff; border-radius: 8px; font-size: 13px; cursor: pointer; white-space: nowrap; }
.kw-upload-btn:hover { background: #2f49b3; }
.kw-upload-btn:disabled { opacity: .6; cursor: default; }
.kw-tip { background: #eef3ff; border: 1px solid #dbe4ff; color: #4c5f8a; font-size: 12px; line-height: 1.7; padding: 10px 14px; border-radius: 8px; margin-bottom: 18px; }
.kw-loading, .kw-empty { text-align: center; color: #94a3b8; font-size: 13px; padding: 50px 0; }
.kw-empty-ico { font-size: 36px; color: #cbd5e1; margin-bottom: 10px; }
.kw-table { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; overflow-x: auto; }
.kw-table table { width: 100%; min-width: 1080px; border-collapse: collapse; font-size: 13px; table-layout: auto; }
.kw-table th { background: #f8fafc; color: #64748b; font-weight: 600; text-align: left; padding: 11px 14px; border-bottom: 1px solid #e8ecf4; font-size: 12px; white-space: nowrap; }
.kw-table td { padding: 12px 14px; border-bottom: 1px solid #f1f4f9; color: #475569; white-space: nowrap; }
.kw-table tr:last-child td { border-bottom: 0; }
.kw-table tbody tr:hover { background: #fafcff; }
.kw-table th:nth-child(1), .kw-table td:nth-child(1) { min-width: 220px; }
.kw-table th:nth-child(7), .kw-table td:nth-child(7) { min-width: 560px; }
.kw-title { display: flex; align-items: center; gap: 10px; min-width: 220px; }
.kw-title b { color: #1e293b; font-weight: 600; display: block; max-width: 260px; overflow: hidden; text-overflow: ellipsis; }
.kw-doc-ico { width: 30px; height: 30px; border-radius: 8px; background: #eef3ff; color: #3b5bdb; display: flex; align-items: center; justify-content: center; font-size: 15px; flex-shrink: 0; }
.kw-err { display: block; color: #dc2626; font-size: 11px; margin-top: 3px; max-width: 260px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.kw-tag { background: #f1f5f9; color: #64748b; font-size: 11px; padding: 3px 8px; border-radius: 5px; }
.kw-status { font-size: 12px; padding: 3px 10px; border-radius: 20px; font-weight: 600; white-space: nowrap; display: inline-flex; align-items: center; }
.kw-s-ready { background: #eafaf0; color: #16a34a; }
.kw-s-parsing { background: #fff7e8; color: #d97706; }
.kw-s-failed { background: #fef0f0; color: #dc2626; }
.kw-s-finalizing { background: #eef3ff; color: #3b5bdb; }
.kw-s-sumfail { background: #fef0f0; color: #b45309; }
.kw-spin { display: inline-block; width: 9px; height: 9px; margin-right: 5px; vertical-align: -1px; border: 2px solid currentColor; border-right-color: transparent; border-radius: 50%; animation: kw-spin .7s linear infinite; }
@keyframes kw-spin { to { transform: rotate(360deg); } }
.kw-time { font-size: 12px; color: #94a3b8; }
.kw-ops { white-space: nowrap; }
.kw-op { border: 1px solid #e2e8f2; background: #fff; color: #475569; border-radius: 6px; padding: 5px 10px; font-size: 12px; cursor: pointer; margin-right: 6px; }
.kw-op:hover { border-color: #3b5bdb; color: #3b5bdb; }
.kw-op:disabled { opacity: .5; cursor: default; }
.kw-danger:hover { border-color: #dc2626; color: #dc2626; }
.kw-toast { position: fixed; right: 24px; bottom: 24px; background: #1e293b; color: #fff; font-size: 13px; padding: 12px 18px; border-radius: 8px; box-shadow: 0 6px 20px rgba(16,24,40,.2); z-index: 99; }
.kw-mask { position: fixed; inset: 0; background: rgba(15,23,42,.5); display: flex; align-items: center; justify-content: center; z-index: 200; }
.kw-dialog { width: 520px; max-width: calc(100vw - 40px); background: #fff; border-radius: 14px; padding: 22px 24px; box-shadow: 0 20px 60px rgba(15,23,42,.3); }
.kw-dialog.wide { width: 760px; }
.kw-dialog h3 { margin: 0 0 6px; font-size: 17px; color: #1e293b; }
.kw-dialog p { margin: 0 0 14px; font-size: 12px; color: #94a3b8; line-height: 1.6; }
.kw-editor { width: 100%; height: 420px; border: 1px solid #dfe5f0; border-radius: 8px; padding: 12px; font-size: 13px; line-height: 1.7; color: #1f2937; resize: vertical; outline: 0; font-family: ui-monospace, Consolas, monospace; box-sizing: border-box; }
.kw-editor:focus { border-color: #3b5bdb; }
.kw-dialog-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 16px; }
.kw-dialog-actions button { height: 36px; padding: 0 18px; border: 1px solid #e2e8f0; background: #fff; color: #475569; border-radius: 8px; font-size: 13px; cursor: pointer; }
.kw-dialog-actions button.primary { border: 0; background: #3b5bdb; color: #fff; }
.kw-dialog-actions button.primary:hover { background: #2f49b3; }
.kw-dialog-actions button:disabled { opacity: .6; cursor: default; }
.kw-detail-sec { margin-bottom: 18px; }
.kw-detail-sec h4 { margin: 0 0 8px; font-size: 13px; color: #1e293b; }
.kw-summary { margin: 0; font-size: 13px; color: #475569; line-height: 1.7; background: #f8fafc; padding: 12px; border-radius: 8px; }
.kw-detail-muted { font-size: 12px; color: #94a3b8; }
.kw-faq { border: 1px solid #eef1f6; border-radius: 8px; padding: 10px 12px; margin-bottom: 8px; font-size: 12px; line-height: 1.6; }
.kw-faq b { color: #1e293b; }
.kw-faq div { color: #64748b; margin-top: 4px; }
.kw-test-panel { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; padding: 18px 20px; margin-top: 18px; }
.kw-test-head h3 { margin: 0 0 4px; font-size: 15px; color: #1e293b; }
.kw-test-head p { margin: 0 0 14px; font-size: 12px; color: #94a3b8; }
.kw-test-bar { display: flex; gap: 10px; }
.kw-test-bar input { flex: 1; height: 38px; border: 1px solid #dfe5f0; border-radius: 8px; padding: 0 12px; font-size: 13px; outline: 0; }
.kw-test-bar input:focus { border-color: #3b5bdb; }
.kw-test-btn { height: 38px; padding: 0 20px; border: 0; background: #3b5bdb; color: #fff; border-radius: 8px; font-size: 13px; cursor: pointer; }
.kw-test-btn:disabled { opacity: .6; cursor: default; }
.kw-test-results { margin-top: 16px; border-top: 1px solid #f1f4f9; padding-top: 14px; }
.kw-test-empty { font-size: 13px; color: #94a3b8; padding: 12px 0; line-height: 1.7; }
.kw-test-item { padding: 10px 12px; border: 1px solid #eef1f6; border-radius: 8px; margin-bottom: 8px; }
.kw-test-item-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.kw-test-item-head b { font-size: 13px; color: #1e293b; }
.kw-test-rank { display: inline-flex; align-items: center; justify-content: center; width: 18px; height: 18px; border-radius: 50%; background: #3b5bdb; color: #fff; font-size: 11px; font-weight: 700; }
.kw-test-score { margin-left: auto; font-size: 12px; color: #16a34a; }
.kw-test-excerpt { font-size: 12px; color: #64748b; line-height: 1.7; white-space: pre-wrap; max-height: 120px; overflow: auto; }
.kw-dialog.preview { width: 820px; max-width: calc(100vw - 48px); height: 640px; max-height: calc(100vh - 80px); display: flex; flex-direction: column; }
.kw-preview-frame { flex: 1; width: 100%; border: 0; background: #f5f7fb; min-height: 480px; }
.kw-preview-fallback { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; color: #64748b; font-size: 13px; min-height: 480px; }
.kw-preview-fallback a, .kw-download { color: #3b5bdb; text-decoration: none; font-size: 13px; }
.kw-dialog-actions a.kw-download { margin-right: auto; }
.kw-faq-head { display: flex; align-items: center; justify-content: space-between; }
.kw-faq-head h4 { margin: 0 0 8px; }
.kw-mini-btn { border: 1px solid #3b5bdb; background: #fff; color: #3b5bdb; border-radius: 6px; padding: 3px 10px; font-size: 12px; cursor: pointer; }
.kw-faq-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 8px; }
.kw-faq-ops { white-space: nowrap; }
.kw-faq-ops button { border: 0; background: none; color: #3b5bdb; font-size: 12px; cursor: pointer; padding: 0 4px; }
.kw-faq-ops button.kw-danger-txt { color: #dc2626; }
.kw-faq-editor { border: 1px solid #dbe4ff; background: #f8faff; border-radius: 8px; padding: 12px 14px; margin-bottom: 14px; }
.kw-faq-editor h4 { margin: 0 0 10px; font-size: 13px; color: #1e293b; }
.kw-faq-editor label { display: block; font-size: 12px; color: #64748b; margin: 6px 0 4px; }
.kw-faq-editor input, .kw-faq-editor textarea { width: 100%; border: 1px solid #dfe5f0; border-radius: 6px; padding: 8px 10px; font-size: 13px; outline: 0; box-sizing: border-box; font-family: inherit; }
.kw-faq-editor input:focus, .kw-faq-editor textarea:focus { border-color: #3b5bdb; }
.kw-faq-editor textarea { resize: vertical; }
.kw-faq-editor-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 10px; }
.kw-faq-editor-actions button { height: 30px; padding: 0 14px; border: 1px solid #e2e8f0; background: #fff; color: #475569; border-radius: 6px; font-size: 12px; cursor: pointer; }
.kw-faq-editor-actions button.primary { border: 0; background: #3b5bdb; color: #fff; }
.kw-chunk-list { max-height: 460px; overflow: auto; }
.kw-chunk { border: 1px solid #eef1f6; border-radius: 8px; padding: 10px 12px; margin-bottom: 8px; }
.kw-chunk-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.kw-chunk-idx { font-weight: 700; color: #3b5bdb; font-size: 12px; }
.kw-chunk-type { background: #f1f5f9; color: #64748b; font-size: 11px; padding: 2px 7px; border-radius: 4px; }
.kw-chunk-len { margin-left: auto; font-size: 11px; color: #94a3b8; }
.kw-chunk-ctx { font-size: 11px; color: #3b5bdb; background: #f8faff; padding: 4px 8px; border-radius: 5px; margin-bottom: 6px; white-space: pre-wrap; }
.kw-chunk-body { font-size: 12px; color: #475569; line-height: 1.7; white-space: pre-wrap; }
</style>
