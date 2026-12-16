<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { articleApi, categoryApi } from '../../api'
import { scheduleToast } from '../../utils/toast'

const router = useRouter()

const channelKey = ref('U9')
const categories = ref([])
const flatCategories = ref([])
const categoryId = ref(null)
const createCategory = ref(false)
const categoryName = ref('')
const toKnowledge = ref(true)
const status = ref('PUBLISHED')
const files = ref([])
const importing = ref(false)
const results = ref([])
const toast = ref(null)
const dragOver = ref(false)
const fileInput = ref(null)

const ACCEPT = '.pdf,.docx,.doc,.pptx,.ppt,.xlsx,.xls,.xlsm,.xltx,.xlt,.csv,.md,.markdown,.txt'
const SUPPORTED = ['pdf', 'docx', 'doc', 'pptx', 'ppt', 'xlsx', 'xls', 'xlsm', 'xltx', 'xlt', 'csv', 'md', 'markdown', 'txt']

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function loadCategories() {
  try {
    categories.value = await categoryApi.tree(channelKey.value, false)
    flatCategories.value = []
    flatten(categories.value, 0)
  } catch (e) { /* ignore */ }
}

function flatten(nodes, depth) {
  for (const n of nodes) {
    flatCategories.value.push({ id: n.id, name: '　'.repeat(depth) + (depth ? '└ ' : '') + n.name })
    if (n.children && n.children.length) flatten(n.children, depth + 1)
  }
}

function onChannelChange() {
  categoryId.value = null
  loadCategories()
}

function extOf(name) {
  const i = name.lastIndexOf('.')
  return i < 0 ? '' : name.slice(i + 1).toLowerCase()
}

function fileSupported(file) {
  return SUPPORTED.includes(extOf(file.name))
}

function addFiles(list) {
  const arr = Array.from(list || [])
  let skipped = 0
  for (const f of arr) {
    if (!fileSupported(f)) { skipped++; continue }
    if (!files.value.some(x => x.name === f.name && x.size === f.size)) files.value.push(f)
  }
  if (skipped) showToast(`已跳过 ${skipped} 个不支持的格式`, 'error')
}

function onFileChange(e) {
  addFiles(e.target.files)
  e.target.value = ''
}

function onDrop(e) {
  dragOver.value = false
  addFiles(e.dataTransfer.files)
}

function removeFile(i) { files.value.splice(i, 1) }

function fmtSize(n) {
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}

async function startImport() {
  if (!files.value.length) { showToast('请先选择要导入的文件', 'error'); return }
  if (!createCategory.value && !categoryId.value) {
    showToast('请选择目标栏目，或勾选自动创建栏目', 'error')
    return
  }
  if (createCategory.value && !categoryName.value.trim() && !categoryId.value) {
    showToast('请填写要自动创建的栏目名称', 'error')
    return
  }
  importing.value = true
  results.value = []
  const queue = [...files.value]
  let ok = 0
  let fail = 0
  while (queue.length) {
    const f = queue.shift()
    try {
      const r = await articleApi.importFile(f, {
        categoryId: categoryId.value || '',
        channelKey: channelKey.value,
        title: '',
        status: status.value,
        toKnowledge: toKnowledge.value,
        createCategory: createCategory.value && !categoryId.value,
        categoryName: categoryName.value
      })
      results.value.push({ name: f.name, ok: true, title: r.title, images: r.imageCount, articleId: r.articleId, docId: r.docId })
      ok++
    } catch (e) {
      results.value.push({ name: f.name, ok: false, msg: e.message })
      fail++
    }
  }
  importing.value = false
  files.value = []
  showToast(`导入完成：成功 ${ok} 个，失败 ${fail} 个`, fail ? 'error' : 'success')
}

const statusLabel = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布' }

function goList() { router.push('/admin/articles') }
function preview(r) {
  if (r.articleId) window.open('/?article=' + r.articleId, '_blank')
}

onMounted(loadCategories)
</script>

<template>
  <div class="admin-page import-page">
    <div class="page-head">
      <h2>文件导入生成文章</h2>
      <button class="km-btn" @click="goList">返回文章列表</button>
    </div>

    <div class="sec-note">
      上传 PDF / Word / PPT / Excel / Markdown / TXT 等文件，系统会自动解析并<strong>保留原文图片与表格结构</strong>，直接生成可在前台在线阅读的文章。
      勾选「同步进知识库」后，AI 问答也能检索这些文档，且回答里的来源可点击打开带图原版。
    </div>

    <div class="import-grid">
      <div class="sec-card">
        <div class="sec-card-title">1. 选择目标栏目</div>
        <div class="sec-row">
          <label>频道</label>
          <select v-model="channelKey" class="tb-select" @change="onChannelChange">
            <option value="U9">U9</option>
            <option value="EL">elearning</option>
            <option value="Netserver">企业平台</option>
            <option value="Flow">公司流程</option>
            <option value="IT">电脑系统及网络</option>
            <option value="APP">手机应用</option>
          </select>
        </div>
        <div class="sec-row">
          <label>栏目</label>
          <select v-model="categoryId" class="tb-select" :disabled="createCategory">
            <option :value="null">请选择栏目</option>
            <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
          </select>
        </div>
        <div class="sec-row">
          <label><input type="checkbox" v-model="createCategory" /> 自动创建栏目</label>
          <input v-if="createCategory" v-model="categoryName" class="tb-input" placeholder="栏目名称，例如：U9操作手册" />
        </div>
        <div class="sec-hint">未选择栏目时会自动创建「文件导入」栏目。自动创建栏目时忽略上面的栏目选择。</div>
      </div>

      <div class="sec-card">
        <div class="sec-card-title">2. 导入选项</div>
        <div class="sec-row">
          <label>发布状态</label>
          <select v-model="status" class="tb-select">
            <option value="PUBLISHED">直接发布</option>
            <option value="PENDING">待审核</option>
            <option value="DRAFT">草稿</option>
          </select>
        </div>
        <div class="sec-row">
          <label><input type="checkbox" v-model="toKnowledge" /> 同步进知识库</label>
        </div>
        <div class="sec-hint">同步进知识库后，AI 问答可检索；生成摘要/FAQ 默认关闭，仅做向量化。</div>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">3. 选择文件（支持多选）</div>
      <div
        class="dropzone"
        :class="{ over: dragOver }"
        @dragover.prevent="dragOver = true"
        @dragleave.prevent="dragOver = false"
        @drop.prevent="onDrop"
        @click="fileInput && fileInput.click()"
      >
        <div class="dz-ico">＋</div>
        <div class="dz-main">点击选择文件，或将文件拖拽到这里</div>
        <div class="dz-sub">支持 PDF / DOCX / DOC / PPTX / PPT / XLSX / XLS / CSV / MD / TXT，单个建议不超过 100MB</div>
        <input ref="fileInput" type="file" multiple :accept="ACCEPT" style="display:none" @change="onFileChange" />
      </div>

      <div v-if="files.length" class="file-list">
        <div v-for="(f, i) in files" :key="i" class="file-item">
          <span class="fi-ico">▤</span>
          <span class="fi-name">{{ f.name }}</span>
          <span class="fi-size">{{ fmtSize(f.size) }}</span>
          <button class="fi-del" @click="removeFile(i)">移除</button>
        </div>
      </div>

      <div class="sec-actions">
        <button class="km-btn primary" :disabled="importing || !files.length" @click="startImport">
          {{ importing ? '导入中…' : '开始导入（' + files.length + '）' }}
        </button>
        <span v-if="importing" class="sec-dirty">正在逐个解析并生成文章，请勿关闭页面…</span>
      </div>
    </div>

    <div v-if="results.length" class="sec-card">
      <div class="sec-card-title">导入结果</div>
      <div v-for="(r, i) in results" :key="i" class="result-row" :class="r.ok ? 'ok' : 'bad'">
        <span class="rr-mark">{{ r.ok ? '✓' : '✗' }}</span>
        <div class="rr-body">
          <b>{{ r.name }}</b>
          <span v-if="r.ok" class="rr-ok">已生成《{{ r.title }}》· {{ r.images }} 张图 · {{ statusLabel[r.status] || r.status }}</span>
          <span v-else class="rr-err">{{ r.msg }}</span>
        </div>
        <button v-if="r.ok" class="km-btn" @click="preview(r)">前台查看</button>
      </div>
    </div>

    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>

<style scoped>
.import-page { max-width: 1080px; }
.sec-note { background: #fff9e8; border: 1px solid #f5e3ab; color: #946a15; padding: 11px 14px; font-size: 13px; margin-bottom: 16px; line-height: 1.7; border-radius: 8px; }
.sec-note strong { color: #8a6010; }
.import-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
@media (max-width: 900px) { .import-grid { grid-template-columns: 1fr; } }
.sec-card { background: #fff; border: 1px solid #eceff5; padding: 18px 20px; margin-bottom: 14px; border-radius: 12px; box-shadow: 0 1px 3px rgba(16,24,40,.04); }
.sec-card-title { font-weight: 600; color: #1e293b; margin-bottom: 12px; font-size: 14px; }
.sec-card-desc { color: #94a3b8; font-size: 13px; line-height: 1.7; margin-bottom: 14px; }
.sec-row { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; flex-wrap: wrap; }
.sec-row label { width: 110px; flex-shrink: 0; color: #526075; font-size: 13px; font-weight: 500; display: flex; align-items: center; gap: 6px; }
.sec-row label input[type=checkbox] { width: auto; }
.sec-hint { color: #94a3b8; font-size: 12px; margin-top: 6px; line-height: 1.6; }
.tb-select, .tb-input { height: 38px; border: 1px solid #e4e9f2; border-radius: 10px; padding: 0 13px; font-size: 13px; font-family: inherit; outline: none; flex: 1; min-width: 160px; box-sizing: border-box; transition: border-color .16s, box-shadow .16s; }
.tb-select { appearance: none; -webkit-appearance: none; cursor: pointer; padding-right: 34px; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 24 24' fill='none' stroke='%2364748b' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E"); background-repeat: no-repeat; background-position: right 12px center; }
.tb-select:focus, .tb-input:focus { border-color: #8aa2ff; box-shadow: 0 0 0 3px rgba(59,91,219,.12); }
.dropzone { border: 2px dashed #cbd5e1; border-radius: 12px; padding: 28px 16px; text-align: center; cursor: pointer; transition: all .15s; background: #fafcff; }
.dropzone:hover, .dropzone.over { border-color: #3b5bdb; background: #f5f7ff; }
.dz-ico { font-size: 32px; color: #3b5bdb; line-height: 1; }
.dz-main { font-size: 14px; color: #475569; margin: 10px 0 4px; font-weight: 500; }
.dz-sub { font-size: 12px; color: #94a3b8; }
.file-list { margin-top: 14px; }
.file-item { display: flex; align-items: center; gap: 10px; padding: 9px 12px; border: 1px solid #eef1f6; border-radius: 8px; margin-bottom: 8px; font-size: 13px; }
.fi-ico { color: #3b5bdb; }
.fi-name { flex: 1; color: #1e293b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.fi-size { color: #94a3b8; font-size: 12px; }
.fi-del { border: 0; background: none; color: #dc2626; font-size: 12px; cursor: pointer; }
.sec-actions { display: flex; align-items: center; gap: 14px; margin-top: 16px; }
.sec-dirty { color: #d97706; font-size: 13px; }
.result-row { display: flex; align-items: center; gap: 12px; padding: 10px 12px; border: 1px solid #eef1f6; border-radius: 8px; margin-bottom: 8px; }
.result-row.ok .rr-mark { color: #16a34a; font-weight: 700; }
.result-row.bad .rr-mark { color: #dc2626; font-weight: 700; }
.rr-body { flex: 1; display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.rr-body b { font-size: 13px; color: #1e293b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.rr-ok { font-size: 12px; color: #16a34a; }
.rr-err { font-size: 12px; color: #dc2626; }
.km-toast { position: fixed; top: 20px; left: 50%; transform: translateX(-50%); padding: 10px 20px; background: #1e293b; color: #fff; z-index: 999; font-size: 13px; border-radius: 8px; box-shadow: 0 12px 32px rgba(16,24,40,.22); }
.km-toast.success { background: #1a7f43; }
.km-toast.error { background: #d64545; }
</style>
