<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import request from '../../api'

const days = ref(7)
const data = ref(null)
const loading = ref(false)
let timer = null

const kpi = computed(() => (data.value && data.value.kpi) || {})
const daily = computed(() => (data.value && data.value.daily) || [])
const activity = computed(() => (data.value && data.value.activity) || { rows: [], cols: [], values: [] })
const tokenSources = computed(() => (data.value && data.value.tokenSources) || [])
const timings = computed(() => (data.value && data.value.timings) || [])
const tools = computed(() => (data.value && data.value.tools) || [])
const models = computed(() => (data.value && data.value.models) || [])
const sessions = computed(() => (data.value && data.value.sessions) || [])
const operationModules = computed(() => (data.value && data.value.operationModules) || [])
const operationActions = computed(() => (data.value && data.value.operationActions) || [])
const recentLogs = computed(() => (data.value && data.value.recentLogs) || [])
const userActivity = computed(() => (data.value && data.value.userActivity) || [])
const loginStats = computed(() => (data.value && data.value.loginStats) || {})
const errors = computed(() => (data.value && data.value.errors) || {})
const docStatus = computed(() => (data.value && data.value.docStatus) || [])
const contentStats = computed(() => (data.value && data.value.contentStats) || {})
const feedbackStatus = computed(() => (data.value && data.value.feedbackStatus) || [])
const feedbackStats = computed(() => (data.value && data.value.feedbackStats) || {})

const COLORS = ['#3b6ef6', '#16a34a', '#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#ec4899', '#84cc16', '#0ea5e9', '#a3e635']

const dailyMax = computed(() => Math.max(1, ...daily.value.map(d => d.tokens)))
const heatMax = computed(() => {
  let m = 1
  ;(activity.value.values || []).forEach(row => row.forEach(v => { if (Number(v) > m) m = Number(v) }))
  return m
})
const toolMax = computed(() => Math.max(1, ...tools.value.map(t => t.calls)))
const tokenTotal = computed(() => tokenSources.value.reduce((s, x) => s + (x.tokens || 0), 0))
const donutGradient = computed(() => {
  let acc = 0
  const parts = tokenSources.value.map((x, i) => {
    const v = Number(x.tokens) || 0
    const from = acc / (tokenTotal.value || 1) * 100
    acc += v
    const to = acc / (tokenTotal.value || 1) * 100
    return (COLORS[i % COLORS.length]) + ' ' + from.toFixed(2) + '% ' + to.toFixed(2) + '%'
  })
  return parts.length ? 'conic-gradient(' + parts.join(',') + ')' : 'conic-gradient(#e8ecf3 0 100%)'
})
const timingMax = computed(() => Math.max(1, ...timings.value.map(t => t.avgMs)))
const moduleMax = computed(() => Math.max(1, ...operationModules.value.map(m => m.count)))
const actionMax = computed(() => Math.max(1, ...operationActions.value.map(m => m.count)))

function fmt(n) {
  const v = Number(n || 0)
  if (v >= 1e6) return (v / 1e6).toFixed(2) + 'M'
  if (v >= 1e3) return (v / 1e3).toFixed(1) + 'K'
  return String(v)
}
function fmtDur(sec) {
  const s = Number(sec || 0)
  if (s >= 3600) return Math.floor(s / 3600) + 'h' + Math.floor((s % 3600) / 60) + 'm'
  if (s >= 60) return Math.floor(s / 60) + 'm' + (s % 60) + 's'
  return s + 's'
}
function heatColor(v) {
  const r = Math.max(0, Math.min(1, (Number(v) || 0) / heatMax.value))
  return 'rgba(59,110,246,' + (0.08 + r * 0.82).toFixed(2) + ')'
}
function timeShort(ts) {
  if (!ts) return '-'
  try { return new Date(ts).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }) } catch (e) { return String(ts) }
}
async function load() {
  loading.value = true
  try {
    data.value = await request.get('/admin/dashboard/overview', { params: { days: days.value } })
  } catch (e) {
    data.value = null
  } finally {
    loading.value = false
  }
}
function switchDays(d) { days.value = d; load() }

onMounted(() => {
  load()
  timer = setInterval(load, 30000)
})
onBeforeUnmount(() => { if (timer) clearInterval(timer) })
</script>

<template>
  <div class="dash">
    <div class="dash-top">
      <div class="dash-title-wrap">
        <span class="dash-logo">◈</span>
        <span class="dash-title">数据大屏</span>
        <span class="dash-sub">全站运营、Agent 用量、操作与异常监控</span>
      </div>
      <div class="dash-actions">
        <button class="dash-btn" @click="load" :disabled="loading">{{ loading ? '刷新中…' : '刷新' }}</button>
        <button class="dash-btn" :class="{ on: days === 1 }" @click="switchDays(1)">今日</button>
        <button class="dash-btn" :class="{ on: days === 7 }" @click="switchDays(7)">近 7 天</button>
        <button class="dash-btn" :class="{ on: days === 30 }" @click="switchDays(30)">近 30 天</button>
        <button class="dash-btn" :class="{ on: days === 90 }" @click="switchDays(90)">近 90 天</button>
      </div>
    </div>

    <div v-if="!data && loading" class="dash-loading">正在加载数据…</div>

    <template v-if="data">
      <!-- 全站 KPI -->
      <div class="dash-row kpi-grid">
        <div class="dash-kpi"><span class="dk-label">会话总数</span><b class="dk-val">{{ fmt(kpi.sessions) }}</b><span class="dk-sub">今日 {{ kpi.sessionsToday }} 个</span></div>
        <div class="dash-kpi"><span class="dk-label">Token 消耗</span><b class="dk-val">{{ fmt(kpi.tokens) }}</b><span class="dk-sub">调用 {{ fmt(kpi.calls) }} 次</span></div>
        <div class="dash-kpi"><span class="dk-label">预估费用</span><b class="dk-val">¥{{ Number(kpi.cost || 0).toFixed(2) }}</b><span class="dk-sub">按当前单价估算</span></div>
        <div class="dash-kpi"><span class="dk-label">请求成功率</span><b class="dk-val">{{ kpi.successRate }}%</b><span class="dk-sub">共 {{ fmt(kpi.calls) }} 次</span></div>
        <div class="dash-kpi"><span class="dk-label">工具调用</span><b class="dk-val">{{ fmt(kpi.toolCalls) }}</b><span class="dk-sub">平均 {{ kpi.calls ? (kpi.toolCalls / kpi.calls).toFixed(1) : 0 }} 次/调用</span></div>
        <div class="dash-kpi"><span class="dk-label">活跃时长</span><b class="dk-val">{{ fmtDur(kpi.activeSeconds) }}</b><span class="dk-sub">模型总耗时</span></div>
        <div class="dash-kpi"><span class="dk-label">操作日志</span><b class="dk-val">{{ fmt(kpi.logs) }}</b><span class="dk-sub">异常 {{ kpi.errorLogs }} 条</span></div>
        <div class="dash-kpi"><span class="dk-label">知识文档</span><b class="dk-val">{{ fmt(kpi.docs) }}</b><span class="dk-sub">文章 {{ kpi.articles }} 篇</span></div>
      </div>

      <!-- 趋势 + 热力 -->
      <div class="dash-row row-3">
        <div class="dash-panel">
          <div class="dp-head"><span>范围用量</span><span class="dp-sub">Token / 调用 / 日志 趋势</span></div>
          <div class="growth-bars">
            <div v-for="(d, i) in daily" :key="i" class="gb-col" :title="d.date + '：' + fmt(d.tokens) + ' token · ' + d.calls + ' 次调用 · ' + d.logs + ' 条日志'">
              <div class="gb-bar" :style="{ height: Math.max(2, (d.tokens / dailyMax * 100)) + '%' }"></div>
            </div>
          </div>
          <div class="growth-axis">
            <span>{{ daily.length ? daily[0].date.slice(5) : '' }}</span>
            <span>{{ daily.length ? daily[daily.length - 1].date.slice(5) : '' }}</span>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>活跃度</span><span class="dp-sub">周 × 时段</span></div>
          <div class="heat-table">
            <div class="heat-row heat-head"><span class="heat-corner"></span><span v-for="(c, ci) in activity.cols" :key="ci" class="heat-col">{{ c }}</span></div>
            <div v-for="(r, ri) in activity.rows" :key="ri" class="heat-row">
              <span class="heat-rowname">{{ r }}</span>
              <span v-for="(c, ci) in activity.cols" :key="ci" class="heat-cell" :style="{ background: heatColor((activity.values[ri] || [])[ci] || 0) }" :title="r + ' ' + c + '：' + ((activity.values[ri] || [])[ci] || 0)"></span>
            </div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>异常监控</span><span class="dp-sub">近 {{ days }} 天</span></div>
          <div class="err-stats">
            <div class="err-item"><span>操作日志异常</span><b :class="{ bad: (errors.logErrors || 0) > 0 }">{{ errors.logErrors || 0 }}</b></div>
            <div class="err-item"><span>AI 调用失败</span><b :class="{ bad: (errors.aiErrors || 0) > 0 }">{{ errors.aiErrors || 0 }}</b></div>
            <div class="err-item"><span>AI 运行失败</span><b :class="{ bad: (errors.runFailed || 0) > 0 }">{{ errors.runFailed || 0 }}</b></div>
          </div>
          <div class="err-list">
            <div v-for="(e, i) in (errors.items || []).slice(0, 8)" :key="i" class="err-row">
              <span class="err-type">{{ e.type }}</span>
              <span class="err-path" :title="e.path">{{ e.path }}</span>
              <span class="err-msg" :title="e.errorMsg">{{ e.errorMsg || '异常' }}</span>
            </div>
            <div v-if="!(errors.items || []).length" class="dash-empty">暂无异常</div>
          </div>
        </div>
      </div>

      <!-- Token / 耗时 / 模型 -->
      <div class="dash-row row-3">
        <div class="dash-panel">
          <div class="dp-head"><span>Token 统计</span><span class="dp-sub">按来源</span></div>
          <div class="donut-wrap">
            <div class="donut" :style="{ background: donutGradient }"><div class="donut-c"><b>{{ fmt(kpi.tokens) }}</b><span>Token</span></div></div>
            <div class="donut-legend">
              <div v-for="(s, i) in tokenSources" :key="i" class="dl-row">
                <i :style="{ background: COLORS[i % COLORS.length] }"></i>
                <span class="dl-name">{{ s.name }}</span>
                <b>{{ fmt(s.tokens) }}</b>
                <span class="dl-pc">{{ s.percent }}%</span>
              </div>
            </div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>耗时统计</span><span class="dp-sub">平均耗时</span></div>
          <div class="timing-list">
            <div v-for="(t, i) in timings" :key="i" class="timing-row">
              <span class="timing-name">{{ t.name }}</span>
              <div class="timing-track"><div class="timing-fill" :style="{ width: (t.avgMs / timingMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b class="timing-val">{{ t.avgMs }} ms</b>
              <span class="timing-calls">{{ t.calls }} 次</span>
            </div>
            <div v-if="!timings.length" class="dash-empty">暂无数据</div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>模型分布</span><span class="dp-sub">{{ models.length }} 个模型</span></div>
          <div class="model-list">
            <div v-for="(m, i) in models" :key="i" class="model-row">
              <span class="model-name">{{ m.name }}</span>
              <div class="model-track"><div class="model-fill" :style="{ width: (m.tokens / Math.max(1, ...models.map(x => x.tokens)) * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b>{{ fmt(m.tokens) }}</b>
              <span class="model-calls">{{ m.calls }} 次</span>
            </div>
            <div v-if="!models.length" class="dash-empty">暂无数据</div>
          </div>
        </div>
      </div>

      <!-- 工具 / 操作日志模块 / 操作动作 -->
      <div class="dash-row row-3">
        <div class="dash-panel">
          <div class="dp-head"><span>工具调用排行</span><span class="dp-sub">{{ tools.length }} 个工具</span></div>
          <div class="tool-list">
            <div v-for="(t, i) in tools" :key="i" class="tool-row">
              <span class="tool-name">{{ t.name }}</span>
              <div class="tool-track"><div class="tool-fill" :style="{ width: (t.calls / toolMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b class="tool-val">{{ t.calls }}</b>
              <span v-if="t.failures" class="tool-fail">{{ t.failures }} 失败</span>
            </div>
            <div v-if="!tools.length" class="dash-empty">暂无工具调用数据</div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>操作日志 · 模块分布</span><span class="dp-sub">Top {{ operationModules.length }}</span></div>
          <div class="tool-list">
            <div v-for="(m, i) in operationModules" :key="i" class="model-row">
              <span class="model-name">{{ m.name }}</span>
              <div class="model-track"><div class="model-fill" :style="{ width: (m.count / moduleMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b>{{ m.count }}</b>
            </div>
            <div v-if="!operationModules.length" class="dash-empty">暂无操作日志</div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>操作日志 · 动作分布</span><span class="dp-sub">Top {{ operationActions.length }}</span></div>
          <div class="tool-list">
            <div v-for="(m, i) in operationActions" :key="i" class="model-row">
              <span class="model-name">{{ m.name }}</span>
              <div class="model-track"><div class="model-fill" :style="{ width: (m.count / actionMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b>{{ m.count }}</b>
            </div>
            <div v-if="!operationActions.length" class="dash-empty">暂无操作日志</div>
          </div>
        </div>
      </div>

      <!-- 登录 / 用户活跃 / 内容 / 反馈 -->
      <div class="dash-row row-4">
        <div class="dash-panel">
          <div class="dp-head"><span>登录 / 用户</span><span class="dp-sub">{{ kpi.users }} 个账号</span></div>
          <div class="err-stats">
            <div class="err-item"><span>登录操作</span><b>{{ loginStats.total || 0 }}</b></div>
            <div class="err-item"><span>登录失败</span><b :class="{ bad: (loginStats.failed || 0) > 0 }">{{ loginStats.failed || 0 }}</b></div>
          </div>
          <div class="user-list">
            <div v-for="(u, i) in userActivity.slice(0, 8)" :key="i" class="user-row">
              <span class="user-name">{{ u.realName || u.username }}</span>
              <span class="user-role">{{ u.role }}</span>
              <span class="user-time">{{ u.lastLoginAt ? timeShort(u.lastLoginAt) : '从未登录' }}</span>
            </div>
            <div v-if="!userActivity.length" class="dash-empty">暂无用户</div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>内容与知识库</span><span class="dp-sub">全站</span></div>
          <div class="content-grid">
            <div class="cg-item"><b>{{ contentStats.articles || 0 }}</b><span>文章</span></div>
            <div class="cg-item"><b>{{ contentStats.published || 0 }}</b><span>已发布</span></div>
            <div class="cg-item"><b>{{ contentStats.draft || 0 }}</b><span>草稿</span></div>
            <div class="cg-item"><b>{{ contentStats.docs || 0 }}</b><span>知识文档</span></div>
            <div class="cg-item"><b>{{ fmt(contentStats.chunks) }}</b><span>切片</span></div>
            <div class="cg-item"><b>{{ fmt(contentStats.chars) }}</b><span>字符</span></div>
          </div>
          <div class="doc-status">
            <span v-for="(d, i) in docStatus" :key="i" class="doc-pill">{{ d.name }}：{{ d.count }}</span>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>反馈</span><span class="dp-sub">{{ feedbackStats.total || 0 }} 条</span></div>
          <div class="content-grid">
            <div class="cg-item"><b>{{ feedbackStats.total || 0 }}</b><span>全部</span></div>
            <div class="cg-item"><b style="color:#16a34a">{{ feedbackStats.up || 0 }}</b><span>有用</span></div>
            <div class="cg-item"><b style="color:#ef4444">{{ feedbackStats.down || 0 }}</b><span>有问题</span></div>
            <div class="cg-item"><b>{{ kpi.pendingFeedbacks || 0 }}</b><span>待审核</span></div>
          </div>
          <div class="doc-status">
            <span v-for="(f, i) in feedbackStatus" :key="i" class="doc-pill">{{ f.name }}：{{ f.count }}</span>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>最近会话</span><span class="dp-sub">{{ sessions.length }} 个</span></div>
          <div class="session-list">
            <div v-for="(s, i) in sessions.slice(0, 10)" :key="i" class="session-row">
              <span class="session-dot"></span>
              <span class="session-title">{{ s.title || '未命名会话' }}</span>
              <span class="session-time">{{ s.updateTime ? timeShort(s.updateTime) : '' }}</span>
            </div>
            <div v-if="!sessions.length" class="dash-empty">暂无会话</div>
          </div>
        </div>
      </div>

      <!-- 最近操作日志 -->
      <div class="dash-row row-1">
        <div class="dash-panel">
          <div class="dp-head"><span>最近操作日志</span><span class="dp-sub">最近 {{ recentLogs.length }} 条</span></div>
          <div class="log-table">
            <div class="log-row log-head">
              <span>操作人</span><span>模块</span><span>动作</span><span>请求路径</span><span>IP</span><span>状态</span><span>时间</span>
            </div>
            <div v-for="(l, i) in recentLogs" :key="i" class="log-row" :class="{ bad: l.success === false }">
              <span>{{ l.operator || '-' }}</span>
              <span>{{ l.module || '-' }}</span>
              <span>{{ l.action || '-' }}</span>
              <span class="log-path" :title="l.path">{{ l.path || '-' }}</span>
              <span>{{ l.ip || '-' }}</span>
              <span :class="l.success === false ? 'bad' : 'ok'">{{ l.success === false ? '失败' : '成功' }}</span>
              <span>{{ timeShort(l.createdAt) }}</span>
            </div>
            <div v-if="!recentLogs.length" class="dash-empty">暂无操作日志</div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.dash { min-height: 100%; padding: 18px 22px 28px; background: linear-gradient(180deg, #f7f9fc 0%, #eef2f7 100%); }
.dash-top { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; flex-wrap: wrap; gap: 10px; }
.dash-title-wrap { display: flex; align-items: center; gap: 8px; }
.dash-logo { color: #3b6ef6; font-size: 20px; }
.dash-title { font-size: 18px; font-weight: 800; color: #1e293b; letter-spacing: .5px; }
.dash-sub { font-size: 12px; color: #94a3b8; margin-left: 6px; }
.dash-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.dash-btn { height: 30px; padding: 0 12px; border: 1px solid #e2e8f2; background: #fff; border-radius: 8px; font-size: 12px; color: #475569; cursor: pointer; }
.dash-btn:hover { border-color: #c7d3f0; color: #3b6ef6; }
.dash-btn.on { background: #3b6ef6; border-color: #3b6ef6; color: #fff; }
.dash-loading { text-align: center; color: #94a3b8; padding: 60px 0; }

.dash-row { display: grid; gap: 12px; margin-bottom: 12px; }
.kpi-grid { grid-template-columns: repeat(8, 1fr); }
.row-3 { grid-template-columns: repeat(3, 1fr); }
.row-4 { grid-template-columns: repeat(4, 1fr); }
.row-1 { grid-template-columns: 1fr; }
.dash-kpi { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; padding: 12px 14px; display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.dk-label { font-size: 11px; color: #64748b; }
.dk-val { font-size: 19px; font-weight: 800; color: #1e293b; font-variant-numeric: tabular-nums; }
.dk-sub { font-size: 10.5px; color: #94a3b8; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

.dash-panel { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; padding: 12px 14px; min-width: 0; }
.dp-head { display: flex; align-items: center; justify-content: space-between; font-size: 13px; font-weight: 700; color: #1e293b; margin-bottom: 10px; }
.dp-sub { font-size: 11px; font-weight: 400; color: #94a3b8; }

.growth-bars { height: 110px; display: flex; align-items: flex-end; gap: 4px; }
.gb-col { flex: 1; height: 100%; display: flex; align-items: flex-end; }
.gb-bar { width: 100%; background: linear-gradient(180deg, #5b8def, #3b6ef6); border-radius: 3px 3px 0 0; min-height: 2px; transition: height .3s; }
.growth-axis { display: flex; justify-content: space-between; font-size: 10px; color: #94a3b8; margin-top: 6px; }

.heat-table { overflow-x: auto; }
.heat-row { display: flex; align-items: center; }
.heat-head { font-size: 9px; color: #94a3b8; }
.heat-corner { width: 34px; flex-shrink: 0; }
.heat-col { width: 22px; text-align: center; flex-shrink: 0; font-size: 8.5px; }
.heat-rowname { width: 34px; font-size: 10px; color: #64748b; flex-shrink: 0; }
.heat-cell { width: 20px; height: 15px; margin: 1px; border-radius: 3px; flex-shrink: 0; }

.err-stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 10px; }
.err-item { background: #f8fafc; border-radius: 8px; padding: 8px; text-align: center; }
.err-item span { display: block; font-size: 10.5px; color: #64748b; }
.err-item b { font-size: 18px; color: #1e293b; }
.err-item b.bad { color: #ef4444; }
.err-list { display: flex; flex-direction: column; gap: 5px; max-height: 108px; overflow-y: auto; }
.err-row { display: flex; gap: 6px; font-size: 11px; align-items: center; }
.err-type { color: #ef4444; flex-shrink: 0; }
.err-path { color: #64748b; max-width: 130px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.err-msg { color: #94a3b8; max-width: 160px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.donut-wrap { display: flex; align-items: center; gap: 24px; padding: 8px 0; }
.donut { width: 130px; height: 130px; border-radius: 50%; position: relative; flex-shrink: 0; }
.donut-c { position: absolute; inset: 24px; background: #fff; border-radius: 50%; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.donut-c b { font-size: 17px; color: #1e293b; }
.donut-c span { font-size: 10px; color: #94a3b8; }
.donut-legend { flex: 1; }
.dl-row { display: flex; align-items: center; gap: 8px; font-size: 12px; padding: 5px 0; color: #475569; }
.dl-row i { width: 10px; height: 10px; border-radius: 3px; flex-shrink: 0; }
.dl-name { flex: 1; }
.dl-pc { font-size: 11px; color: #94a3b8; width: 44px; text-align: right; }

.timing-list, .model-list, .tool-list { display: flex; flex-direction: column; gap: 8px; max-height: 190px; overflow-y: auto; }
.timing-row, .model-row, .tool-row { display: flex; align-items: center; gap: 8px; font-size: 12px; }
.timing-name, .model-name, .tool-name { width: 74px; color: #475569; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex-shrink: 0; }
.timing-track, .model-track, .tool-track { flex: 1; height: 10px; background: #eef1f6; border-radius: 5px; overflow: hidden; }
.timing-fill, .model-fill, .tool-fill { height: 100%; border-radius: 5px; }
.timing-val, .tool-val { width: 56px; text-align: right; color: #1e293b; font-variant-numeric: tabular-nums; flex-shrink: 0; }
.timing-calls, .model-calls { width: 40px; text-align: right; font-size: 11px; color: #94a3b8; flex-shrink: 0; }
.model-row b { width: 48px; text-align: right; color: #1e293b; font-variant-numeric: tabular-nums; flex-shrink: 0; }
.tool-fail { font-size: 10px; color: #ef4444; flex-shrink: 0; }

.user-list { display: flex; flex-direction: column; gap: 6px; max-height: 120px; overflow-y: auto; }
.user-row { display: flex; align-items: center; gap: 8px; font-size: 12px; color: #475569; }
.user-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.user-role { font-size: 10px; color: #3b6ef6; background: #eef3ff; border-radius: 5px; padding: 1px 6px; }
.user-time { font-size: 10px; color: #94a3b8; }

.content-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 10px; }
.cg-item { background: #f8fafc; border-radius: 8px; padding: 8px; text-align: center; }
.cg-item b { display: block; font-size: 16px; color: #1e293b; }
.cg-item span { font-size: 10px; color: #94a3b8; }
.doc-status { display: flex; flex-wrap: wrap; gap: 6px; }
.doc-pill { font-size: 10.5px; color: #64748b; background: #f1f5f9; border-radius: 5px; padding: 2px 7px; }

.session-list { display: flex; flex-direction: column; gap: 7px; max-height: 160px; overflow-y: auto; }
.session-row { display: flex; align-items: center; gap: 8px; font-size: 12px; color: #475569; }
.session-dot { width: 6px; height: 6px; border-radius: 50%; background: #3b6ef6; flex-shrink: 0; }
.session-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-time { font-size: 10.5px; color: #94a3b8; }

.log-table { display: flex; flex-direction: column; font-size: 11.5px; }
.log-row { display: grid; grid-template-columns: 90px 90px 80px 1.6fr 110px 46px 100px; gap: 6px; padding: 6px 4px; border-bottom: 1px solid #f2f5f9; color: #475569; align-items: center; }
.log-row.log-head { color: #94a3b8; font-weight: 600; background: #f8fafc; }
.log-path { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.log-row .ok { color: #16a34a; }
.log-row .bad { color: #ef4444; }
.log-row.bad { background: #fff8f8; }
.dash-empty { text-align: center; color: #94a3b8; font-size: 12px; padding: 20px 0; }

@media (max-width: 1300px) {
  .kpi-grid { grid-template-columns: repeat(4, 1fr); }
  .row-3, .row-4 { grid-template-columns: 1fr 1fr; }
}
@media (max-width: 900px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .row-3, .row-4 { grid-template-columns: 1fr; }
  .log-row { grid-template-columns: 70px 70px 60px 1fr; }
  .log-row span:nth-child(n+5) { display: none; }
}
</style>
