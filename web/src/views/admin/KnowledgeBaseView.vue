<script setup>
import { ref, onMounted } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { knowledgeBaseApi, tenantApi } from '../../api'

const bases = ref([])
const tenants = ref([])
const loading = ref(false)
const toast = ref(null)
const showForm = ref(false)
const editing = ref(null)
const form = ref({ name: '', description: '', tenantId: '', chunkSize: 512, chunkOverlap: 80 })

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  loading.value = true
  try {
    const [b, t] = await Promise.all([knowledgeBaseApi.list(), tenantApi.list()])
    bases.value = b || []
    tenants.value = t || []
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function tenantName(code) {
  const t = tenants.value.find(x => x.code === code)
  return t ? t.name : (code || '全局')
}

function openCreate() {
  editing.value = null
  form.value = { name: '', description: '', tenantId: '', chunkSize: 512, chunkOverlap: 80 }
  showForm.value = true
}

function openEdit(b) {
  editing.value = b
  form.value = {
    name: b.name, description: b.description || '', tenantId: b.tenantId || '',
    chunkSize: b.chunkSize || 512, chunkOverlap: b.chunkOverlap || 80
  }
  showForm.value = true
}

async function submit() {
  if (!form.value.name.trim()) { showToast('请输入名称', 'error'); return }
  try {
    const payload = {
      name: form.value.name, description: form.value.description,
      tenantId: form.value.tenantId || null,
      chunkSize: Number(form.value.chunkSize) || 512,
      chunkOverlap: Number(form.value.chunkOverlap) || 80
    }
    if (editing.value) {
      await knowledgeBaseApi.update(editing.value.id, payload)
      showToast('已保存', 'success')
    } else {
      await knowledgeBaseApi.create(payload)
      showToast('已创建知识库', 'success')
    }
    showForm.value = false
    load()
  } catch (e) { showToast(e.message, 'error') }
}

async function removeBase(b) {
  if (!window.confirm('确认删除知识库 ' + b.name + '？')) return
  try { await knowledgeBaseApi.remove(b.id); showToast('已删除', 'success'); load() } catch (e) { showToast(e.message, 'error') }
}

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>知识库管理</h2>
      <div class="head-actions">
        <button class="km-btn" @click="load" :disabled="loading">刷新</button>
        <button class="km-btn primary" @click="openCreate">新增知识库</button>
      </div>
    </div>

    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:50px">ID</th>
            <th>名称</th>
            <th style="width:130px">所属租户</th>
            <th style="width:90px">分块大小</th>
            <th style="width:90px">重叠</th>
            <th>说明</th>
            <th style="width:120px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="b in bases" :key="b.id">
            <td>{{ b.id }}</td>
            <td>{{ b.name }}</td>
            <td>{{ tenantName(b.tenantId) }}</td>
            <td>{{ b.chunkSize }}</td>
            <td>{{ b.chunkOverlap }}</td>
            <td>{{ b.description || '-' }}</td>
            <td>
              <button class="km-btn xs" @click="openEdit(b)">编辑</button>
              <button class="km-btn xs danger" v-if="b.name !== '默认知识库'" @click="removeBase(b)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="showForm" class="modal-mask" @click.self="showForm = false">
      <div class="modal-box">
        <h3>{{ editing ? '编辑知识库' : '新增知识库' }}</h3>
        <div class="field"><label>名称</label><input v-model="form.name" /></div>
        <div class="field"><label>租户</label>
          <select v-model="form.tenantId">
            <option value="">（全局）</option>
            <option v-for="t in tenants" :key="t.code" :value="t.code">{{ t.name }}</option>
          </select>
        </div>
        <div class="field"><label>分块大小</label><input v-model="form.chunkSize" type="number" /></div>
        <div class="field"><label>重叠</label><input v-model="form.chunkOverlap" type="number" /></div>
        <div class="field"><label>说明</label><input v-model="form.description" /></div>
        <div class="modal-actions">
          <button class="km-btn" @click="showForm = false">取消</button>
          <button class="km-btn primary" @click="submit">保存</button>
        </div>
      </div>
    </div>

    <div id="toast" :class="{ show: !!toast }" class="page-toast">{{ toast && toast.msg }}</div>
  </div>
</template>

<style scoped>
.head-actions { display: flex; gap: 8px; }
.modal-mask { position: fixed; inset: 0; background: rgba(15,23,42,.35); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal-box { background: #fff; border-radius: 10px; padding: 22px; width: 440px; box-shadow: 0 10px 40px rgba(0,0,0,.2); }
.modal-box h3 { margin: 0 0 16px; font-size: 17px; }
.field { display: flex; align-items: center; margin-bottom: 12px; }
.field label { width: 80px; flex: none; color: #475569; font-size: 13px; }
.field input, .field select { flex: 1; padding: 7px 9px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 13px; }
.modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px; }
</style>
