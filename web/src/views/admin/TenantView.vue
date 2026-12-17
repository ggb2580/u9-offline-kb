<script setup>
import { ref, onMounted } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { tenantApi, accessApi } from '../../api'

const tenants = ref([])
const users = ref([])
const loading = ref(false)
const toast = ref(null)
const showForm = ref(false)
const editing = ref(null)
const form = ref({ code: '', name: '', description: '' })

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  loading.value = true
  try {
    const [t, u] = await Promise.all([tenantApi.list(), accessApi.users()])
    tenants.value = t || []
    users.value = u || []
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function tenantName(code) {
  const t = tenants.value.find(x => x.code === code)
  return t ? t.name : (code || '-')
}

function openCreate() {
  editing.value = null
  form.value = { code: '', name: '', description: '' }
  showForm.value = true
}

function openEdit(t) {
  editing.value = t
  form.value = { code: t.code, name: t.name, description: t.description || '' }
  showForm.value = true
}

async function submit() {
  if (!form.value.code.trim() || !form.value.name.trim()) { showToast('请填写编码和名称', 'error'); return }
  try {
    if (editing.value) {
      await tenantApi.update(editing.value.id, { name: form.value.name, description: form.value.description })
      showToast('已保存', 'success')
    } else {
      await tenantApi.create({ code: form.value.code.trim(), name: form.value.name, description: form.value.description })
      showToast('已创建租户', 'success')
    }
    showForm.value = false
    load()
  } catch (e) { showToast(e.message, 'error') }
}

async function toggleEnabled(t) {
  try { await tenantApi.update(t.id, { enabled: !t.enabled }); t.enabled = !t.enabled; showToast('已更新', 'success') }
  catch (e) { showToast(e.message, 'error') }
}

async function removeTenant(t) {
  if (!window.confirm('确认删除租户 ' + t.name + '？')) return
  try { await tenantApi.remove(t.id); showToast('已删除', 'success'); load() } catch (e) { showToast(e.message, 'error') }
}

async function changeUserTenant(u, event) {
  const code = event.target.value || null
  try { await accessApi.setTenant(u.id, code); u.tenantId = code; showToast('已更新用户租户', 'success') }
  catch (e) { showToast(e.message, 'error') }
}

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>租户与隔离</h2>
      <div class="head-actions">
        <button class="km-btn" @click="load" :disabled="loading">刷新</button>
        <button class="km-btn primary" @click="openCreate">新增租户</button>
      </div>
    </div>

    <h3 class="section-title">租户</h3>
    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:50px">ID</th>
            <th>编码</th>
            <th>名称</th>
            <th>说明</th>
            <th style="width:80px">状态</th>
            <th style="width:150px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="t in tenants" :key="t.id">
            <td>{{ t.id }}</td>
            <td><code>{{ t.code }}</code></td>
            <td>{{ t.name }}</td>
            <td>{{ t.description || '-' }}</td>
            <td><span class="km-tag" :class="t.enabled ? 'PUBLISHED' : 'OFFLINE'">{{ t.enabled ? '启用' : '停用' }}</span></td>
            <td>
              <button class="km-btn xs" @click="openEdit(t)">编辑</button>
              <button class="km-btn xs" @click="toggleEnabled(t)">{{ t.enabled ? '停用' : '启用' }}</button>
              <button class="km-btn xs danger" @click="removeTenant(t)">删除</button>
            </td>
          </tr>
          <tr v-if="!tenants.length"><td colspan="6" class="empty">暂无租户，新增后可给用户和文档绑定</td></tr>
        </tbody>
      </table>
    </div>

    <h3 class="section-title">用户归属</h3>
    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:50px">ID</th>
            <th>账号</th>
            <th>姓名</th>
            <th style="width:200px">所属租户</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in users" :key="u.id">
            <td>{{ u.id }}</td>
            <td>{{ u.account }}</td>
            <td>{{ u.name || '-' }}</td>
            <td>
              <select :value="u.tenantId || ''" @change="changeUserTenant(u, $event)">
                <option value="">（全局，无租户）</option>
                <option v-for="t in tenants" :key="t.code" :value="t.code">{{ t.name }}</option>
              </select>
            </td>
          </tr>
          <tr v-if="!users.length"><td colspan="4" class="empty">暂无用户</td></tr>
        </tbody>
      </table>
    </div>

    <div v-if="showForm" class="modal-mask" @click.self="showForm = false">
      <div class="modal-box">
        <h3>{{ editing ? '编辑租户' : '新增租户' }}</h3>
        <div class="field"><label>编码</label><input v-model="form.code" :disabled="!!editing" placeholder="如 dept-finance" /></div>
        <div class="field"><label>名称</label><input v-model="form.name" /></div>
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
.section-title { font-size: 15px; margin: 18px 0 8px; color: #334155; }
.head-actions { display: flex; gap: 8px; }
.modal-mask { position: fixed; inset: 0; background: rgba(15,23,42,.35); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal-box { background: #fff; border-radius: 10px; padding: 22px; width: 420px; box-shadow: 0 10px 40px rgba(0,0,0,.2); }
.modal-box h3 { margin: 0 0 16px; font-size: 17px; }
.field { display: flex; align-items: center; margin-bottom: 12px; }
.field label { width: 70px; flex: none; color: #475569; font-size: 13px; }
.field input { flex: 1; padding: 7px 9px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 13px; }
.modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px; }
.empty { text-align: center; color: #94a3b8; }
code { color: #3b5bdb; }
select { padding: 5px 8px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 13px; max-width: 100%; }
</style>
