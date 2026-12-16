<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { useRoute } from 'vue-router'
import { fileApi } from '../../api'
import Pager from '../../components/Pager.vue'

const route = useRoute()
const files = ref([])
const toast = ref(null)
const uploading = ref(false)
const current = ref(1)
const pageSize = ref(15)

const imageExts = ['.jpg', '.jpeg', '.png', '.gif', '.bmp', '.webp', '.svg', '.ico']
const isImageMode = computed(() => route.query.type !== 'attachment')

const visibleFiles = computed(() => {
  return files.value.filter(f => {
    const lower = f.name.toLowerCase()
    const isImg = imageExts.some(ext => lower.endsWith(ext))
    return isImageMode.value ? isImg : !isImg
  })
})

const pagedFiles = computed(() => visibleFiles.value.slice((current.value - 1) * pageSize.value, current.value * pageSize.value))

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  try { files.value = await fileApi.list() } catch (e) { showToast(e.message, 'error') }
}

async function onUpload(e) {
  const list = Array.from(e.target.files || [])
  if (!list.length) return
  uploading.value = true
  try {
    for (const f of list) await fileApi.upload(f)
    showToast(`已上传 ${list.length} 个文件`, 'success')
    load()
  } catch (err) { showToast(err.message, 'error') } finally {
    uploading.value = false
  }
  e.target.value = ''
}

async function remove(row) {
  if (!confirm(`确定删除 ${row.name}？若被文章引用将无法删除。`)) return
  try {
    await fileApi.remove(row.url)
    showToast('已删除', 'success')
    load()
  } catch (e) { showToast(e.message, 'error') }
}

function formatSize(size) {
  if (!size) return '0 B'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / 1024 / 1024).toFixed(1) + ' MB'
}

watch(() => route.query.type, () => { current.value = 1 })
onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>{{ isImageMode ? '图片管理' : '附件管理' }}</h2>
      <label class="km-btn primary upload-btn">
        {{ uploading ? '上传中...' : (isImageMode ? '+ 上传图片' : '+ 上传附件') }}
        <input type="file" :accept="isImageMode ? 'image/*' : '*'" multiple style="display:none" @change="onUpload">
      </label>
    </div>

    <div v-if="isImageMode" class="file-grid">
      <div v-for="f in pagedFiles" :key="f.url" class="file-card">
        <div class="file-thumb"><img :src="f.url" :alt="f.name"></div>
        <div class="file-name" :title="f.name">{{ f.name }}</div>
        <div class="file-url" :title="f.url">{{ f.url }}</div>
        <div class="file-ops">
          <a :href="f.url" target="_blank">查看</a>
          <a class="danger" @click="remove(f)">删除</a>
        </div>
      </div>
      <div v-if="!visibleFiles.length" class="km-empty" style="width:100%">暂无图片</div>
    </div>

    <div v-else class="file-list">
      <div class="fl-head">
        <span>文件名</span><span>大小</span><span>路径</span><span>操作</span>
      </div>
      <div v-for="f in pagedFiles" :key="f.url" class="fl-row">
        <span :title="f.name">{{ f.name }}</span>
        <span>{{ formatSize(f.size) }}</span>
        <span :title="f.url">{{ f.url }}</span>
        <span class="fl-ops">
          <a :href="f.url" target="_blank">下载</a>
          <a class="danger" @click="remove(f)">删除</a>
        </span>
      </div>
      <div v-if="!visibleFiles.length" class="km-empty">暂无附件</div>
    </div>

    <Pager v-if="visibleFiles.length" v-model:current="current" v-model:page-size="pageSize" :total="visibleFiles.length" :storage-key="isImageMode ? 'file-img' : 'file-att'" />

    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>

<style scoped>
.file-list { margin-top: 12px; background: #fff; border: 1px solid #eceff5; border-radius: 12px; overflow: hidden; }
.fl-head, .fl-row {
  display: grid;
  grid-template-columns: 1.4fr 90px 2fr 100px;
  gap: 10px;
  align-items: center;
  padding: 10px 14px;
  border-bottom: 1px solid #f0f2f7;
  font-size: 12px;
}
.fl-head { background: #f8fafc; font-weight: 600; color: #7c8aa5; }
.fl-row:hover { background: #f8faff; }
.fl-row > span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.fl-ops a { color: #3b5bdb; cursor: pointer; margin-right: 10px; font-weight: 500; }
.fl-ops a.danger { color: #dc2626; }
</style>
