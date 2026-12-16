<script setup>
import { ref, computed, onMounted } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { useRouter } from 'vue-router'
import { accessApi } from '../../api'
import Pager from '../../components/Pager.vue'

const router = useRouter()
const users = ref([])
const loading = ref(false)
const toast = ref(null)
const busy = ref(null)
const current = ref(1)
const pageSize = ref(15)
const pagedUsers = computed(() => users.value.slice((current.value - 1) * pageSize.value, current.value * pageSize.value))

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  loading.value = true
  try { users.value = await accessApi.users() } catch (e) { showToast(e.message, 'error') } finally { loading.value = false }
}

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }

async function toggleEnabled(u) {
  const next = !u.enabled
  busy.value = u.id
  try {
    await accessApi.setEnabled(u.id, next)
    u.enabled = next
    showToast(next ? '已启用用户' : '已停用用户', 'success')
  } catch (e) { showToast(e.message, 'error') } finally { busy.value = null }
}

function manageGrants(u) {
  router.push({ path: '/admin/grants', query: { account: u.account } })
}

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>用户管理</h2>
      <button class="km-btn" @click="load" :disabled="loading">刷新</button>
    </div>
    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:50px">ID</th>
            <th>账号</th>
            <th>姓名</th>
            <th style="width:80px">状态</th>
            <th style="width:150px">创建时间</th>
            <th style="width:150px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in pagedUsers" :key="u.id">
            <td>{{ u.id }}</td>
            <td>{{ u.account }}</td>
            <td>{{ u.name || '-' }}</td>
            <td>
              <span class="km-tag" :class="u.enabled ? 'PUBLISHED' : 'OFFLINE'">{{ u.enabled ? '启用' : '停用' }}</span>
            </td>
            <td>{{ fmt(u.createdAt) }}</td>
            <td>
              <button class="km-btn mini" :disabled="busy === u.id" @click="toggleEnabled(u)">{{ u.enabled ? '停用' : '启用' }}</button>
              <button class="km-btn mini" @click="manageGrants(u)">权限</button>
            </td>
          </tr>
          <tr v-if="!users.length"><td colspan="6" class="km-empty">{{ loading ? '加载中...' : '暂无用户（用户首次从 U9 跳转或管理员授权时自动创建）' }}</td></tr>
        </tbody>
      </table>
    </div>
    <Pager v-model:current="current" v-model:page-size="pageSize" :total="users.length" storage-key="users" />
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
