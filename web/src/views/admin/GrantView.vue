<script setup>
import { ref, onMounted, watch } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { useRoute } from 'vue-router'
import { accessApi } from '../../api'

const route = useRoute()
const account = ref('')
const users = ref([])
const u9Modules = ref([])
const granted = ref([])
const moduleCodes = ref([])
const inputModule = ref('')
const toast = ref(null)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function init() {
  try {
    const [us, codes] = await Promise.all([accessApi.users(), accessApi.moduleCodes()])
    users.value = us || []
    moduleCodes.value = codes || []
  } catch (e) { showToast(e.message, 'error') }
  if (route.query.account) {
    account.value = route.query.account
    query()
  }
}

async function query() {
  if (!account.value.trim()) { showToast('请输入账号', 'error'); return }
  try {
    const [mods, grants] = await Promise.all([
      accessApi.visibleModules(account.value.trim()),
      accessApi.granted(account.value.trim())
    ])
    u9Modules.value = [...mods]
    granted.value = [...grants]
  } catch (e) { showToast(e.message, 'error') }
}

function onUserChange() { query() }

async function addGrant() {
  const code = inputModule.value.trim()
  if (!code) return
  if (!account.value.trim()) { showToast('请先查询账号', 'error'); return }
  try {
    await accessApi.grant({ account: account.value.trim(), modules: [code] })
    inputModule.value = ''
    showToast('授权已添加', 'success')
    if (!moduleCodes.value.includes(code)) moduleCodes.value.push(code)
    query()
  } catch (e) { showToast(e.message, 'error') }
}

async function removeGrant(code) {
  try {
    await accessApi.revoke({ account: account.value.trim(), modules: [code] })
    showToast('授权已撤销', 'success')
    query()
  } catch (e) { showToast(e.message, 'error') }
}

watch(() => route.query.account, v => { if (v) { account.value = v; query() } })
onMounted(init)
</script>

<template>
  <div class="admin-page">
    <div class="page-head"><h2>权限授权</h2></div>
    <div class="form-panel">
      <div class="grant-query">
        <select v-model="account" class="tb-input user-select" @change="onUserChange">
          <option value="">选择用户</option>
          <option v-for="u in users" :key="u.id" :value="u.account">{{ u.name ? u.name + '（' + u.account + '）' : u.account }}</option>
        </select>
        <input v-model="account" class="tb-input" placeholder="或输入账号，如 zhangsan" @keyup.enter="query">
        <button class="km-btn primary" @click="query">查询权限</button>
      </div>

      <div v-if="account" class="grant-result">
        <div class="grant-block">
          <h3>用户当前可见模块（U9同步 + 后台授权合并）</h3>
          <div class="chips">
            <span v-for="m in u9Modules" :key="m" class="chip chip-blue">{{ m }}</span>
            <span v-if="!u9Modules.length" class="km-empty">无</span>
          </div>
        </div>

        <div class="grant-block">
          <h3>后台额外授权（可跨模块学习）</h3>
          <div class="chips">
            <span v-for="m in granted" :key="m" class="chip chip-green">
              {{ m }} <a @click="removeGrant(m)" title="撤销">×</a>
            </span>
            <span v-if="!granted.length" class="muted">暂无额外授权</span>
          </div>
          <div class="grant-add">
            <input v-model="inputModule" class="tb-input" list="module-code-options" placeholder="选择或输入模块编码，如 sal:so" @keyup.enter="addGrant">
            <datalist id="module-code-options">
              <option v-for="code in moduleCodes" :key="code" :value="code"></option>
            </datalist>
            <button class="km-btn" @click="addGrant">添加授权</button>
          </div>
        </div>
      </div>
      <div v-else class="km-empty">选择或输入账号查看并管理该用户的知识模块权限</div>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
