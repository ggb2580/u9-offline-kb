<script setup>
import { ref, reactive, onMounted } from 'vue'
import { securityApi } from '../../api'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const expanded = ref(null)
const toast = ref(null)

const filters = reactive({
  operator: '',
  ip: '',
  module: '',
  status: '',
  start: '',
  end: ''
})
const pagination = reactive({ current: 1, size: 15 })

const modules = [
  { value: '', label: '全部模块' },
  { value: '文章管理', label: '文章管理' },
  { value: '栏目管理', label: '栏目管理' },
  { value: '文件管理', label: '文件管理' },
  { value: '用户权限', label: '用户权限' },
  { value: '安全设置', label: '安全设置' },
  { value: '认证', label: '认证' }
]

function showToast(msg, type = '') {
  toast.value = { msg, type }
  setTimeout(() => { toast.value = null }, 2800)
}

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }

async function load() {
  loading.value = true
  try {
    const params = { current: pagination.current, size: pagination.size }
    Object.keys(filters).forEach(k => { if (filters[k]) params[k] = filters[k] })
    const data = await securityApi.logs(params)
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function search() {
  pagination.current = 1
  load()
}

function reset() {
  Object.keys(filters).forEach(k => { filters[k] = '' })
  pagination.current = 1
  load()
}

function changePage(p) {
  pagination.current = p
  load()
}

function toggleDetail(id) {
  expanded.value = expanded.value === id ? null : id
}

function statusLabel(r) {
  if (r.status === 401) return '鉴权拦截'
  if (r.status === 403) return 'IP拦截'
  if (r.status === 429) return '限流拦截'
  if (r.success) return '成功'
  return '失败'
}

function statusClass(r) {
  if (r.status === 401 || r.status === 403 || r.status === 429) return 'blocked'
  return r.success ? 'ok' : 'fail'
}

const totalPages = () => Math.max(1, Math.ceil(total.value / pagination.size))

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>操作日志</h2>
      <button class="km-btn" @click="load" :disabled="loading">刷新</button>
    </div>
    <div class="log-note">自动记录后台所有敏感操作与被拦截的访问，含操作账号、角色、来源 IP、时间、请求参数与结果。前台只读浏览不记录。</div>

    <div class="log-filters">
      <input v-model="filters.operator" @keyup.enter="search" placeholder="操作人" />
      <input v-model="filters.ip" @keyup.enter="search" placeholder="IP" />
      <select v-model="filters.module">
        <option v-for="m in modules" :key="m.value" :value="m.value">{{ m.label }}</option>
      </select>
      <select v-model="filters.status">
        <option value="">全部结果</option>
        <option value="200">成功(200)</option>
        <option value="401">鉴权拦截(401)</option>
        <option value="403">IP拦截(403)</option>
        <option value="429">限流拦截(429)</option>
      </select>
      <input type="datetime-local" v-model="filters.start" />
      <span class="tilde">~</span>
      <input type="datetime-local" v-model="filters.end" />
      <button class="km-btn primary" @click="search">查询</button>
      <button class="km-btn" @click="reset">重置</button>
    </div>

    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:150px">时间</th>
            <th style="width:100px">操作人</th>
            <th style="width:90px">角色</th>
            <th style="width:130px">来源IP</th>
            <th style="width:90px">模块</th>
            <th style="width:90px">操作</th>
            <th style="width:70px">方法</th>
            <th style="width:90px">结果</th>
            <th style="width:70px">耗时</th>
            <th style="width:60px">详情</th>
          </tr>
        </thead>
        <tbody>
          <template v-for="r in rows" :key="r.id">
            <tr class="log-row" @click="toggleDetail(r.id)">
              <td>{{ fmt(r.createdAt) }}</td>
              <td>{{ r.operator || '-' }}</td>
              <td>{{ r.role || '-' }}</td>
              <td>{{ r.ip || '-' }}</td>
              <td>{{ r.module || '-' }}</td>
              <td>{{ r.action || '-' }}</td>
              <td>{{ r.method }}</td>
              <td><span class="km-tag" :class="statusClass(r)">{{ statusLabel(r) }}</span></td>
              <td>{{ r.durationMs != null ? r.durationMs + 'ms' : '-' }}</td>
              <td><span class="expand-icon">{{ expanded === r.id ? '−' : '+' }}</span></td>
            </tr>
            <tr v-if="expanded === r.id" class="detail-row">
              <td colspan="10">
                <div class="detail-grid">
                  <div><b>请求路径：</b>{{ r.method }} {{ r.path }}</div>
                  <div><b>目标：</b>{{ r.target || '-' }}</div>
                  <div><b>HTTP 状态：</b>{{ r.status }}</div>
                  <div v-if="r.detail"><b>详细资料：</b><pre>{{ r.detail }}</pre></div>
                  <div v-if="r.errorMsg"><b>异常：</b><span class="err">{{ r.errorMsg }}</span></div>
                  <div><b>记录ID：</b>{{ r.id }}</div>
                </div>
              </td>
            </tr>
          </template>
          <tr v-if="!rows.length"><td colspan="10" class="km-empty">{{ loading ? '加载中...' : '暂无日志' }}</td></tr>
        </tbody>
      </table>
    </div>

    <div class="log-pager">
      <span>共 {{ total }} 条 · 第 {{ pagination.current }} / {{ totalPages() }} 页</span>
      <button class="km-btn" :disabled="pagination.current <= 1" @click="changePage(pagination.current - 1)">上一页</button>
      <button class="km-btn" :disabled="pagination.current >= totalPages()" @click="changePage(pagination.current + 1)">下一页</button>
      <select v-model.number="pagination.size" @change="search">
        <option :value="10">10 条/页</option>
        <option :value="15">15 条/页</option>
        <option :value="30">30 条/页</option>
        <option :value="50">50 条/页</option>
      </select>
    </div>

    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>

<style scoped>
.log-note { background: #f0f7ff; border: 1px solid #b8d4f0; color: #2c5a8c; padding: 9px 14px; font-size: 13px; margin-bottom: 14px; line-height: 1.6; }
.log-filters { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 14px; }
.log-filters input, .log-filters select { border: 1px solid #dcdfe6; padding: 6px 8px; font-size: 13px; font-family: inherit; }
.log-filters input { width: 130px; }
.log-filters input[type=datetime-local] { width: 175px; }
.tilde { color: #8f959e; }
.km-btn { padding: 6px 14px; border: 1px solid #c9cdd4; background: #fff; cursor: pointer; font-size: 13px; }
.km-btn.primary { background: #1a7f5a; color: #fff; border-color: #1a7f5a; }
.km-btn:disabled { opacity: .5; cursor: not-allowed; }
.log-row { cursor: pointer; }
.log-row:hover { background: #f5f7fa; }
.expand-icon { color: #1a7f5a; font-weight: 700; }
.detail-row td { background: #fafafa; padding: 12px 16px !important; }
.detail-grid { display: grid; gap: 6px; font-size: 13px; color: #4e5969; }
.detail-grid pre { margin: 4px 0 0; padding: 8px 10px; background: #fff; border: 1px solid #e5e6eb; white-space: pre-wrap; word-break: break-all; font-size: 12px; }
.err { color: #c0392b; }
.km-tag.ok { background: #e8f7ef; color: #1a7f5a; }
.km-tag.fail { background: #fdecec; color: #c0392b; }
.km-tag.blocked { background: #fff3e0; color: #d46b08; }
.log-pager { display: flex; align-items: center; gap: 10px; padding-top: 14px; font-size: 13px; color: #646a73; }
.log-pager select { border: 1px solid #dcdfe6; padding: 5px 8px; font-size: 13px; }
.km-toast { position: fixed; top: 20px; left: 50%; transform: translateX(-50%); padding: 10px 20px; background: #323232; color: #fff; z-index: 999; font-size: 14px; }
.km-toast.success { background: #1a7f5a; }
.km-toast.error { background: #c0392b; }
</style>
