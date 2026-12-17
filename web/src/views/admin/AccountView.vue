<script setup>
import { ref, onMounted } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { adminAccountApi } from '../../api'

const accounts = ref([])
const sessions = ref([])
const roles = ref([])
const loading = ref(false)
const toast = ref(null)
const showForm = ref(false)
const editing = ref(null)
const form = ref({ username: '', password: '', realName: '', role: 'VIEWER' })
const pwdTarget = ref(null)
const pwdForm = ref({ oldPassword: '', newPassword: '' })

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  loading.value = true
  try {
    const [a, s, r] = await Promise.all([
      adminAccountApi.list(),
      adminAccountApi.sessions(),
      adminAccountApi.roles()
    ])
    accounts.value = a || []
    sessions.value = s || []
    roles.value = r || []
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function roleName(code) {
  const r = roles.value.find(x => x.code === code)
  return r ? r.name : code
}

function openCreate() {
  editing.value = null
  form.value = { username: '', password: '', realName: '', role: 'VIEWER' }
  showForm.value = true
}

function openEdit(u) {
  editing.value = u
  form.value = { username: u.username, password: '', realName: u.realName || '', role: u.role }
  showForm.value = true
}

async function submit() {
  if (!form.value.username.trim()) { showToast('请输入账号', 'error'); return }
  try {
    if (editing.value) {
      await adminAccountApi.update(editing.value.id, { realName: form.value.realName, role: form.value.role })
      showToast('已保存', 'success')
    } else {
      if (!form.value.password) { showToast('请输入初始密码', 'error'); return }
      await adminAccountApi.create({ username: form.value.username.trim(), password: form.value.password, realName: form.value.realName, role: form.value.role })
      showToast('已创建账号', 'success')
    }
    showForm.value = false
    load()
  } catch (e) { showToast(e.message, 'error') }
}

async function toggleEnabled(u) {
  try {
    await adminAccountApi.update(u.id, { enabled: !u.enabled })
    u.enabled = !u.enabled
    showToast(u.enabled ? '已启用' : '已停用', 'success')
  } catch (e) { showToast(e.message, 'error') }
}

function openPassword(u) {
  pwdTarget.value = u
  pwdForm.value = { oldPassword: '', newPassword: '' }
}

async function submitPassword() {
  if (!pwdForm.value.newPassword) { showToast('请输入新密码', 'error'); return }
  try {
    await adminAccountApi.changePassword(pwdTarget.value.id, pwdForm.value)
    showToast('密码已修改', 'success')
    pwdTarget.value = null
  } catch (e) { showToast(e.message, 'error') }
}

async function removeAccount(u) {
  if (u.builtin) return
  if (!window.confirm('确认删除账号 ' + u.username + '？')) return
  try { await adminAccountApi.remove(u.id); showToast('已删除', 'success'); load() } catch (e) { showToast(e.message, 'error') }
}

async function kick(s) {
  try { await adminAccountApi.revokeSession({ tokenPrefix: s.tokenPrefix }); showToast('已强制下线', 'success'); load() } catch (e) { showToast(e.message, 'error') }
}

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }
function fmtTime(ms) { return ms ? fmt(new Date(ms).toISOString()) : '-' }

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>管理员与权限</h2>
      <div class="head-actions">
        <button class="km-btn" @click="load" :disabled="loading">刷新</button>
        <button class="km-btn primary" @click="openCreate">新增管理员</button>
      </div>
    </div>

    <h3 class="section-title">管理员账号</h3>
    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:50px">ID</th>
            <th>账号</th>
            <th>姓名</th>
            <th style="width:120px">角色</th>
            <th style="width:80px">状态</th>
            <th style="width:150px">最近登录</th>
            <th style="width:200px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in accounts" :key="u.id">
            <td>{{ u.id }}</td>
            <td>{{ u.username }} <span v-if="u.builtin" class="km-tag">内置</span></td>
            <td>{{ u.realName || '-' }}</td>
            <td>{{ roleName(u.role) }}</td>
            <td>
              <span class="km-tag" :class="u.enabled ? 'PUBLISHED' : 'OFFLINE'">{{ u.enabled ? '启用' : '停用' }}</span>
            </td>
            <td>{{ fmt(u.lastLoginAt) }}</td>
            <td>
              <button class="km-btn xs" @click="openEdit(u)">编辑</button>
              <button class="km-btn xs" @click="openPassword(u)">改密</button>
              <button class="km-btn xs" v-if="!u.builtin" @click="toggleEnabled(u)">{{ u.enabled ? '停用' : '启用' }}</button>
              <button class="km-btn xs danger" v-if="!u.builtin" @click="removeAccount(u)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <h3 class="section-title">在线会话</h3>
    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th>会话标识</th>
            <th>账号</th>
            <th style="width:120px">角色</th>
            <th style="width:170px">登录时间</th>
            <th style="width:170px">过期时间</th>
            <th style="width:90px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in sessions" :key="s.tokenPrefix">
            <td><code>{{ s.tokenPrefix }}…</code></td>
            <td>{{ s.username }}</td>
            <td>{{ roleName(s.role) }}</td>
            <td>{{ fmtTime(s.issuedAt) }}</td>
            <td>{{ fmtTime(s.expiresAt) }}</td>
            <td><button class="km-btn xs danger" @click="kick(s)">强制下线</button></td>
          </tr>
          <tr v-if="!sessions.length"><td colspan="6" class="empty">暂无在线会话</td></tr>
        </tbody>
      </table>
    </div>

    <div v-if="showForm" class="modal-mask" @click.self="showForm = false">
      <div class="modal-box">
        <h3>{{ editing ? '编辑管理员' : '新增管理员' }}</h3>
        <div class="field"><label>账号</label><input v-model="form.username" :disabled="!!editing" /></div>
        <div class="field" v-if="!editing"><label>初始密码</label><input v-model="form.password" type="password" /></div>
        <div class="field"><label>姓名</label><input v-model="form.realName" /></div>
        <div class="field"><label>角色</label>
          <select v-model="form.role">
            <option v-for="r in roles" :key="r.code" :value="r.code">{{ r.name }} · {{ r.description }}</option>
          </select>
        </div>
        <div class="modal-actions">
          <button class="km-btn" @click="showForm = false">取消</button>
          <button class="km-btn primary" @click="submit">保存</button>
        </div>
      </div>
    </div>

    <div v-if="pwdTarget" class="modal-mask" @click.self="pwdTarget = null">
      <div class="modal-box">
        <h3>修改密码 · {{ pwdTarget.username }}</h3>
        <div class="field"><label>原密码</label><input v-model="pwdForm.oldPassword" type="password" /></div>
        <div class="field"><label>新密码</label><input v-model="pwdForm.newPassword" type="password" /></div>
        <div class="modal-actions">
          <button class="km-btn" @click="pwdTarget = null">取消</button>
          <button class="km-btn primary" @click="submitPassword">确定</button>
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
.field label { width: 80px; flex: none; color: #475569; font-size: 13px; }
.field input, .field select { flex: 1; padding: 7px 9px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 13px; }
.modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px; }
.empty { text-align: center; color: #94a3b8; }
code { color: #3b5bdb; }
</style>
