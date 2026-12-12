<script setup>
import { ref, onMounted } from 'vue'
import { accessApi } from '../../api'

const users = ref([])
const loading = ref(false)
const toast = ref(null)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  setTimeout(() => { toast.value = null }, 2600)
}

async function load() {
  loading.value = true
  try { users.value = await accessApi.users() } catch (e) { showToast(e.message, 'error') } finally { loading.value = false }
}

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>用户管理</h2>
      <button class="km-btn" @click="load">刷新</button>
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
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in users" :key="u.id">
            <td>{{ u.id }}</td>
            <td>{{ u.account }}</td>
            <td>{{ u.name || '-' }}</td>
            <td>
              <span class="km-tag" :class="u.enabled ? 'PUBLISHED' : 'OFFLINE'">{{ u.enabled ? '启用' : '停用' }}</span>
            </td>
            <td>{{ fmt(u.createdAt) }}</td>
          </tr>
          <tr v-if="!users.length"><td colspan="5" class="km-empty">{{ loading ? '加载中...' : '暂无用户（用户首次从 U9 跳转或管理员授权时自动创建）' }}</td></tr>
        </tbody>
      </table>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
