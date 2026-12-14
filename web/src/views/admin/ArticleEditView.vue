<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { useRoute, useRouter } from 'vue-router'
import Vditor from 'vditor'
import 'vditor/dist/index.css'
import { articleApi, categoryApi, fileApi } from '../../api'

const route = useRoute()
const router = useRouter()
const isEdit = ref(false)
const form = ref({
  categoryId: null, channelKey: 'U9', title: '', summary: '',
  content: '', keywords: '', coverImage: '', sourceUrl: '', status: 'DRAFT', sortNo: 0
})
const categories = ref([])
const flatCategories = ref([])
const toast = ref(null)
const saving = ref(false)
const editorReady = ref(false)
let editor = null

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function loadCategories() {
  try {
    categories.value = await categoryApi.tree(form.value.channelKey, false)
    flatCategories.value = []
    flattenCategories(categories.value, 0)
  } catch (e) { /* ignore */ }
}

async function onChannelChange() {
  form.value.categoryId = null
  await loadCategories()
}

function flattenCategories(nodes, depth) {
  for (const n of nodes) {
    flatCategories.value.push({ id: n.id, name: '　'.repeat(depth) + (depth ? '└ ' : '') + n.name })
    if (n.children && n.children.length) flattenCategories(n.children, depth + 1)
  }
}

async function loadArticle() {
  if (!route.params.id) return
  isEdit.value = true
  try {
    const a = await articleApi.get(route.params.id)
    form.value = {
      categoryId: a.categoryId, channelKey: a.channelKey, title: a.title,
      summary: a.summary || '', content: a.content || '', keywords: a.keywords || '',
      coverImage: a.coverImage || '', sourceUrl: a.sourceUrl || '', status: a.status, sortNo: a.sortNo || 0
    }
  } catch (e) { showToast(e.message, 'error') }
}

function initEditor() {
  const raw = form.value.content || ''
  editor = new Vditor('article-editor', {
    height: 520,
    mode: 'ir',
    theme: 'classic',
    cdn: '/vditor',
    placeholder: '用 Markdown 写作：输入 # 变标题、**文字**加粗、- 变列表、> 变引用，输入即时渲染，可直接粘贴图片',
    outline: false,
    cache: false,
    toolbar: [
      'heading', 'bold', 'italic', 'strike', '|',
      'list', 'ordered-list', 'check', 'quote', '|',
      'link', 'image', 'table', '|',
      'code', 'inline-code', 'line', 'blockcode', '|',
      'undo', 'redo', '|',
      'preview', 'fullscreen'
    ],
    upload: {
      accept: 'image/*',
      multiple: false,
      handler: async files => {
        try {
          const info = await fileApi.upload(files[0])
          return info.url
        } catch (e) {
          showToast('图片上传失败：' + e.message, 'error')
          return null
        }
      }
    },
    after: () => {
      try {
        const md = raw.trimStart().startsWith('<') ? editor.html2md(raw) : raw
        editor.setValue(md)
      } catch (e) {
        editor.setValue(raw)
      }
      editorReady.value = true
    }
  })
}

async function save(status) {
  if (saving.value) return
  if (!form.value.title.trim()) { showToast('标题不能为空', 'error'); return }
  if (!form.value.categoryId) { showToast('请选择栏目', 'error'); return }
  form.value.content = editor ? editor.getHTML() : form.value.content
  saving.value = true
  try {
    const finalStatus = status || form.value.status
    const payload = { ...form.value, status: finalStatus }
    if (isEdit.value) payload.id = Number(route.params.id)
    if (isEdit.value) await articleApi.update(payload)
    else await articleApi.create(payload)
    const label = { DRAFT: '草稿', PENDING: '待审核', PUBLISHED: '已发布', OFFLINE: '已下架' }[finalStatus] || finalStatus
    showToast(status ? '已保存，状态：' + label : '已保存修改（保持' + label + '）', 'success')
    setTimeout(() => backToList(), 800)
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

function backToList() { router.push({ path: '/admin/articles', query: { ...route.query } }) }
function cancel() { backToList() }

onMounted(async () => {
  await loadArticle()
  await loadCategories()
  await nextTick()
  initEditor()
})

onBeforeUnmount(() => {
  if (editor) { editor.destroy(); editor = null }
})
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>{{ isEdit ? '编辑文章' : '新增文章' }}</h2>
      <button class="km-btn" @click="cancel">返回列表</button>
    </div>

    <div class="form-panel">
      <div class="form-row">
        <label>标题 <span class="req">*</span></label>
        <input v-model="form.title" class="tb-input full" placeholder="请输入文章标题">
      </div>
      <div class="form-row two">
        <div>
          <label>频道</label>
          <select v-model="form.channelKey" class="tb-select full" @change="onChannelChange">
            <option value="U9">U9</option>
            <option value="EL">elearning</option>
            <option value="Netserver">企业平台</option>
            <option value="Flow">公司流程</option>
            <option value="IT">电脑系统及网络</option>
            <option value="APP">手机应用</option>
          </select>
        </div>
        <div>
          <label>所属栏目 <span class="req">*</span></label>
          <select v-model="form.categoryId" class="tb-select full">
            <option :value="null">请选择频道下的栏目</option>
            <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
          </select>
        </div>
      </div>
      <div class="form-row">
        <label>摘要</label>
        <input v-model="form.summary" class="tb-input full" placeholder="一句话描述（可选）">
      </div>
      <div class="form-row">
        <label>关键字</label>
        <input v-model="form.keywords" class="tb-input full" placeholder="多个关键字用逗号分隔">
      </div>
      <div class="form-row editor-row">
        <label>正文</label>
        <div class="editor-wrap">
          <div id="article-editor"></div>
          <div v-if="!editorReady" class="editor-loading">编辑器加载中...</div>
        </div>
      </div>
      <div class="form-row two">
        <div>
          <label>封面图 URL</label>
          <input v-model="form.coverImage" class="tb-input full" placeholder="/upload/...（可选）">
        </div>
        <div>
          <label>排序号</label>
          <input v-model.number="form.sortNo" type="number" class="tb-input full">
        </div>
      </div>
      <div class="form-actions">
        <button v-if="isEdit" class="km-btn primary" :disabled="saving" @click="save()">保存修改</button>
        <template v-if="!isEdit">
          <button class="km-btn" :disabled="saving" @click="save('DRAFT')">保存草稿</button>
          <button class="km-btn primary" :disabled="saving" @click="save('PENDING')">提交审核</button>
          <button class="km-btn primary" :disabled="saving" @click="save('PUBLISHED')">直接发布</button>
        </template>
        <button v-if="isEdit && form.status !== 'PUBLISHED'" class="km-btn" :disabled="saving" @click="save('PUBLISHED')">发布上线</button>
        <button v-if="isEdit && form.status === 'PUBLISHED'" class="km-btn" :disabled="saving" @click="save('OFFLINE')">下架</button>
      </div>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>

<style scoped>
.form-panel { max-width: 1180px; }
.editor-row { align-items: flex-start; }
.editor-row > label { line-height: 32px; }
.editor-wrap { flex: 1; min-width: 0; position: relative; min-height: 560px; }
.editor-loading { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; color: #999; font-size: 13px; background: #fff; border: 1px solid #e2e8f2; border-radius: 10px; box-sizing: border-box; z-index: 2; }
</style>
