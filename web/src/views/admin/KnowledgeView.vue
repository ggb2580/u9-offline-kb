<script setup>
import { ref, onMounted } from 'vue'
import { knowledgeApi } from '../../api'
import { scheduleToast } from '../../utils/toast'

const docs = ref([])
const loading = ref(false)
const uploading = ref(false)
const toast = ref(null)
const reindexingId = ref(null)
const fileInput = ref(null)

function notify(msg) {
  toast.value = msg
  scheduleToast(() => { toast.value = null })
}

function fmtTime(t) {
  if (!t) return '-'
  const d = new Date(t)
  return (d.getMonth() + 1) + '/' + d.getDate() + ' ' + String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0')
}

async function load() {
  loading.value = true
  try {
    docs.value = await knowledgeApi.list()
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
    if (doc.status === 'READY') {
      notify('已入库：' + doc.chunkCount + ' 个知识片段')
    } else {
      notify('解析失败：' + (doc.errorMsg || '未知错误'))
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
    notify(r.status === 'READY' ? '已重建索引：' + r.chunkCount + ' 个片段' : '重建失败：' + (r.errorMsg || '未知错误'))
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
          <tr v-for="d in docs" :key="d.id">
            <td class="kw-title">
              <span class="kw-doc-ico">▤</span>
              <div>
                <b>{{ d.title }}</b>
                <small v-if="d.errorMsg" class="kw-err">{{ d.errorMsg }}</small>
              </div>
            </td>
            <td><span class="kw-tag">{{ (d.fileType || '-').toUpperCase() }}</span></td>
            <td>
              <span class="kw-status" :class="'kw-s-' + (d.status || '').toLowerCase()">
                {{ d.status === 'READY' ? '已就绪' : d.status === 'PARSING' ? '处理中' : '失败' }}
              </span>
            </td>
            <td>{{ d.chunkCount || 0 }}</td>
            <td>{{ d.charCount || 0 }}</td>
            <td class="kw-time">{{ fmtTime(d.updatedAt) }}</td>
            <td class="kw-ops">
              <button class="kw-op" :disabled="reindexingId === d.id" @click="reindex(d)">
                {{ reindexingId === d.id ? '重建中' : '重建索引' }}
              </button>
              <button class="kw-op kw-danger" @click="remove(d)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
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
.kw-table { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; overflow: hidden; }
.kw-table table { width: 100%; border-collapse: collapse; font-size: 13px; }
.kw-table th { background: #f8fafc; color: #64748b; font-weight: 600; text-align: left; padding: 11px 14px; border-bottom: 1px solid #e8ecf4; font-size: 12px; }
.kw-table td { padding: 12px 14px; border-bottom: 1px solid #f1f4f9; color: #475569; }
.kw-table tr:last-child td { border-bottom: 0; }
.kw-table tbody tr:hover { background: #fafcff; }
.kw-title { display: flex; align-items: center; gap: 10px; }
.kw-title b { color: #1e293b; font-weight: 600; }
.kw-doc-ico { width: 30px; height: 30px; border-radius: 8px; background: #eef3ff; color: #3b5bdb; display: flex; align-items: center; justify-content: center; font-size: 15px; flex-shrink: 0; }
.kw-err { display: block; color: #dc2626; font-size: 11px; margin-top: 3px; max-width: 300px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.kw-tag { background: #f1f5f9; color: #64748b; font-size: 11px; padding: 3px 8px; border-radius: 5px; }
.kw-status { font-size: 12px; padding: 3px 10px; border-radius: 20px; font-weight: 600; }
.kw-s-ready { background: #eafaf0; color: #16a34a; }
.kw-s-parsing { background: #fff7e8; color: #d97706; }
.kw-s-failed { background: #fef0f0; color: #dc2626; }
.kw-time { font-size: 12px; color: #94a3b8; }
.kw-ops { white-space: nowrap; }
.kw-op { border: 1px solid #e2e8f2; background: #fff; color: #475569; border-radius: 6px; padding: 5px 10px; font-size: 12px; cursor: pointer; margin-right: 6px; }
.kw-op:hover { border-color: #3b5bdb; color: #3b5bdb; }
.kw-op:disabled { opacity: .5; cursor: default; }
.kw-danger:hover { border-color: #dc2626; color: #dc2626; }
.kw-toast { position: fixed; right: 24px; bottom: 24px; background: #1e293b; color: #fff; font-size: 13px; padding: 12px 18px; border-radius: 8px; box-shadow: 0 6px 20px rgba(16,24,40,.2); z-index: 99; }
</style>
