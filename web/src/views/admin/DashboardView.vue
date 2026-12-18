<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import request from '../../api'

const days = ref(7)
const data = ref(null)
const loading = ref(false)
let timer = null
let dashEl = null

// tooltip
const tip = ref({ show: false, x: 0, y: 0, title: '', lines: [] })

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
const errorModules = computed(() => (data.value && data.value.errorModules) || [])
const recentLogins = computed(() => (data.value && data.value.recentLogins) || [])
const topPaths = computed(() => (data.value && data.value.topPaths) || [])
const docProgress = computed(() => (data.value && data.value.docProgress) || {})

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
const modelMax = computed(() => Math.max(1, ...models.value.map(m => m.tokens)))
const errorModuleMax = computed(() => Math.max(1, ...errorModules.value.map(m => m.count)))
const topPathMax = computed(() => Math.max(1, ...topPaths.value.map(m => m.count)))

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

// ---- tooltip helpers ----
function tipPos(e) {
  const el = dashEl
  if (!el) return { x: e.clientX + 14, y: e.clientY + 14 }
  const rect = el.getBoundingClientRect()
  let x = e.clientX - rect.left + 14
  let y = e.clientY - rect.top + 14
  const maxX = rect.width - 240
  const maxY = rect.height - 120
  if (x > maxX) x = e.clientX - rect.left - 230
  if (y > maxY) y = e.clientY - rect.top - 120
  return { x: Math.max(4, x), y: Math.max(4, y) }
}
function showTip(e, title, lines) {
  const p = tipPos(e)
  tip.value = { show: true, x: p.x, y: p.y, title, lines: lines || [] }
}
function moveTip(e) {
  if (!tip.value.show) return
  const p = tipPos(e)
  tip.value = { ...tip.value, x: p.x, y: p.y }
}
function hideTip() { tip.value = { show: false, x: 0, y: 0, title: '', lines: [] } }

// bar hover
function tipDaily(e, d) {
  showTip(e, d.date, [
    ['Token', fmt(d.tokens) + ' (' + d.tokens + ')'],
    ['调用次数', d.calls],
    ['费用估算', '¥' + Number(d.cost || 0).toFixed(4)],
    ['操作日志', d.logs]
  ])
}
function tipHeat(e, rowName, colName, v) {
  showTip(e, rowName + ' · ' + colName, [['活跃次数', v]])
}
function tipRow(e, title, lines) { showTip(e, title, lines) }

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
  dashEl = document.querySelector('.dash')
  load()
  timer = setInterval(load, 30000)
})
onBeforeUnmount(() => { if (timer) clearInterval(timer) })
</script>

<template>
  <div class="dash" @mousemove="moveTip">
    <div class="dash-top">
      <div class="dash-title-wrap">
        <span class="dash-logo">◈</span>
        <span class="dash-title">数据大屏</span>
        <span class="dash-sub">全站运营 · Agent 用量 · 操作与异常监控</span>
      </div>
      <div class="dash-actions">
        <span v-if="loading" class="dash-loading-inline">刷新中…</span>
        <button class="dash-btn" @click="load" :disabled="loading">刷新</button>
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
        <div class="dash-kpi" v-for="(k, ki) in [
          { label: '会话总数', val: fmt(kpi.sessions), sub: '今日 ' + kpi.sessionsToday + ' 个', color: '#3b6ef6', tip: [['会话总数', kpi.sessions], ['今日新增', kpi.sessionsToday]] },
          { label: 'Token 消耗', val: fmt(kpi.tokens), sub: '调用 ' + fmt(kpi.calls) + ' 次', color: '#8b5cf6', tip: [['总 Token', kpi.tokens], ['Prompt', fmt(kpi.promptTokens)], ['Completion', fmt(kpi.completionTokens)], ['调用次数', kpi.calls]] },
          { label: '预估费用', val: '¥' + Number(kpi.cost || 0).toFixed(2), sub: '按当前单价估算', color: '#f59e0b', tip: [['预估费用', '¥' + Number(kpi.cost || 0).toFixed(4)], ['调用次数', kpi.calls], ['单次均价', '¥' + (kpi.calls ? (Number(kpi.cost || 0) / kpi.calls).toFixed(4) : 0)]] },
          { label: '请求成功率', val: kpi.successRate + '%', sub: '共 ' + fmt(kpi.calls) + ' 次', color: '#16a34a', tip: [['成功率', kpi.successRate + '%'], ['总调用', kpi.calls], ['失败调用', Number(kpi.calls || 0) - Math.round(Number(kpi.calls || 0) * Number(kpi.successRate || 0) / 100)]] },
          { label: '工具调用', val: fmt(kpi.toolCalls), sub: '平均 ' + (kpi.calls ? (kpi.toolCalls / kpi.calls).toFixed(1) : 0) + ' 次/调用', color: '#06b6d4', tip: [['工具调用总数', kpi.toolCalls], ['平均每次对话', kpi.calls ? (kpi.toolCalls / kpi.calls).toFixed(2) : 0]] },
          { label: '活跃时长', val: fmtDur(kpi.activeSeconds), sub: '模型总耗时', color: '#ec4899', tip: [['总耗时', fmtDur(kpi.activeSeconds)], ['秒数', kpi.activeSeconds], ['平均每次', kpi.calls ? (kpi.activeSeconds / kpi.calls).toFixed(2) + 's' : '0s']] },
          { label: '操作日志', val: fmt(kpi.logs), sub: '异常 ' + (kpi.errorLogs || 0) + ' 条', color: '#3b6ef6', tip: [['日志总数', kpi.logs], ['异常数', kpi.errorLogs || 0], ['成功率', kpi.logs ? ((1 - (kpi.errorLogs || 0) / kpi.logs) * 100).toFixed(1) + '%' : '100%']] },
          { label: '知识文档', val: fmt(kpi.docs), sub: '文章 ' + (kpi.articles || 0) + ' 篇', color: '#16a34a', tip: [['知识文档', kpi.docs], ['文章', kpi.articles], ['切片', fmt(contentStats.chunks)]] }
        ]" :key="ki"
        @mouseenter="showTip($event, k.label, k.tip)" @mouseleave="hideTip">
          <span class="dk-bar" :style="{ background: k.color }"></span>
          <span class="dk-label">{{ k.label }}</span>
          <b class="dk-val">{{ k.val }}</b>
          <span class="dk-sub">{{ k.sub }}</span>
        </div>
      </div>

      <!-- 趋势 + 热力 + 异常 -->
      <div class="dash-row row-3">
        <div class="dash-panel">
          <div class="dp-head"><span>范围用量</span><span class="dp-sub">Token / 调用 / 日志 趋势</span></div>
          <div class="growth-bars">
            <div v-for="(d, i) in daily" :key="i" class="gb-col" @mouseenter="tipDaily($event, d)" @mouseleave="hideTip">
              <div class="gb-bar" :style="{ height: Math.max(2, (d.tokens / dailyMax * 100)) + '%' }"></div>
              <div v-if="d.logs" class="gb-log" :style="{ height: Math.max(2, (d.logs / Math.max(1, ...daily.map(x => x.logs)) * 100)) + '%' }"></div>
            </div>
          </div>
          <div class="growth-axis">
            <span>{{ daily.length ? daily[0].date.slice(5) : '' }}</span>
            <span>{{ daily.length ? daily[daily.length / 2|0].date.slice(5) : '' }}</span>
            <span>{{ daily.length ? daily[daily.length - 1].date.slice(5) : '' }}</span>
          </div>
          <div class="growth-legend">
            <span><i style="background:linear-gradient(180deg,#5b8def,#3b6ef6)"></i>Token</span>
            <span><i style="background:#c7d3f0"></i>操作日志</span>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>活跃度</span><span class="dp-sub">周 × 时段</span></div>
          <div class="heat-table">
            <div class="heat-row heat-head"><span class="heat-corner"></span><span v-for="(c, ci) in activity.cols" :key="ci" class="heat-col">{{ c }}</span></div>
            <div v-for="(r, ri) in activity.rows" :key="ri" class="heat-row">
              <span class="heat-rowname">{{ r }}</span>
              <span v-for="(c, ci) in activity.cols" :key="ci" class="heat-cell"
                    :style="{ background: heatColor((activity.values[ri] || [])[ci] || 0) }"
                    @mouseenter="tipHeat($event, r, c, (activity.values[ri] || [])[ci] || 0)" @mouseleave="hideTip"></span>
            </div>
          </div>
          <div class="heat-legend"><span>少</span><i v-for="n in 4" :key="n" :style="{ background: 'rgba(59,110,246,' + (0.15 + n * 0.2) + ')' }"></i><span>多</span></div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>异常监控</span><span class="dp-sub">近 {{ days }} 天</span></div>
          <div class="err-stats">
            <div class="err-item" @mouseenter="showTip($event, '操作日志异常', [['数量', errors.logErrors || 0]])" @mouseleave="hideTip"><span>操作异常</span><b :class="{ bad: (errors.logErrors || 0) > 0 }">{{ errors.logErrors || 0 }}</b></div>
            <div class="err-item" @mouseenter="showTip($event, 'AI 调用失败', [['数量', errors.aiErrors || 0]])" @mouseleave="hideTip"><span>AI 失败</span><b :class="{ bad: (errors.aiErrors || 0) > 0 }">{{ errors.aiErrors || 0 }}</b></div>
            <div class="err-item" @mouseenter="showTip($event, 'AI 运行失败', [['数量', errors.runFailed || 0]])" @mouseleave="hideTip"><span>运行失败</span><b :class="{ bad: (errors.runFailed || 0) > 0 }">{{ errors.runFailed || 0 }}</b></div>
          </div>
          <div class="err-modules">
            <div v-for="(m, i) in errorModules" :key="i" class="err-module-row" @mouseenter="showTip($event, m.name, [['异常次数', m.count]])" @mouseleave="hideTip">
              <span class="err-module-name">{{ m.name }}</span>
              <div class="err-module-track"><div class="err-module-fill" :style="{ width: (m.count / errorModuleMax * 100) + '%' }"></div></div>
              <b>{{ m.count }}</b>
            </div>
          </div>
          <div class="err-list">
            <div v-for="(e, i) in (errors.items || []).slice(0, 6)" :key="i" class="err-row" @mouseenter="showTip($event, e.type, [['操作人', e.operator || '-'], ['路径', e.path || '-'], ['错误', e.errorMsg || '异常'], ['时间', timeShort(e.createdAt)]])" @mouseleave="hideTip">
              <span class="err-type">{{ e.type }}</span>
              <span class="err-path">{{ e.path }}</span>
              <span class="err-msg">{{ e.errorMsg || '异常' }}</span>
            </div>
            <div v-if="!(errors.items || []).length" class="dash-empty">暂无异常</div>
          </div>
        </div>
      </div>

      <!-- Token / 耗时 / 模型分布 -->
      <div class="dash-row row-3">
        <div class="dash-panel">
          <div class="dp-head"><span>Token 统计</span><span class="dp-sub">按来源</span></div>
          <div class="donut-wrap">
            <div class="donut" :style="{ background: donutGradient }">
              <div class="donut-c"><b>{{ fmt(kpi.tokens) }}</b><span>Token</span></div>
            </div>
            <div class="donut-legend">
              <div v-for="(s, i) in tokenSources" :key="i" class="dl-row" @mouseenter="showTip($event, s.name, [['Token', fmt(s.tokens)], ['调用次数', s.calls], ['占比', s.percent + '%']])" @mouseleave="hideTip">
                <i :style="{ background: COLORS[i % COLORS.length] }"></i>
                <span class="dl-name">{{ s.name }}</span>
                <b>{{ fmt(s.tokens) }}</b>
                <span class="dl-pc">{{ s.percent }}%</span>
                <div class="dl-track"><div class="dl-fill" :style="{ width: s.percent + '%', background: COLORS[i % COLORS.length] }"></div></div>
              </div>
            </div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>耗时统计</span><span class="dp-sub">平均耗时</span></div>
          <div class="timing-list">
            <div v-for="(t, i) in timings" :key="i" class="timing-row" @mouseenter="showTip($event, t.name, [['平均耗时', t.avgMs + ' ms'], ['调用次数', t.calls], ['总耗时', fmtDur((t.totalMs || 0) / 1000)]])" @mouseleave="hideTip">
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
            <div v-for="(m, i) in models" :key="i" class="model-row" @mouseenter="showTip($event, m.name, [['Token', fmt(m.tokens)], ['调用次数', m.calls]])" @mouseleave="hideTip">
              <span class="model-name">{{ m.name }}</span>
              <div class="model-track"><div class="model-fill" :style="{ width: (m.tokens / modelMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b>{{ fmt(m.tokens) }}</b>
              <span class="model-calls">{{ m.calls }} 次</span>
            </div>
            <div v-if="!models.length" class="dash-empty">暂无数据</div>
          </div>
        </div>
      </div>

      <!-- 工具排行 / 操作日志模块 / 动作 -->
      <div class="dash-row row-3">
        <div class="dash-panel">
          <div class="dp-head"><span>工具调用排行</span><span class="dp-sub">{{ tools.length }} 个工具</span></div>
          <div class="tool-list">
            <div v-for="(t, i) in tools" :key="i" class="tool-row" @mouseenter="showTip($event, t.name, [['调用次数', t.calls], ['失败次数', t.failures || 0], ['成功率', t.calls ? (((t.calls - (t.failures || 0)) / t.calls) * 100).toFixed(1) + '%' : '100%']])" @mouseleave="hideTip">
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
            <div v-for="(m, i) in operationModules" :key="i" class="model-row" @mouseenter="showTip($event, m.name, [['操作次数', m.count]])" @mouseleave="hideTip">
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
            <div v-for="(m, i) in operationActions" :key="i" class="model-row" @mouseenter="showTip($event, m.name, [['操作次数', m.count]])" @mouseleave="hideTip">
              <span class="model-name">{{ m.name }}</span>
              <div class="model-track"><div class="model-fill" :style="{ width: (m.count / actionMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b>{{ m.count }}</b>
            </div>
            <div v-if="!operationActions.length" class="dash-empty">暂无操作日志</div>
          </div>
        </div>
      </div>

      <!-- 登录 / 用户 / 内容 / 反馈 -->
      <div class="dash-row row-4">
        <div class="dash-panel">
          <div class="dp-head"><span>登录 / 用户</span><span class="dp-sub">{{ kpi.users }} 个账号</span></div>
          <div class="err-stats err-stats-2">
            <div class="err-item" @mouseenter="showTip($event, '登录操作', [['总数', loginStats.total || 0]])" @mouseleave="hideTip"><span>登录操作</span><b>{{ loginStats.total || 0 }}</b></div>
            <div class="err-item" @mouseenter="showTip($event, '登录失败', [['总数', loginStats.failed || 0]])" @mouseleave="hideTip"><span>登录失败</span><b :class="{ bad: (loginStats.failed || 0) > 0 }">{{ loginStats.failed || 0 }}</b></div>
          </div>
          <div class="login-list">
            <div v-for="(l, i) in recentLogins.slice(0, 4)" :key="i" class="login-row" @mouseenter="showTip($event, '登录记录', [['操作人', l.operator || '-'], ['IP', l.ip || '-'], ['结果', l.success === false ? '失败' : '成功'], ['时间', timeShort(l.createdAt)]])" @mouseleave="hideTip">
              <span class="login-ok" :class="{ bad: l.success === false }">{{ l.success === false ? '✕' : '✓' }}</span>
              <span class="login-who">{{ l.operator || '未知' }}</span>
              <span class="login-ip">{{ l.ip || '-' }}</span>
              <span class="login-time">{{ timeShort(l.createdAt) }}</span>
            </div>
          </div>
          <div class="user-list">
            <div v-for="(u, i) in userActivity.slice(0, 4)" :key="i" class="user-row" @mouseenter="showTip($event, u.realName || u.username, [['账号', u.username], ['角色', u.role], ['状态', u.enabled ? '启用' : '禁用'], ['最近登录', u.lastLoginAt ? timeShort(u.lastLoginAt) : '从未登录']])" @mouseleave="hideTip">
              <span class="user-avatar">{{ (u.realName || u.username || '?').slice(0, 1) }}</span>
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
            <div class="cg-item" @mouseenter="showTip($event, '文章', [['总数', contentStats.articles || 0], ['已发布', contentStats.published || 0], ['草稿', contentStats.draft || 0]])" @mouseleave="hideTip"><b>{{ contentStats.articles || 0 }}</b><span>文章</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '已发布', [['数量', contentStats.published || 0]])" @mouseleave="hideTip"><b>{{ contentStats.published || 0 }}</b><span>已发布</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '草稿', [['数量', contentStats.draft || 0]])" @mouseleave="hideTip"><b>{{ contentStats.draft || 0 }}</b><span>草稿</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '知识文档', [['总数', contentStats.docs || 0], ['已就绪', docProgress.ready || 0], ['处理中', docProgress.processing || 0], ['失败', docProgress.failed || 0]])" @mouseleave="hideTip"><b>{{ contentStats.docs || 0 }}</b><span>知识文档</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '切片', [['切片总数', contentStats.chunks || 0]])" @mouseleave="hideTip"><b>{{ fmt(contentStats.chunks) }}</b><span>切片</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '字符', [['总字符', contentStats.chars || 0]])" @mouseleave="hideTip"><b>{{ fmt(contentStats.chars) }}</b><span>字符</span></div>
          </div>
          <div class="doc-progress">
            <div class="dg-bar"><div class="dg-fill dg-ready" :style="{ width: (docProgress.total ? (docProgress.ready / docProgress.total * 100) : 0) + '%' }"></div><div class="dg-fill dg-proc" :style="{ width: (docProgress.total ? (docProgress.processing / docProgress.total * 100) : 0) + '%' }"></div><div class="dg-fill dg-fail" :style="{ width: (docProgress.total ? (docProgress.failed / docProgress.total * 100) : 0) + '%' }"></div></div>
            <div class="dg-legend"><span><i class="dg-ready"></i>就绪 {{ docProgress.ready || 0 }}</span><span><i class="dg-proc"></i>处理中 {{ docProgress.processing || 0 }}</span><span><i class="dg-fail"></i>失败 {{ docProgress.failed || 0 }}</span></div>
          </div>
          <div class="doc-status">
            <span v-for="(d, i) in docStatus" :key="i" class="doc-pill">{{ d.name }}：{{ d.count }}</span>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>反馈</span><span class="dp-sub">{{ feedbackStats.total || 0 }} 条</span></div>
          <div class="content-grid">
            <div class="cg-item" @mouseenter="showTip($event, '反馈总数', [['数量', feedbackStats.total || 0]])" @mouseleave="hideTip"><b>{{ feedbackStats.total || 0 }}</b><span>全部</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '有用', [['数量', feedbackStats.up || 0]])" @mouseleave="hideTip"><b style="color:#16a34a">{{ feedbackStats.up || 0 }}</b><span>有用</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '有问题', [['数量', feedbackStats.down || 0]])" @mouseleave="hideTip"><b style="color:#ef4444">{{ feedbackStats.down || 0 }}</b><span>有问题</span></div>
            <div class="cg-item" @mouseenter="showTip($event, '待审核', [['数量', kpi.pendingFeedbacks || 0]])" @mouseleave="hideTip"><b>{{ kpi.pendingFeedbacks || 0 }}</b><span>待审核</span></div>
          </div>
          <div class="doc-status">
            <span v-for="(f, i) in feedbackStatus" :key="i" class="doc-pill">{{ f.name }}：{{ f.count }}</span>
          </div>
          <div class="fb-ratio">
            <div class="fb-bar"><div class="fb-up" :style="{ width: (feedbackStats.total ? (feedbackStats.up / feedbackStats.total * 100) : 0) + '%' }"></div></div>
            <span>好评率 {{ feedbackStats.total ? ((feedbackStats.up || 0) / feedbackStats.total * 100).toFixed(1) : 0 }}%</span>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>最近会话</span><span class="dp-sub">{{ sessions.length }} 个</span></div>
          <div class="session-list">
            <div v-for="(s, i) in sessions.slice(0, 10)" :key="i" class="session-row" @mouseenter="showTip($event, s.title || '未命名会话', [['会话ID', s.id], ['访客', s.visitorId || '-'], ['更新时间', s.updateTime ? timeShort(s.updateTime) : '-']])" @mouseleave="hideTip">
              <span class="session-dot"></span>
              <span class="session-title">{{ s.title || '未命名会话' }}</span>
              <span class="session-time">{{ s.updateTime ? timeShort(s.updateTime) : '' }}</span>
            </div>
            <div v-if="!sessions.length" class="dash-empty">暂无会话</div>
          </div>
        </div>
      </div>

      <!-- API 路径 TOP + 最近操作日志 -->
      <div class="dash-row row-2">
        <div class="dash-panel">
          <div class="dp-head"><span>高频 API 路径</span><span class="dp-sub">Top {{ topPaths.length }}</span></div>
          <div class="path-list">
            <div v-for="(p, i) in topPaths" :key="i" class="path-row" @mouseenter="showTip($event, p.path, [['访问次数', p.count]])" @mouseleave="hideTip">
              <span class="path-name">{{ p.path }}</span>
              <div class="path-track"><div class="path-fill" :style="{ width: (p.count / topPathMax * 100) + '%', background: COLORS[i % COLORS.length] }"></div></div>
              <b>{{ p.count }}</b>
            </div>
            <div v-if="!topPaths.length" class="dash-empty">暂无数据</div>
          </div>
        </div>
        <div class="dash-panel">
          <div class="dp-head"><span>最近操作日志</span><span class="dp-sub">最近 {{ recentLogs.length }} 条</span></div>
          <div class="log-table">
            <div class="log-row log-head">
              <span>操作人</span><span>模块</span><span>动作</span><span>请求路径</span><span>状态</span><span>时间</span>
            </div>
            <div v-for="(l, i) in recentLogs" :key="i" class="log-row" :class="{ bad: l.success === false }" @mouseenter="showTip($event, (l.operator || '-') + ' · ' + (l.action || '-'), [['模块', l.module || '-'], ['路径', l.path || '-'], ['IP', l.ip || '-'], ['状态码', l.status || '-'], ['结果', l.success === false ? '失败' : '成功'], ['错误', l.errorMsg || '-'], ['时间', timeShort(l.createdAt)]])" @mouseleave="hideTip">
              <span>{{ l.operator || '-' }}</span>
              <span>{{ l.module || '-' }}</span>
              <span>{{ l.action || '-' }}</span>
              <span class="log-path">{{ l.path || '-' }}</span>
              <span :class="l.success === false ? 'bad' : 'ok'">{{ l.success === false ? '失败' : '成功' }}</span>
              <span>{{ timeShort(l.createdAt) }}</span>
            </div>
            <div v-if="!recentLogs.length" class="dash-empty">暂无操作日志</div>
          </div>
        </div>
      </div>
    </template>

    <!-- 悬浮 tooltip -->
    <div v-if="tip.show" class="dash-tip" :style="{ left: tip.x + 'px', top: tip.y + 'px' }">
      <div class="dash-tip-title">{{ tip.title }}</div>
      <div v-for="(ln, i) in tip.lines" :key="i" class="dash-tip-line">
        <span class="tp-k">{{ ln[0] }}</span><span class="tp-v">{{ ln[1] }}</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.dash { min-height: 100%; padding: 18px 22px 28px; background: linear-gradient(180deg, #f5f8fd 0%, #eaf0f8 100%); position: relative; }
.dash-top { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; flex-wrap: wrap; gap: 10px; }
.dash-title-wrap { display: flex; align-items: center; gap: 8px; }
.dash-logo { color: #3b6ef6; font-size: 20px; }
.dash-title { font-size: 18px; font-weight: 800; color: #1e293b; letter-spacing: .5px; }
.dash-sub { font-size: 12px; color: #94a3b8; margin-left: 6px; }
.dash-actions { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.dash-loading-inline { font-size: 12px; color: #94a3b8; }
.dash-btn { height: 30px; padding: 0 12px; border: 1px solid #e2e8f2; background: #fff; border-radius: 8px; font-size: 12px; color: #475569; cursor: pointer; transition: all .15s; }
.dash-btn:hover { border-color: #c7d3f0; color: #3b6ef6; transform: translateY(-1px); }
.dash-btn.on { background: #3b6ef6; border-color: #3b6ef6; color: #fff; }
.dash-loading { text-align: center; color: #94a3b8; padding: 60px 0; }

.dash-row { display: grid; gap: 12px; margin-bottom: 12px; }
.kpi-grid { grid-template-columns: repeat(8, 1fr); }
.row-3 { grid-template-columns: repeat(3, 1fr); }
.row-4 { grid-template-columns: repeat(4, 1fr); }
.row-2 { grid-template-columns: 1fr 1.6fr; }
.row-1 { grid-template-columns: 1fr; }

.dash-kpi { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; padding: 12px 14px; display: flex; flex-direction: column; gap: 4px; min-width: 0; position: relative; overflow: hidden; transition: transform .15s, box-shadow .15s, border-color .15s; cursor: default; }
.dash-kpi:hover { transform: translateY(-2px); box-shadow: 0 8px 20px rgba(16,24,40,.08); border-color: #c7d3f0; }
.dk-bar { position: absolute; left: 0; top: 0; bottom: 0; width: 3px; opacity: .85; }
.dk-label { font-size: 11px; color: #64748b; }
.dk-val { font-size: 19px; font-weight: 800; color: #1e293b; font-variant-numeric: tabular-nums; }
.dk-sub { font-size: 10.5px; color: #94a3b8; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

.dash-panel { background: #fff; border: 1px solid #e8ecf4; border-radius: 10px; padding: 12px 14px; min-width: 0; transition: box-shadow .15s; }
.dash-panel:hover { box-shadow: 0 4px 14px rgba(16,24,40,.05); }
.dp-head { display: flex; align-items: center; justify-content: space-between; font-size: 13px; font-weight: 700; color: #1e293b; margin-bottom: 10px; }
.dp-sub { font-size: 11px; font-weight: 400; color: #94a3b8; }

.growth-bars { height: 112px; display: flex; align-items: flex-end; gap: 6px; }
.gb-col { flex: 1; height: 100%; display: flex; flex-direction: column-reverse; align-items: center; gap: 2px; cursor: default; }
.gb-bar { width: 100%; background: linear-gradient(180deg, #5b8def, #3b6ef6); border-radius: 3px 3px 0 0; min-height: 2px; transition: height .3s, filter .15s; }
.gb-col:hover .gb-bar { filter: brightness(1.12); }
.gb-log { width: 60%; background: #c7d3f0; border-radius: 2px 2px 0 0; min-height: 2px; }
.growth-axis { display: flex; justify-content: space-between; font-size: 10px; color: #94a3b8; margin-top: 6px; }
.growth-legend { display: flex; gap: 14px; font-size: 10.5px; color: #64748b; margin-top: 6px; }
.growth-legend i { display: inline-block; width: 9px; height: 9px; border-radius: 2px; margin-right: 4px; }

.heat-table { overflow-x: auto; }
.heat-row { display: flex; align-items: center; }
.heat-head { font-size: 9px; color: #94a3b8; }
.heat-corner { width: 34px; flex-shrink: 0; }
.heat-col { width: 22px; text-align: center; flex-shrink: 0; font-size: 8.5px; }
.heat-rowname { width: 34px; font-size: 10px; color: #64748b; flex-shrink: 0; }
.heat-cell { width: 20px; height: 15px; margin: 1px; border-radius: 3px; flex-shrink: 0; transition: transform .12s, outline .12s; }
.heat-cell:hover { transform: scale(1.25); outline: 1.5px solid #3b6ef6; }
.heat-legend { display: flex; align-items: center; gap: 3px; margin-top: 8px; font-size: 9.5px; color: #94a3b8; }
.heat-legend i { width: 10px; height: 10px; border-radius: 2px; }

.err-stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 10px; }
.err-stats-2 { grid-template-columns: repeat(2, 1fr); }
.err-item { background: #f8fafc; border-radius: 8px; padding: 8px; text-align: center; transition: background .15s; }
.err-item:hover { background: #eef3ff; }
.err-item span { display: block; font-size: 10.5px; color: #64748b; }
.err-item b { font-size: 18px; color: #1e293b; }
.err-item b.bad { color: #ef4444; }
.err-modules { display: flex; flex-direction: column; gap: 5px; margin-bottom: 8px; }
.err-module-row { display: flex; align-items: center; gap: 6px; font-size: 11px; }
.err-module-name { width: 66px; color: #64748b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.err-module-track { flex: 1; height: 7px; background: #f1f5f9; border-radius: 4px; overflow: hidden; }
.err-module-fill { height: 100%; background: linear-gradient(90deg, #fb923c, #ef4444); border-radius: 4px; }
.err-module-row b { width: 24px; text-align: right; color: #ef4444; font-size: 11px; }
.err-list { display: flex; flex-direction: column; gap: 5px; max-height: 96px; overflow-y: auto; }
.err-row { display: flex; gap: 6px; font-size: 11px; align-items: center; cursor: default; padding: 2px 4px; border-radius: 4px; }
.err-row:hover { background: #fff5f5; }
.err-type { color: #ef4444; flex-shrink: 0; }
.err-path { color: #64748b; max-width: 120px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.err-msg { color: #94a3b8; max-width: 160px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.donut-wrap { display: flex; align-items: center; gap: 24px; padding: 8px 0; }
.donut { width: 130px; height: 130px; border-radius: 50%; position: relative; flex-shrink: 0; transition: transform .2s; }
.donut:hover { transform: scale(1.04); }
.donut-c { position: absolute; inset: 24px; background: #fff; border-radius: 50%; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.donut-c b { font-size: 17px; color: #1e293b; }
.donut-c span { font-size: 10px; color: #94a3b8; }
.donut-legend { flex: 1; }
.dl-row { display: grid; grid-template-columns: 10px 1fr auto 40px; align-items: center; gap: 8px; font-size: 12px; padding: 6px 0; color: #475569; cursor: default; }
.dl-row:hover { color: #1e293b; }
.dl-row i { width: 10px; height: 10px; border-radius: 3px; flex-shrink: 0; }
.dl-name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.dl-pc { font-size: 11px; color: #94a3b8; text-align: right; }
.dl-track { grid-column: 1 / -1; height: 4px; background: #eef1f6; border-radius: 3px; overflow: hidden; }
.dl-fill { height: 100%; border-radius: 3px; transition: width .4s; }

.timing-list, .model-list, .tool-list, .path-list { display: flex; flex-direction: column; gap: 8px; max-height: 190px; overflow-y: auto; }
.timing-row, .model-row, .tool-row, .path-row { display: flex; align-items: center; gap: 8px; font-size: 12px; cursor: default; padding: 2px 4px; border-radius: 5px; transition: background .12s; }
.timing-row:hover, .model-row:hover, .tool-row:hover, .path-row:hover { background: #f6f9ff; }
.timing-name, .model-name, .tool-name { width: 74px; color: #475569; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex-shrink: 0; }
.timing-track, .model-track, .tool-track, .path-track { flex: 1; height: 10px; background: #eef1f6; border-radius: 5px; overflow: hidden; }
.timing-fill, .model-fill, .tool-fill, .path-fill { height: 100%; border-radius: 5px; transition: width .4s; }
.timing-val, .tool-val { width: 56px; text-align: right; color: #1e293b; font-variant-numeric: tabular-nums; flex-shrink: 0; }
.timing-calls, .model-calls { width: 40px; text-align: right; font-size: 11px; color: #94a3b8; flex-shrink: 0; }
.model-row b, .path-row b { width: 48px; text-align: right; color: #1e293b; font-variant-numeric: tabular-nums; flex-shrink: 0; }
.tool-fail { font-size: 10px; color: #ef4444; flex-shrink: 0; }
.path-name { width: 120px; color: #475569; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex-shrink: 0; font-size: 11px; }

.login-list { display: flex; flex-direction: column; gap: 4px; margin-bottom: 8px; }
.login-row { display: flex; align-items: center; gap: 6px; font-size: 11px; color: #475569; cursor: default; padding: 2px 4px; border-radius: 4px; }
.login-row:hover { background: #f6f9ff; }
.login-ok { color: #16a34a; flex-shrink: 0; }
.login-ok.bad { color: #ef4444; }
.login-who { width: 56px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.login-ip { flex: 1; color: #94a3b8; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.login-time { font-size: 10px; color: #94a3b8; flex-shrink: 0; }

.user-list { display: flex; flex-direction: column; gap: 6px; max-height: 120px; overflow-y: auto; }
.user-row { display: flex; align-items: center; gap: 8px; font-size: 12px; color: #475569; cursor: default; padding: 2px 4px; border-radius: 5px; }
.user-row:hover { background: #f6f9ff; }
.user-avatar { width: 22px; height: 22px; border-radius: 50%; background: #eef3ff; color: #3b6ef6; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; flex-shrink: 0; }
.user-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.user-role { font-size: 10px; color: #3b6ef6; background: #eef3ff; border-radius: 5px; padding: 1px 6px; }
.user-time { font-size: 10px; color: #94a3b8; }

.content-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 10px; }
.cg-item { background: #f8fafc; border-radius: 8px; padding: 8px; text-align: center; transition: background .15s, transform .15s; cursor: default; }
.cg-item:hover { background: #eef3ff; transform: translateY(-1px); }
.cg-item b { display: block; font-size: 16px; color: #1e293b; }
.cg-item span { font-size: 10px; color: #94a3b8; }
.doc-progress { margin-bottom: 8px; }
.dg-bar { display: flex; height: 8px; border-radius: 5px; overflow: hidden; background: #eef1f6; }
.dg-fill { height: 100%; transition: width .4s; }
.dg-ready { background: #16a34a; }
.dg-proc { background: #f59e0b; }
.dg-fail { background: #ef4444; }
.dg-legend { display: flex; gap: 12px; font-size: 10px; color: #64748b; margin-top: 5px; }
.dg-legend i { display: inline-block; width: 8px; height: 8px; border-radius: 2px; margin-right: 3px; }
.dg-legend i.dg-ready { background: #16a34a; }
.dg-legend i.dg-proc { background: #f59e0b; }
.dg-legend i.dg-fail { background: #ef4444; }
.doc-status { display: flex; flex-wrap: wrap; gap: 6px; }
.doc-pill { font-size: 10.5px; color: #64748b; background: #f1f5f9; border-radius: 5px; padding: 2px 7px; }
.fb-ratio { margin-top: 8px; font-size: 11px; color: #64748b; }
.fb-bar { height: 8px; background: #eef1f6; border-radius: 5px; overflow: hidden; margin-bottom: 4px; }
.fb-up { height: 100%; background: #16a34a; border-radius: 5px; transition: width .4s; }

.session-list { display: flex; flex-direction: column; gap: 7px; max-height: 160px; overflow-y: auto; }
.session-row { display: flex; align-items: center; gap: 8px; font-size: 12px; color: #475569; cursor: default; padding: 2px 4px; border-radius: 5px; }
.session-row:hover { background: #f6f9ff; }
.session-dot { width: 6px; height: 6px; border-radius: 50%; background: #3b6ef6; flex-shrink: 0; }
.session-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-time { font-size: 10.5px; color: #94a3b8; }

.log-table { display: flex; flex-direction: column; font-size: 11.5px; }
.log-row { display: grid; grid-template-columns: 90px 80px 72px 1.6fr 46px 100px; gap: 6px; padding: 6px 4px; border-bottom: 1px solid #f2f5f9; color: #475569; align-items: center; cursor: default; }
.log-row:hover { background: #f8fbff; }
.log-row.log-head { color: #94a3b8; font-weight: 600; background: #f8fafc; }
.log-path { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.log-row .ok { color: #16a34a; }
.log-row .bad { color: #ef4444; }
.log-row.bad { background: #fff8f8; }
.dash-empty { text-align: center; color: #94a3b8; font-size: 12px; padding: 20px 0; }

/* tooltip */
.dash-tip { position: absolute; z-index: 60; background: #1e293b; color: #fff; border-radius: 8px; padding: 8px 10px; font-size: 11.5px; pointer-events: none; box-shadow: 0 8px 24px rgba(15,23,42,.28); max-width: 240px; }
.dash-tip-title { font-weight: 700; margin-bottom: 5px; font-size: 12px; }
.dash-tip-line { display: flex; justify-content: space-between; gap: 12px; padding: 1px 0; }
.tp-k { color: #cbd5e1; }
.tp-v { font-variant-numeric: tabular-nums; }

@media (max-width: 1400px) {
  .kpi-grid { grid-template-columns: repeat(4, 1fr); }
  .row-3, .row-4 { grid-template-columns: 1fr 1fr; }
  .row-2 { grid-template-columns: 1fr; }
}
@media (max-width: 900px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .row-3, .row-4 { grid-template-columns: 1fr; }
  .log-row { grid-template-columns: 70px 60px 56px 1fr 40px 80px; }
}
</style>
