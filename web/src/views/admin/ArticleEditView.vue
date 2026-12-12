<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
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
const fileInput = ref(null)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  setTimeout(() => { toast.value = null }, 2600)
}

async function loadCategories() {
  try {
    categories.value = await categoryApi.tree(null, false)
    flatCategories.value = []
    flattenCategories(categories.value, 0)
  } catch (e) { /* ignore */ }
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

async function save(status) {
  if (!form.value.title.trim()) { showToast('标题不能为空', 'error'); return }
  if (!form.value.categoryId) { showToast('请选择栏目', 'error'); return }
  saving.value = true
  try {
    const payload = { ...form.value, status }
    if (isEdit.value) payload.id = Number(route.params.id)
    if (isEdit.value) await articleApi.update(payload)
    else await articleApi.create(payload)
    showToast(status === 'PENDING' ? '已保存并提交审核' : '已保存', 'success')
    setTimeout(() => router.push('/admin/articles'), 800)
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

async function onUpload(e) {
  const file = e.target.files[0]
  if (!file) return
  try {
    const info = await fileApi.upload(file)
    const tag = `<img src="${info.url}" alt="${info.name}">`
    form.value.content += (form.value.content ? '\n' : '') + tag
    showToast('图片已上传并插入正文', 'success')
  } catch (err) { showToast(err.message, 'error') }
  e.target.value = ''
}

function insertTag(tag) {
  form.value.content += tag
}

function cancel() { router.push('/admin/articles') }

onMounted(() => { loadCategories(); loadArticle() })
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
          <label>所属栏目 <span class="req">*</span></label>
          <select v-model="form.categoryId" class="tb-select full">
            <option :value="null">请选择栏目</option>
            <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
          </select>
        </div>
        <div>
          <label>频道</label>
          <select v-model="form.channelKey" class="tb-select full">
            <option value="U9">U9</option>
            <option value="EL">elearning</option>
            <option value="Netserver">企业平台</option>
            <option value="Flow">公司流程</option>
            <option value="IT">电脑系统及网络</option>
            <option value="APP">手机应用</option>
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
      <div class="form-row">
        <label>正文</label>
        <div class="editor">
          <div class="editor-toolbar">
            <button type="button" class="km-btn" @click="insertTag('<b>粗体</b>')">B</button>
            <button type="button" class="km-btn" @click="insertTag('<br>')">换行</button>
            <button type="button" class="km-btn" @click="fileInput && fileInput.click()">插入图片</button>
            <input ref="fileInput" type="file" accept="image/*" style="display:none" @change="onUpload">
            <span class="editor-hint">支持粘贴 HTML / 上传图片</span>
          </div>
          <textarea v-model="form.content" class="editor-area" placeholder="在这里编辑正文，可直接粘贴 HTML 或上传图片"></textarea>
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
        <button class="km-btn" :disabled="saving" @click="save('DRAFT')">保存草稿</button>
        <button class="km-btn primary" :disabled="saving" @click="save('PENDING')">提交审核</button>
        <button class="km-btn primary" :disabled="saving" @click="save('PUBLISHED')">直接发布</button>
      </div>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
