<script setup>
import { ref, computed, onMounted } from 'vue'
import { feedbackApi } from '../../api'
import { scheduleToast } from '../../utils/toast'
import Pager from '../../components/Pager.vue'

const items = ref([])
const filter = ref('PENDING')
const loading = ref(false)
const toast = ref(null)
const busyId = ref(null)
const current = ref(1)
const pageSize = ref(10)
const pagedItems = computed(() => items.value.slice((current.value - 1) * pageSize.value, current.value * pageSize.value))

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
    items.value = await feedbackApi.list(filter.value)
  } catch (e) {
    notify('加载失败：' + e.message)
  } finally {
    loading.value = false
  }
}

async function reject(item) {
  busyId.value = item.id
  try {
    await feedbackApi.reject(item.id)
    notify('已忽略')
    await load()
  } catch (e) {
    notify('操作失败：' + e.message)
  } finally {
    busyId.value = null
  }
}

async function approve(item, kind) {
  busyId.value = item.id
  try {
    if (kind === 'doc') {
      await feedbackApi.approveDoc(item.id)
      notify('已沉淀为知识文档（已重新解析建索引）')
    } else {
      await feedbackApi.approveFaq(item.id)
      notify('已沉淀为 FAQ（参与检索）')
    }
    await load()
  } catch (e) {
    notify('操作失败：' + e.message)
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<template>
  <div class="fb-page">
    <div class="fb-head">
      <div>
        <h2>反馈审核</h2>
        <p>用户对 AI 回答的点踩与纠错会进入这里。审核通过后才会沉淀进知识库，避免 AI 输出直接污染知识源。</p>
      </div>
      <select v-model="filter" @change="current = 1; load()">
        <option value="PENDING">待审核</option>
        <option value="APPROVED">已通过</option>
        <option value="REJECTED">已忽略</option>
        <option value="">全部</option>
      </select>
    </div>

    <div v-if="loading" class="fb-empty">加载中…</div>
    <div v-else-if="!items.length" class="fb-empty">当前筛选下暂无反馈</div>
    <div v-else class="fb-list">
      <div v-for="f in pagedItems" :key="f.id" class="fb-card">
        <div class="fb-meta">
          <span class="fb-status" :class="'fb-s-' + (f.status || '').toLowerCase()">
            {{ f.status === 'PENDING' ? '待审核' : f.status === 'APPROVED' ? '已通过' : '已忽略' }}
          </span>
          <span class="fb-rating" :class="f.rating === 1 ? 'good' : 'bad'">{{ f.rating === 1 ? '👍 有帮助' : '👎 有问题' }}</span>
          <span class="fb-time">{{ fmtTime(f.createdAt) }}</span>
        </div>
        <div class="fb-q"><b>问：</b>{{ f.question }}</div>
        <div class="fb-a"><b>原答：</b>{{ f.answer }}</div>
        <div v-if="f.correction" class="fb-c"><b>用户纠错：</b>{{ f.correction }}</div>
        <div v-if="f.status === 'PENDING'" class="fb-ops">
          <button class="fb-op primary" :disabled="busyId === f.id" @click="approve(f, 'doc')">沉淀为知识文档</button>
          <button class="fb-op" :disabled="busyId === f.id" @click="approve(f, 'faq')">沉淀为 FAQ</button>
          <button class="fb-op" :disabled="busyId === f.id" @click="reject(f)">忽略</button>
        </div>
      </div>
    </div>

    <Pager v-if="items.length" v-model:current="current" v-model:page-size="pageSize" :total="items.length" storage-key="feedback" />

    <div v-if="toast" class="fb-toast">{{ toast }}</div>
  </div>
</template>

<style scoped>
.fb-page { padding: 24px 28px; max-width: 1000px; }
.fb-head { display: flex; align-items: flex-start; gap: 16px; margin-bottom: 18px; }
.fb-head > div { flex: 1; }
.fb-head h2 { margin: 0 0 6px; font-size: 19px; color: #1e293b; font-weight: 600; }
.fb-head p { margin: 0; font-size: 13px; color: #94a3b8; line-height: 1.6; }
.fb-head select { height: 36px; padding: 0 34px 0 13px; border: 1px solid #e4e9f2; border-radius: 10px; font-size: 13px; color: #475569; background: #fff; cursor: pointer; appearance: none; -webkit-appearance: none; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 24 24' fill='none' stroke='%2364748b' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E"); background-repeat: no-repeat; background-position: right 12px center; }
.fb-empty { text-align: center; color: #94a3b8; font-size: 13px; padding: 50px 0; }
.fb-list { display: flex; flex-direction: column; gap: 12px; }
.fb-card { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; padding: 16px 18px; }
.fb-meta { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.fb-status { font-size: 11px; padding: 3px 10px; border-radius: 20px; font-weight: 600; }
.fb-s-pending { background: #fff7e8; color: #d97706; }
.fb-s-approved { background: #eafaf0; color: #16a34a; }
.fb-s-rejected { background: #f1f5f9; color: #94a3b8; }
.fb-rating { font-size: 12px; }
.fb-rating.good { color: #16a34a; }
.fb-rating.bad { color: #dc2626; }
.fb-time { margin-left: auto; font-size: 12px; color: #94a3b8; }
.fb-q, .fb-a, .fb-c { font-size: 13px; line-height: 1.7; color: #475569; margin-bottom: 6px; }
.fb-q b, .fb-a b, .fb-c b { color: #1e293b; }
.fb-c { background: #fff7f5; border: 1px solid #ffe4de; border-radius: 8px; padding: 8px 12px; }
.fb-ops { display: flex; gap: 8px; margin-top: 12px; padding-top: 12px; border-top: 1px solid #f1f4f9; }
.fb-op { height: 32px; padding: 0 14px; border: 1px solid #e2e8f0; background: #fff; color: #475569; border-radius: 7px; font-size: 12px; cursor: pointer; }
.fb-op:hover { border-color: #3b5bdb; color: #3b5bdb; }
.fb-op.primary { background: #3b5bdb; border-color: #3b5bdb; color: #fff; }
.fb-op.primary:hover { background: #2f49b3; }
.fb-op:disabled { opacity: .5; cursor: default; }
.fb-toast { position: fixed; right: 24px; bottom: 24px; background: #1e293b; color: #fff; font-size: 13px; padding: 12px 18px; border-radius: 8px; box-shadow: 0 6px 20px rgba(16,24,40,.2); z-index: 99; }
</style>
