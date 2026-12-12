<script setup>
import { ref, onMounted } from 'vue'
import { fileApi } from '../../api'

const files = ref([])
const toast = ref(null)
const uploading = ref(false)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  setTimeout(() => { toast.value = null }, 2600)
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

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>图片管理</h2>
      <label class="km-btn primary upload-btn">
        {{ uploading ? '上传中...' : '+ 上传图片' }}
        <input type="file" accept="image/*" multiple style="display:none" @change="onUpload">
      </label>
    </div>
    <div class="file-grid">
      <div v-for="f in files" :key="f.url" class="file-card">
        <div class="file-thumb"><img :src="f.url" :alt="f.name"></div>
        <div class="file-name" :title="f.name">{{ f.name }}</div>
        <div class="file-url" :title="f.url">{{ f.url }}</div>
        <div class="file-ops">
          <a :href="f.url" target="_blank">查看</a>
          <a class="danger" @click="remove(f)">删除</a>
        </div>
      </div>
      <div v-if="!files.length" class="km-empty" style="width:100%">暂无图片</div>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
