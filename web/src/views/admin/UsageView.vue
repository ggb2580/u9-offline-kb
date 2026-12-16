<script setup>
import { ref, computed, onMounted } from 'vue'
import { usageApi } from '../../api'
import { scheduleToast } from '../../utils/toast'

const stats = ref(null)
const balance = ref(null)
const loading = ref(false)
const toast = ref(null)

const hasBudget = computed(() => {
  const b = Number(stats.value && stats.value.budget || 0)
  return b > 0
})
const budgetUsed = computed(() => {
  const b = Number(stats.value && stats.value.budget || 0)
  const cost = Number(stats.value && stats.value.monthCost || 0)
  if (b <= 0) return 0
  return Math.min(100, Math.round(cost / b * 100))
})

async function load() {
  loading.value = true
  try {
    stats.value = await usageApi.stats() || null
  } catch (e) {
    stats.value = null
    scheduleToast(toast, '加载用量数据失败：' + (e.message || '未知错误'))
  } finally {
    loading.value = false
  }
  try {
    balance.value = await usageApi.balance() || null
  } catch (e) {
    balance.value = { available: false, message: '余额查询失败：' + (e.message || '未知错误') }
  }
}

function fmt(n) {
  const v = Number(n || 0)
  if (v >= 1000000) return (v / 1000000).toFixed(2) + 'M'
  if (v >= 1000) return (v / 1000).toFixed(1) + 'K'
  return String(v)
}

function maxDayTokens(rows) {
  let m = 0
  for (const r of rows || []) m = Math.max(m, Number(r.tokens || 0))
  return m || 1
}

function sourceLabel(name) {
  const map = { CHAT: '对话生成', RERANK: '检索重排', EMBED: '向量嵌入', UNDERSTAND: '意图理解' }
  return map[name] || name
}

onMounted(load)
</script>

<template>
  <div class="admin-page usage-page">
    <div class="page-head">
      <h2>AI 用量统计</h2>
    </div>

    <div v-if="loading" class="usage-loading">正在加载用量数据…</div>

    <template v-else-if="stats">
      <div class="usage-cards">
        <div class="usage-card">
          <div class="uc-label">今日 Token</div>
          <div class="uc-value">{{ fmt(stats.todayTokens) }}</div>
          <div class="uc-sub">{{ stats.todayCalls }} 次调用</div>
        </div>
        <div class="usage-card">
          <div class="uc-label">本月 Token</div>
          <div class="uc-value">{{ fmt(stats.monthTokens) }}</div>
          <div class="uc-sub">{{ stats.monthCalls }} 次调用</div>
        </div>
        <div class="usage-card">
          <div class="uc-label">本月估算花费</div>
          <div class="uc-value">¥{{ stats.monthCost }}</div>
          <div class="uc-sub">今日 ¥{{ stats.todayCost }}</div>
        </div>
        <div class="usage-card">
          <div class="uc-label">异常请求</div>
          <div class="uc-value" :class="{ warn: stats.errors > 0 }">{{ stats.errors }}</div>
          <div class="uc-sub">近 30 天失败次数</div>
        </div>
      </div>

      <div v-if="hasBudget" class="usage-budget">
        <div class="ub-head">
          <span>本月预算使用</span>
          <span>¥{{ stats.monthCost }} / ¥{{ stats.budget }}</span>
        </div>
        <div class="ub-track"><div class="ub-fill" :style="{ width: budgetUsed + '%' }"></div></div>
      </div>

      <div class="usage-grid">
        <div class="usage-panel">
          <div class="up-title">按模型拆分</div>
          <table class="usage-table">
            <thead><tr><th>模型</th><th>Token</th><th>估算花费</th></tr></thead>
            <tbody>
              <tr v-for="r in stats.byModel" :key="r.name">
                <td>{{ r.name }}</td><td>{{ fmt(r.tokens) }}</td><td>¥{{ r.cost }}</td>
              </tr>
              <tr v-if="!stats.byModel || !stats.byModel.length"><td colspan="3" class="empty">暂无数据</td></tr>
            </tbody>
          </table>
        </div>
        <div class="usage-panel">
          <div class="up-title">按接口类型拆分</div>
          <table class="usage-table">
            <thead><tr><th>来源</th><th>Token</th><th>估算花费</th></tr></thead>
            <tbody>
              <tr v-for="r in stats.bySource" :key="r.name">
                <td>{{ sourceLabel(r.name) }}</td><td>{{ fmt(r.tokens) }}</td><td>¥{{ r.cost }}</td>
              </tr>
              <tr v-if="!stats.bySource || !stats.bySource.length"><td colspan="3" class="empty">暂无数据</td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="usage-panel trend-panel">
        <div class="up-title">近 30 天 Token 趋势</div>
        <div class="trend-bars">
          <div v-for="r in stats.byDay" :key="r.name" class="trend-col" :title="r.name + '：' + fmt(r.tokens) + ' token'">
            <div class="trend-bar" :style="{ height: Math.max(3, Number(r.tokens) / maxDayTokens(stats.byDay) * 100) + '%' }"></div>
          </div>
          <div v-if="!stats.byDay || !stats.byDay.length" class="empty">暂无数据</div>
        </div>
      </div>

      <div class="usage-panel">
        <div class="up-title">账户余额</div>
        <div v-if="balance" class="balance-box">
          <template v-if="balance.available">
            <span class="bal-tag ok">余额接口可用</span>
            <pre class="bal-raw">{{ balance.raw }}</pre>
          </template>
          <template v-else>
            <span class="bal-tag">{{ balance.provider || '未配置厂商' }}</span>
            <span class="bal-msg">{{ balance.message || '请到厂商控制台查看余额' }}</span>
          </template>
        </div>
        <div class="usage-note">估算花费按内置模型单价折算，可在系统配置中用 price.模型.in / price.模型.out 覆盖（单位：元/百万 token）。余额接口仅对提供标准接口的厂商生效，查询由服务端发起。</div>
      </div>
    </template>

    <div v-else class="usage-loading">暂无用量数据</div>

    <div v-if="toast" class="uv-toast">{{ toast }}</div>
  </div>
</template>

<style scoped>
.usage-page { padding: 20px; }
.usage-loading { padding: 40px; text-align: center; color: #94a3b8; }
.usage-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 18px; }
.usage-card { background: #fff; border: 1px solid #e8ecf4; border-radius: 14px; padding: 20px; box-shadow: 0 2px 10px rgba(16,24,40,.04); }
.uc-label { font-size: 13px; color: #64748b; font-weight: 600; }
.uc-value { font-size: 28px; font-weight: 700; color: #1e293b; margin: 10px 0 4px; }
.uc-value.warn { color: #dc2626; }
.uc-sub { font-size: 12px; color: #94a3b8; }
.usage-budget { background: #fff; border: 1px solid #e8ecf4; border-radius: 14px; padding: 16px 20px; margin-bottom: 18px; }
.ub-head { display: flex; justify-content: space-between; font-size: 13px; color: #475569; font-weight: 600; margin-bottom: 10px; }
.ub-track { height: 8px; background: #eef2f9; border-radius: 999px; overflow: hidden; }
.ub-fill { height: 100%; background: linear-gradient(90deg, #3b5bdb, #22b8cf); border-radius: 999px; }
.usage-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 16px; }
.usage-panel { background: #fff; border: 1px solid #e8ecf4; border-radius: 14px; padding: 18px 20px; margin-bottom: 16px; }
.up-title { font-size: 14px; font-weight: 700; color: #1e293b; margin-bottom: 14px; }
.usage-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.usage-table th { text-align: left; color: #64748b; font-weight: 600; padding: 8px 10px; border-bottom: 1px solid #eef1f7; font-size: 12px; }
.usage-table td { padding: 9px 10px; border-bottom: 1px solid #f4f6fa; color: #475569; }
.usage-table tr:last-child td { border-bottom: 0; }
.empty { text-align: center; color: #b6c0d2; padding: 18px; }
.trend-bars { display: flex; align-items: flex-end; gap: 3px; height: 120px; }
.trend-col { flex: 1; height: 100%; display: flex; align-items: flex-end; }
.trend-bar { width: 100%; background: linear-gradient(180deg, #5b7cfa, #3b5bdb); border-radius: 3px 3px 0 0; min-height: 3px; }
.balance-box { display: flex; align-items: flex-start; gap: 12px; flex-wrap: wrap; }
.bal-tag { font-size: 12px; font-weight: 600; color: #64748b; background: #f1f5f9; padding: 5px 12px; border-radius: 999px; }
.bal-tag.ok { color: #0f9d58; background: #e8f7ee; }
.bal-msg { font-size: 13px; color: #64748b; }
.bal-raw { font-size: 12px; color: #475569; background: #f8fafc; padding: 10px 12px; border-radius: 8px; max-width: 100%; overflow: auto; }
.usage-note { font-size: 12px; color: #94a3b8; line-height: 1.6; margin-top: 12px; }
.uv-toast { position: fixed; top: 70px; left: 50%; transform: translateX(-50%); background: #dc2626; color: #fff; padding: 10px 18px; border-radius: 8px; font-size: 13px; z-index: 999; }
@media (max-width: 1000px) { .usage-cards { grid-template-columns: repeat(2, 1fr); } .usage-grid { grid-template-columns: 1fr; } }
</style>
