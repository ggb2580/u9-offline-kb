<script setup>
import { ref } from 'vue'
import { accessApi } from '../../api'

const account = ref('')
const u9Modules = ref([])
const granted = ref([])
const inputModule = ref('')
const toast = ref(null)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  setTimeout(() => { toast.value = null }, 2600)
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

async function addGrant() {
  const code = inputModule.value.trim()
  if (!code) return
  if (!account.value.trim()) { showToast('请先查询账号', 'error'); return }
  try {
    await accessApi.grant({ account: account.value.trim(), modules: [code] })
    inputModule.value = ''
    showToast('授权已添加', 'success')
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

</script>

<template>
  <div class="admin-page">
    <div class="page-head"><h2>权限授权</h2></div>
    <div class="form-panel">
      <div class="grant-query">
        <input v-model="account" class="tb-input" placeholder="输入用户账号，如 zhangsan" @keyup.enter="query">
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
            <input v-model="inputModule" class="tb-input" placeholder="输入模块编码，如 sal:so" @keyup.enter="addGrant">
            <button class="km-btn" @click="addGrant">添加授权</button>
          </div>
        </div>
      </div>
      <div v-else class="km-empty">输入账号查看并管理该用户的知识模块权限</div>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
