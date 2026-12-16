<script setup>
import { ref, onMounted, watch, computed } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { useRouter, useRoute } from 'vue-router'
import { articleApi, categoryApi } from '../../api'

const router = useRouter()
const route = useRoute()
const list = ref([])
const total = ref(0)
const current = ref(1)
const size = ref(15)
const loading = ref(false)
const keyword = ref('')
const statusFilter = ref('')
const categories = ref([])
const toast = ref(null)
const jumpPage = ref(null)
const selectedIds = ref([])
const batchCategoryId = ref(null)
const batchStatus = ref('')
const batchBusy = ref(false)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))
const allSelected = computed(() => list.value.length > 0 && list.value.every(r => selectedIds.value.includes(r.id)))
const flatCategories = computed(() => flatten(categories.value))

function gotoJump() {
  const p = Number(jumpPage.value)
  if (!Number.isInteger(p) || p < 1) { showToast('请输入有效页码', 'error'); return }
  if (p > totalPages.value) { showToast('页码超出范围（共 ' + totalPages.value + ' 页）', 'error'); return }
  goPage(p)
  jumpPage.value = null
}

function changeSize() {
  current.value = 1
  load()
}

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  loading.value = true
  try {
    const params = { current: current.value, size: size.value }
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (statusFilter.value) params.status = statusFilter.value
    const res = await articleApi.page(params)
    list.value = res.records
    total.value = res.total
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  try {
    categories.value = await categoryApi.tree(null, false)
  } catch (e) { /* ignore */ }
}

function catName(id) {
  const all = flatten(categories.value)
  return all.find(c => c.id === id)?.name || '-'
}

function flatten(nodes, out = []) {
  for (const n of nodes) { out.push(n); if (n.children) flatten(n.children, out) }
  return out
}

function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }

function listQuery() {
  const q = {}
  if (current.value !== 1) q.page = String(current.value)
  if (size.value !== 15) q.size = String(size.value)
  if (keyword.value.trim()) q.keyword = keyword.value.trim()
  if (statusFilter.value) q.status = statusFilter.value
  return q
}

function doNew() { router.push({ path: '/admin/articles/new', query: listQuery() }) }
function doEdit(id) { router.push({ path: `/admin/articles/${id}/edit`, query: listQuery() }) }

async function changeStatus(row, status) {
  try {
    await articleApi.changeStatus(row.id, status)
    showToast('状态已更新', 'success')
    load()
  } catch (e) { showToast(e.message, 'error') }
}

async function doDelete(row) {
  if (!confirm(`确定删除「${row.title}」？`)) return
  try {
    await articleApi.delete(row.id)
    showToast('已删除', 'success')
    load()
  } catch (e) { showToast(e.message, 'error') }
}

function toggleAll() {
  if (allSelected.value) {
    const ids = new Set(list.value.map(r => r.id))
    selectedIds.value = selectedIds.value.filter(id => !ids.has(id))
  } else {
    const ids = new Set(selectedIds.value)
    list.value.forEach(r => ids.add(r.id))
    selectedIds.value = [...ids]
  }
}

function toggleOne(id) {
  const idx = selectedIds.value.indexOf(id)
  if (idx >= 0) selectedIds.value.splice(idx, 1)
  else selectedIds.value.push(id)
}

async function batchCategory() {
  if (!selectedIds.value.length) { showToast('请先勾选文章', 'error'); return }
  if (!batchCategoryId.value) { showToast('请选择目标栏目', 'error'); return }
  if (!confirm(`确定将选中的 ${selectedIds.value.length} 篇文章移动到所选栏目？`)) return
  batchBusy.value = true
  try {
    const n = await articleApi.batchCategory({ ids: selectedIds.value, categoryId: batchCategoryId.value })
    showToast(`已修改 ${n} 篇`, 'success')
    selectedIds.value = []
    load()
  } catch (e) { showToast(e.message, 'error') }
  finally { batchBusy.value = false }
}

async function batchChangeStatus() {
  if (!selectedIds.value.length) { showToast('请先勾选文章', 'error'); return }
  if (!batchStatus.value) { showToast('请选择目标状态', 'error'); return }
  if (!confirm(`确定将选中的 ${selectedIds.value.length} 篇文章设为「${batchStatus.value}」？`)) return
  batchBusy.value = true
  try {
    const n = await articleApi.batchStatus({ ids: selectedIds.value, status: batchStatus.value })
    showToast(`已更新 ${n} 篇`, 'success')
    selectedIds.value = []
    load()
  } catch (e) { showToast(e.message, 'error') }
  finally { batchBusy.value = false }
}

async function batchRemove() {
  if (!selectedIds.value.length) { showToast('请先勾选文章', 'error'); return }
  if (!confirm(`确定删除选中的 ${selectedIds.value.length} 篇文章？此操作不可恢复。`)) return
  batchBusy.value = true
  try {
    const n = await articleApi.batchDelete({ ids: selectedIds.value })
    showToast(`已删除 ${n} 篇`, 'success')
    selectedIds.value = []
    if (list.value.length === 0 && current.value > 1) current.value--
    load()
  } catch (e) { showToast(e.message, 'error') }
  finally { batchBusy.value = false }
}

function goPage(p) {
  current.value = p
  load()
}

const pageTitle = computed(() => route.query.status === 'PENDING' ? '待审核文章' : '文章列表')

function applyRouteStatus() {
  const q = route.query
  statusFilter.value = q.status || ''
  keyword.value = typeof q.keyword === 'string' ? q.keyword : ''
  const sz = Number(q.size)
  if ([10, 15, 30, 50].includes(sz)) size.value = sz
  const p = Number(q.page)
  current.value = Number.isInteger(p) && p >= 1 ? p : 1
  load()
}

onMounted(() => { loadCategories(); applyRouteStatus() })

watch(() => route.query.status, () => {
  statusFilter.value = route.query.status || ''
  keyword.value = ''
  current.value = 1
  load()
})
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>{{ pageTitle }}</h2>
      <button class="km-btn" @click="router.push('/admin/articles/import')">⇪ 批量导入</button>
      <button class="km-btn primary" @click="doNew">+ 新增文章</button>
    </div>
    <div v-if="selectedIds.length" class="batch-bar">
      <span class="batch-count">已选 <b>{{ selectedIds.length }}</b> 篇</span>
      <select v-model="batchCategoryId" class="tb-select" title="目标栏目">
        <option :value="null">选择栏目</option>
        <option v-for="c in flatCategories" :key="c.id" :value="c.id">{{ c.name }}</option>
      </select>
      <button class="km-btn" :disabled="batchBusy" @click="batchCategory">改栏目</button>
      <select v-model="batchStatus" class="tb-select" title="目标状态">
        <option value="">状态</option>
        <option value="DRAFT">草稿</option>
        <option value="PENDING">待审核</option>
        <option value="PUBLISHED">已发布</option>
        <option value="OFFLINE">已下架</option>
      </select>
      <button class="km-btn" :disabled="batchBusy" @click="batchChangeStatus">改状态</button>
      <button class="km-btn danger" :disabled="batchBusy" @click="batchRemove">批量删除</button>
      <button class="km-btn" :disabled="batchBusy" @click="selectedIds = []">取消选择</button>
    </div>
    <div class="toolbar">
      <input v-model="keyword" placeholder="标题/摘要/关键字" @keyup.enter="load" class="tb-input">
      <select v-model="statusFilter" @change="load" class="tb-select">
        <option value="">全部状态</option>
        <option value="DRAFT">草稿</option>
        <option value="PENDING">待审核</option>
        <option value="PUBLISHED">已发布</option>
        <option value="OFFLINE">已下架</option>
      </select>
      <button class="km-btn" @click="load">查询</button>
    </div>
    <div class="table-wrap">
      <table class="km-table">
        <thead>
          <tr>
            <th style="width:38px"><input type="checkbox" :checked="allSelected" @change="toggleAll" title="全选本页"></th>
            <th style="width:50px">ID</th>
            <th>标题</th>
            <th style="width:110px">栏目</th>
            <th style="width:90px">状态</th>
            <th style="width:150px">更新时间</th>
            <th style="width:210px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in list" :key="row.id" :class="{ 'row-selected': selectedIds.includes(row.id) }">
            <td><input type="checkbox" :checked="selectedIds.includes(row.id)" @change="toggleOne(row.id)"></td>
            <td>{{ row.id }}</td>
            <td class="title-cell">{{ row.title }}</td>
            <td>{{ catName(row.categoryId) }}</td>
            <td><span class="km-tag" :class="row.status">{{ row.status }}</span></td>
            <td>{{ fmt(row.updatedAt) }}</td>
            <td class="ops">
              <a @click="doEdit(row.id)">编辑</a>
              <a v-if="row.status !== 'PUBLISHED'" @click="changeStatus(row, 'PUBLISHED')">发布</a>
              <a v-if="row.status === 'PUBLISHED'" @click="changeStatus(row, 'OFFLINE')">下架</a>
              <a @click="doEdit(row.id)">预览</a>
              <a class="danger" @click="doDelete(row)">删除</a>
            </td>
          </tr>
          <tr v-if="!list.length"><td colspan="7" class="km-empty">暂无数据</td></tr>
        </tbody>
      </table>
    </div>
    <div class="pager">
      <span class="pager-total">共 <b>{{ total }}</b> 条 · 第 <b>{{ current }}</b> / {{ totalPages }} 页</span>
      <select v-model.number="size" class="tb-select" @change="changeSize" title="每页条数">
        <option :value="10">10 条/页</option>
        <option :value="15">15 条/页</option>
        <option :value="30">30 条/页</option>
        <option :value="50">50 条/页</option>
      </select>
      <button class="km-btn" :disabled="current <= 1" @click="goPage(1)">首页</button>
      <button class="km-btn" :disabled="current <= 1" @click="goPage(current - 1)">上一页</button>
      <button class="km-btn" :disabled="current >= totalPages" @click="goPage(current + 1)">下一页</button>
      <button class="km-btn" :disabled="current >= totalPages" @click="goPage(totalPages)">末页</button>
      <span class="pager-jump">跳至
        <input type="number" v-model="jumpPage" min="1" :max="totalPages" class="pager-input" @keyup.enter="gotoJump" placeholder="页码">
        页
      </span>
      <button class="km-btn" @click="gotoJump">跳转</button>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
