<script setup>
import { ref, computed, watch } from 'vue'

const props = defineProps({
  type: { type: String, default: '' },
  data: { type: Object, default: () => ({}) }
})
const emit = defineEmits(['ask'])
const copied = ref(false)
function copyData() {
  try {
    const text = JSON.stringify(props.data, null, 2)
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text)
    copied.value = true
    setTimeout(() => { copied.value = false }, 1200)
  } catch (e) { void e }
}

const toneColor = { primary: '#3b6ef6', success: '#16a34a', warning: '#f59e0b', danger: '#ef4444', info: '#3b6ef6' }
const toneSoft = { primary: '#eef3ff', success: '#eafaf0', warning: '#fff7e8', danger: '#fef0f0', info: '#eef3ff' }

const known = ['kpi', 'table', 'barchart', 'linechart', 'donut', 'progress', 'alert', 'timeline', 'steps', 'cards',
  'statgrid', 'areachart', 'stackedbar', 'horizontalbar', 'scatterchart', 'radar', 'heatmap', 'gauge', 'funnel', 'treemap',
  'pie', 'histogram', 'sparkline', 'bullet', 'compared', 'kpilist', 'checklist', 'grid', 'ranking', 'tree']
const alias = {
  metric: 'kpi', metrics: 'kpi', kpicard: 'kpi', stat: 'kpi', indicator: 'kpi',
  grid: 'table', datatable: 'table', list: 'table',
  bar: 'barchart', column: 'barchart', columnchart: 'barchart', histogram: 'barchart',
  line: 'linechart', chart: 'linechart', areachart: 'linechart', area: 'linechart', trend: 'linechart', linegraph: 'linechart',
  pie: 'donut', piechart: 'donut', ring: 'donut', distribution: 'donut',
  barprogress: 'progress', gauge: 'progress',
  notice: 'alert', banner: 'alert', tip: 'alert', message: 'alert',
  time: 'timeline', track: 'timeline', activity: 'timeline',
  flow: 'steps', process: 'steps', stepper: 'steps',
  quick: 'cards', shortcuts: 'cards', links: 'cards',
  statcards: 'statgrid', stats: 'statgrid', summary: 'statgrid',
  area: 'areachart', areachart2: 'areachart',
  stack: 'stackedbar', stackbar: 'stackedbar',
  hbar: 'horizontalbar', hbar2: 'horizontalbar', barh: 'horizontalbar',
  scatter: 'scatterchart', scatterplot: 'scatterchart',
  radar2: 'radar', spider: 'radar',
  heat: 'heatmap', heatmap2: 'heatmap', matrix: 'heatmap',
  dial: 'gauge', meter: 'gauge',
  funnel2: 'funnel', conversion: 'funnel',
  tree2: 'treemap', rect: 'treemap',
  donut2: 'pie', donutchart: 'donut',
  hist: 'histogram', distribution: 'histogram',
  spark: 'sparkline', trendline: 'sparkline',
  target: 'bullet', kpi2: 'bullet',
  compare: 'compared', diff: 'compared',
  kpilist2: 'kpilist', metriclist: 'kpilist',
  todo: 'checklist', tasks: 'checklist',
  tile: 'grid', tiles: 'grid', cardgrid: 'grid',
  rank: 'ranking', top: 'ranking', leaderboard: 'ranking',
  treechart: 'tree', hierarchy: 'tree', structure: 'tree'
}
const normType = computed(() => {
  const t = String(props.type || '').trim().toLowerCase().replace(/[\s_-]/g, '')
  return alias[t] || t
})
const supported = computed(() => known.includes(normType.value))

const items = computed(() => Array.isArray(props.data.items) ? props.data.items : [])
const columns = computed(() => Array.isArray(props.data.columns) ? props.data.columns.map(String) : [])
const rows = computed(() => Array.isArray(props.data.rows) ? props.data.rows.filter(r => Array.isArray(r)) : [])
const labels = computed(() => Array.isArray(props.data.labels) ? props.data.labels.map(String) : [])
const values = computed(() => Array.isArray(props.data.values) ? props.data.values.map(n => Number(n) || 0) : [])

const search = ref('')
const sortIdx = ref(-1)
const sortAsc = ref(true)
const page = ref(1)
const pageSize = 6

watch(() => props.data, () => { search.value = ''; sortIdx.value = -1; sortAsc.value = true; page.value = 1 })

const filteredRows = computed(() => {
  let r = rows.value
  const kw = search.value.trim().toLowerCase()
  if (kw) r = r.filter(row => row.some(c => String(c).toLowerCase().includes(kw)))
  if (sortIdx.value >= 0) {
    const i = sortIdx.value
    r = r.slice().sort((a, b) => {
      const x = a[i] == null ? '' : String(a[i])
      const y = b[i] == null ? '' : String(b[i])
      const nx = Number(x.replace(/[^\d.-]/g, '')), ny = Number(y.replace(/[^\d.-]/g, ''))
      const bothNum = !isNaN(nx) && !isNaN(ny) && x !== '' && y !== ''
      const cmp = bothNum ? nx - ny : x.localeCompare(y, 'zh')
      return sortAsc.value ? cmp : -cmp
    })
  }
  return r
})
const totalPages = computed(() => Math.max(1, Math.ceil(filteredRows.value.length / pageSize)))
const pagedRows = computed(() => filteredRows.value.slice((page.value - 1) * pageSize, page.value * pageSize))

function sortBy(i) {
  if (sortIdx.value === i) sortAsc.value = !sortAsc.value
  else { sortIdx.value = i; sortAsc.value = true }
  page.value = 1
}
function goPage(n) { page.value = Math.min(totalPages.value, Math.max(1, n)) }

const maxVal = computed(() => Math.max(1, ...values.value))
const donutTotal = computed(() => items.value.reduce((s, x) => s + (Number(x.value) || 0), 0))
const donutGradient = computed(() => {
  let acc = 0
  const total = donutTotal.value || 1
  const parts = items.value.map(x => {
    const v = Number(x.value) || 0
    const from = acc / total * 100
    acc += v
    const to = acc / total * 100
    return (x.color || toneColor.primary || '#3b6ef6') + ' ' + from.toFixed(2) + '% ' + to.toFixed(2) + '%'
  })
  return parts.length ? 'conic-gradient(' + parts.join(',') + ')' : 'conic-gradient(#e8ecf3 0 100%)'
})

const linePoints = computed(() => {
  const n = values.value.length
  const W = 600, H = 170, padX = 12, padY = 14
  if (!n) return []
  const step = n === 1 ? 0 : (W - padX * 2) / (n - 1)
  return values.value.map((v, i) => ({
    x: padX + i * step,
    y: H - padY - (maxVal.value ? (v / maxVal.value) * (H - padY * 2) : 0),
    v, label: labels.value[i] || String(i + 1)
  }))
})
const linePath = computed(() => linePoints.value.map((p, i) => (i ? 'L' : 'M') + p.x.toFixed(1) + ' ' + p.y.toFixed(1)).join(' '))
const areaPath = computed(() => {
  const pts = linePoints.value
  if (!pts.length) return ''
  return linePath.value + ' L' + pts[pts.length - 1].x.toFixed(1) + ' 170 L' + pts[0].x.toFixed(1) + ' 170 Z'
})
const showArea = computed(() => props.data.area !== false)

function valColor(t) { return toneColor[t] || toneColor.primary }
/* ---------- helpers for the 20 additional widgets ---------- */
const stackMax = computed(() => {
  let m = 1
  ;(props.data.series || []).forEach(sr => (sr.values || []).forEach(v => { if ((Number(v) || 0) > m) m = Number(v) }))
  return m
})
const hbarMax = computed(() => Math.max(1, ...items.value.map(x => Number(x.value) || 0)))
const scatterPoints = computed(() => {
  const pts = Array.isArray(props.data.points) ? props.data.points : []
  const xs = pts.map(p => Number(p.x) || 0)
  const ys = pts.map(p => Number(p.y) || 0)
  const minX = Math.min(...xs, 0), maxX = Math.max(...xs, 1), minY = Math.min(...ys, 0), maxY = Math.max(...ys, 1)
  return pts.map(p => ({
    x: 40 + ((Number(p.x) || 0) - minX) / (maxX - minX || 1) * 540,
    y: 200 - ((Number(p.y) || 0) - minY) / (maxY - minY || 1) * 170,
    label: p.label || '', rawX: p.x, rawY: p.y
  }))
})
const radarSize = 300
const radarSeries = computed(() => Array.isArray(props.data.series) ? props.data.series : [])
function radarCenter() { return radarSize / 2 }
function radarAxisPos(i) {
  const n = Math.max(1, (props.data.axes || []).length)
  const ang = -Math.PI / 2 + i * 2 * Math.PI / n
  const r = radarSize / 2 - 20
  return { x: (radarCenter() + r * Math.cos(ang)).toFixed(1), y: (radarCenter() + r * Math.sin(ang)).toFixed(1) }
}
function radarRing(ratio) {
  const n = Math.max(1, (props.data.axes || []).length)
  const r = (radarSize / 2 - 24) * ratio
  const pts = []
  for (let i = 0; i < n; i++) {
    const ang = -Math.PI / 2 + i * 2 * Math.PI / n
    pts.push((radarCenter() + r * Math.cos(ang)).toFixed(1) + ',' + (radarCenter() + r * Math.sin(ang)).toFixed(1))
  }
  return pts.join(' ')
}
function radarPolygon(sr) {
  const n = Math.max(1, (props.data.axes || []).length)
  const pts = []
  for (let i = 0; i < n; i++) {
    const val = Number((sr.values || [])[i]) || 0
    const r = (radarSize / 2 - 24) * Math.min(1, val / 100)
    const ang = -Math.PI / 2 + i * 2 * Math.PI / n
    pts.push((radarCenter() + r * Math.cos(ang)).toFixed(1) + ',' + (radarCenter() + r * Math.sin(ang)).toFixed(1))
  }
  return pts.join(' ')
}
const heatMax = computed(() => {
  let m = 1
  ;(props.data.values || []).forEach(row => (row || []).forEach(v => { if (Number(v) > m) m = Number(v) }))
  return m
})
function heatColor(v) {
  const r = Math.max(0, Math.min(1, (Number(v) || 0) / heatMax.value))
  const a = 0.15 + r * 0.85
  return 'rgba(59,110,246,' + a.toFixed(2) + ')'
}
const gaugeValue = computed(() => {
  const v = Number(props.data.value) || 0
  const max = Number(props.data.max) || 100
  return Math.round(v / max * 100) + '%'
})
const gaugeArc = computed(() => {
  const v = Number(props.data.value) || 0
  const min = Number(props.data.min) || 0
  const max = Number(props.data.max) || 100
  const ratio = Math.max(0, Math.min(1, (v - min) / (max - min || 1)))
  const sweep = Math.PI * ratio
  const cx = 100, cy = 100, r = 80
  const ex = cx - r * Math.cos(sweep)
  const ey = cy - r * Math.sin(sweep)
  return 'M20 100 A80 80 0 ' + (sweep > Math.PI ? 1 : 0) + ' 1 ' + ex.toFixed(1) + ' ' + ey.toFixed(1)
})
const funnelMax = computed(() => Math.max(1, ...items.value.map(x => Number(x.value) || 0)))
function funnelWidth(it) {
  return Math.max(18, (Number(it.value) || 0) / funnelMax.value * 100)
}
function funnelColor(i) {
  const palette = ['#3b6ef6', '#5b8def', '#7aa7f7', '#9cc0ff', '#b8d3ff']
  return palette[i % palette.length]
}
const histValues = computed(() => Array.isArray(props.data.values) ? props.data.values.map(n => Number(n) || 0) : [])
const histMax = computed(() => Math.max(1, ...histValues.value))
function sparkPath(vals) {
  const arr = (vals || []).map(n => Number(n) || 0)
  if (!arr.length) return ''
  const max = Math.max(...arr, 1)
  const min = Math.min(...arr, 0)
  const W = 120, H = 30
  const step = arr.length > 1 ? W / (arr.length - 1) : 0
  return arr.map((v, i) => (i ? 'L' : 'M') + (i * step).toFixed(1) + ' ' + (H - 4 - (v - min) / (max - min || 1) * (H - 8)).toFixed(1)).join(' ')
}
function bulletPct(it) {
  const max = Number(it.max) || Number(it.target) || 100
  return Math.max(0, Math.min(100, (Number(it.value) || 0) / max * 100))
}
function bulletTargetPct(it) {
  const max = Number(it.max) || Number(it.target) || 100
  return Math.max(0, Math.min(100, (Number(it.target) || max) / max * 100))
}
function softColor(t) { return toneSoft[t] || toneSoft.primary }
function statusTone(text) {
  const s = String(text)
  if (/异常|失败|驳回|错误|超期/.test(s)) return 'danger'
  if (/处理|进行|待|审核中|进行中/.test(s)) return 'info'
  if (/完成|通过|成功|已发|已出/.test(s)) return 'success'
  if (/警告|关注/.test(s)) return 'warning'
  return 'primary'
}
function prettyData() {
  try {
    const o = {}
    Object.keys(props.data).forEach(k => { if (k !== 'type') o[k] = props.data[k] })
    const s = JSON.stringify(o)
    return s.length > 260 ? s.slice(0, 260) + '…' : s
  } catch (e) { return '' }
}
</script>

<template>
  <div class="aw">
    <div class="aw-toolbar">
      <span class="aw-type">{{ normType }}</span>
      <button class="aw-tb-btn" @click="copyData">{{ copied ? '已复制' : '复制数据' }}</button>
      <button class="aw-tb-btn" @click="emit('ask', normType)">换个组件</button>
    </div>
    <div v-if="normType === 'kpi'" class="aw-kpis">
      <div v-for="(it, i) in items" :key="i" class="aw-kpi" :style="{ '--c': valColor(it.tone), '--cb': softColor(it.tone) }">
        <div class="aw-kpi-top"><span class="aw-kpi-label">{{ it.label }}</span><span class="aw-kpi-ic">{{ it.icon || '▦' }}</span></div>
        <div class="aw-kpi-val">{{ it.value }}</div>
        <div v-if="it.trend" class="aw-kpi-foot" :class="String(it.trend).startsWith('-') || String(it.trend).startsWith('↓') ? 'down' : 'up'">
          {{ it.trend }}<span v-if="it.compare" class="aw-kpi-cmp">{{ it.compare }}</span>
        </div>
      </div>
    </div>

    <div v-else-if="normType === 'table'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▤</span><span class="aw-card-title">{{ data.title || '数据明细' }}</span><span class="aw-card-sub">{{ filteredRows.length }} 条</span></div>
      <div class="aw-tools">
        <div class="aw-search"><input v-model="search" placeholder="搜索表格内容…" @input="page = 1"></div>
      </div>
      <div class="aw-tablewrap">
        <table class="aw-table">
          <thead><tr><th v-for="(c, ci) in columns" :key="ci" @click="sortBy(ci)">{{ c }} <span class="aw-ar" :class="{ on: sortIdx === ci }">{{ sortIdx === ci ? (sortAsc ? '↑' : '↓') : '↕' }}</span></th></tr></thead>
          <tbody>
            <tr v-for="(r, ri) in pagedRows" :key="ri">
              <td v-for="(c, ci) in r" :key="ci">
                <span v-if="ci === columns.length - 1 && /^(已完成|处理中|异常|待审核|通过|失败|警告)$/.test(String(c))" class="aw-badge" :class="'aw-b-' + statusTone(c)">{{ c }}</span>
                <span v-else>{{ c }}</span>
              </td>
            </tr>
            <tr v-if="!pagedRows.length"><td :colspan="columns.length || 1" class="aw-empty">没有匹配的数据</td></tr>
          </tbody>
        </table>
      </div>
      <div v-if="totalPages > 1" class="aw-pager">
        <button :disabled="page === 1" @click="goPage(page - 1)">‹</button>
        <button v-for="n in totalPages" :key="n" :class="{ on: page === n }" @click="goPage(n)">{{ n }}</button>
        <button :disabled="page === totalPages" @click="goPage(page + 1)">›</button>
      </div>
    </div>

    <div v-else-if="normType === 'barchart'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▥</span><span class="aw-card-title">{{ data.title || '趋势分析' }}</span></div>
      <div class="aw-chart">
        <div class="aw-bars">
          <div v-for="(v, i) in values" :key="i" class="aw-barcol">
            <div class="aw-bar" :style="{ height: (v / maxVal * 100) + '%' }"><span class="aw-tip">{{ labels[i] || i }} · {{ v }}</span></div>
          </div>
        </div>
        <div class="aw-xlabels"><span v-for="(l, i) in labels" :key="i">{{ l }}</span></div>
      </div>
    </div>

    <div v-else-if="normType === 'linechart'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">〰</span><span class="aw-card-title">{{ data.title || '趋势图' }}</span><span class="aw-card-sub">{{ showArea ? '面积图' : '折线图' }}</span></div>
      <div class="aw-line-wrap">
        <svg class="aw-line" viewBox="0 0 600 190" preserveAspectRatio="none">
          <line v-for="g in 4" :key="g" x1="12" :y1="14 + (g - 1) * 47" x2="588" :y2="14 + (g - 1) * 47" class="aw-grid" />
          <path v-if="showArea" :d="areaPath" class="aw-area" />
          <path :d="linePath" class="aw-linepath" />
          <g v-for="(p, i) in linePoints" :key="i">
            <circle :cx="p.x" :cy="p.y" r="3.5" class="aw-dot"><title>{{ p.label }} · {{ p.v }}</title></circle>
          </g>
        </svg>
        <div class="aw-line-labels">
          <span v-for="(p, i) in linePoints" :key="i">{{ p.label }}</span>
        </div>
      </div>
    </div>

    <div v-else-if="normType === 'donut'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">◕</span><span class="aw-card-title">{{ data.title || '状态分布' }}</span></div>
      <div class="aw-donut-wrap">
        <div class="aw-donut" :style="{ background: donutGradient }"><div class="aw-donut-c"><b>{{ donutTotal }}</b><span>总计</span></div></div>
        <div class="aw-legend">
          <div v-for="(it, i) in items" :key="i" class="aw-legend-row">
            <i :style="{ background: it.color || '#3b6ef6' }"></i><span class="aw-legend-name">{{ it.label }}</span><b>{{ it.value }}</b>
            <span class="aw-legend-pc">{{ donutTotal ? Math.round(it.value / donutTotal * 100) : 0 }}%</span>
          </div>
        </div>
      </div>
    </div>

    <div v-else-if="normType === 'progress'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▤</span><span class="aw-card-title">{{ data.title || '完成进度' }}</span></div>
      <div class="aw-prog" v-for="(it, i) in items" :key="i">
        <div class="aw-prog-h"><span>{{ it.label }}</span><b :style="{ color: valColor(it.tone) }">{{ it.value }}%</b></div>
        <div class="aw-track"><div class="aw-fill" :style="{ width: Math.min(100, Number(it.value) || 0) + '%', background: valColor(it.tone) }"></div></div>
      </div>
    </div>

    <div v-else-if="normType === 'alert'" class="aw-alert" :style="{ background: softColor(data.tone), borderColor: valColor(data.tone) + '44', color: valColor(data.tone) }">
      <span class="aw-alert-ico">{{ data.tone === 'danger' ? '⛔' : data.tone === 'warning' ? '⚠️' : data.tone === 'success' ? '✅' : 'ℹ️' }}</span>
      <span><b v-if="data.title">{{ data.title }}　</b>{{ data.text }}</span>
    </div>

    <div v-else-if="normType === 'timeline'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">⌁</span><span class="aw-card-title">{{ data.title || '处理进度' }}</span></div>
      <div class="aw-timeline">
        <div v-for="(it, i) in items" :key="i" class="aw-ti" :class="{ wait: it.done === false }">
          <span class="aw-ti-dot">{{ it.done === false ? '' : '✓' }}</span>
          <div class="aw-ti-body"><div class="aw-ti-title">{{ it.title }}</div><div v-if="it.desc" class="aw-ti-desc">{{ it.desc }}</div></div>
          <span class="aw-ti-time">{{ it.time || '' }}</span>
        </div>
      </div>
    </div>

    <div v-else-if="normType === 'steps'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">⇥</span><span class="aw-card-title">{{ data.title || '流程步骤' }}</span></div>
      <div class="aw-steps">
        <template v-for="(it, i) in items" :key="i">
          <div class="aw-step" :class="(i + 1) < Number(data.current) ? 'done' : (i + 1) === Number(data.current) ? 'cur' : ''">
            <span class="aw-step-n">{{ (i + 1) < Number(data.current) ? '✓' : i + 1 }}</span><span class="aw-step-t">{{ it }}</span>
          </div>
          <span v-if="i < items.length - 1" class="aw-stepline"></span>
        </template>
      </div>
    </div>

    <div v-else-if="normType === 'cards'" class="aw-cards">
      <div v-for="(it, i) in items" :key="i" class="aw-quick" :style="{ '--c': valColor(it.tone), '--cb': softColor(it.tone) }">
        <div class="aw-quick-ic">{{ it.icon || '▦' }}</div>
        <div class="aw-quick-title">{{ it.title }}</div>
        <div class="aw-quick-desc">{{ it.desc }}</div>
        <span v-if="it.tag" class="aw-quick-tag">{{ it.tag }}</span>
      </div>
    </div>

    <div v-else-if="normType === 'statgrid'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▦</span><span class="aw-card-title">{{ data.title || '统计概览' }}</span></div>
      <div class="aw-statgrid">
        <div v-for="(it, i) in items" :key="i" class="aw-statitem" :style="{ '--c': valColor(it.tone), '--cb': softColor(it.tone) }">
          <div class="aw-staticon">{{ it.icon || '▦' }}</div>
          <div class="aw-statbody"><div class="aw-statlabel">{{ it.label }}</div><div class="aw-statval">{{ it.value }}</div><div v-if="it.sub" class="aw-statsub">{{ it.sub }}</div></div>
        </div>
      </div>
    </div>
    <div v-else-if="normType === 'areachart'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">〰</span><span class="aw-card-title">{{ data.title || '面积趋势' }}</span><span class="aw-card-sub">面积图</span></div>
      <div class="aw-line-wrap">
        <svg class="aw-line" viewBox="0 0 600 190" preserveAspectRatio="none">
          <line v-for="g in 4" :key="g" x1="12" :y1="14 + (g - 1) * 47" x2="588" :y2="14 + (g - 1) * 47" class="aw-grid" />
          <path :d="areaPath" class="aw-area" />
          <path :d="linePath" class="aw-linepath" />
          <g v-for="(p, i) in linePoints" :key="i"><circle :cx="p.x" :cy="p.y" r="3.5" class="aw-dot"><title>{{ p.label }} · {{ p.v }}</title></circle></g>
        </svg>
        <div class="aw-line-labels"><span v-for="(p, i) in linePoints" :key="i">{{ p.label }}</span></div>
      </div>
    </div>
    <div v-else-if="normType === 'stackedbar'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▥</span><span class="aw-card-title">{{ data.title || '堆叠柱状图' }}</span></div>
      <div class="aw-chart">
        <div class="aw-stackbars">
          <div v-for="(cat, ci) in (data.categories || [])" :key="ci" class="aw-stackcol">
            <div class="aw-stacktotal">
              <div v-for="(sr, si) in (data.series || [])" :key="si" class="aw-stackseg" :style="{ height: ((Number(sr.values && sr.values[ci]) || 0) / stackMax * 100) + '%', background: sr.color || '#3b6ef6' }" :title="sr.name + '：' + (sr.values && sr.values[ci])"></div>
            </div>
            <div class="aw-stacklabel">{{ cat }}</div>
          </div>
        </div>
        <div class="aw-stacklegend"><span v-for="(sr, si) in (data.series || [])" :key="si"><i :style="{ background: sr.color || '#3b6ef6' }"></i>{{ sr.name }}</span></div>
      </div>
    </div>
    <div v-else-if="normType === 'horizontalbar'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▤</span><span class="aw-card-title">{{ data.title || '横向条形图' }}</span></div>
      <div class="aw-hbars">
        <div v-for="(it, i) in items" :key="i" class="aw-hbar">
          <span class="aw-hbar-label">{{ it.label }}</span>
          <div class="aw-hbar-track"><div class="aw-hbar-fill" :style="{ width: (Number(it.value) || 0) / hbarMax * 100 + '%' }"></div></div>
          <span class="aw-hbar-val">{{ it.value }}</span>
        </div>
      </div>
    </div>
    <div v-else-if="normType === 'scatterchart'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">•</span><span class="aw-card-title">{{ data.title || '散点图' }}</span></div>
      <div class="aw-scatter-wrap">
        <svg class="aw-scatter" viewBox="0 0 600 220" preserveAspectRatio="none">
          <line v-for="g in 4" :key="g" x1="40" :y1="20 + (g - 1) * 60" x2="580" :y2="20 + (g - 1) * 60" class="aw-grid" />
          <circle v-for="(p, i) in scatterPoints" :key="i" :cx="p.x" :cy="p.y" r="5" class="aw-scatter-dot"><title>{{ p.label }} ({{ p.rawX }}, {{ p.rawY }})</title></circle>
        </svg>
        <div class="aw-scatter-axis"><span>{{ data.xLabel || 'X' }}</span><span>{{ data.yLabel || 'Y' }}</span></div>
      </div>
    </div>
    <div v-else-if="normType === 'radar'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">◈</span><span class="aw-card-title">{{ data.title || '雷达图' }}</span></div>
      <div class="aw-radar-wrap">
        <svg class="aw-radar" :viewBox="'0 0 ' + radarSize + ' ' + radarSize">
          <g v-for="l in 4" :key="l">
            <polygon :points="radarRing(l / 4)" class="aw-radar-ring" />
          </g>
          <polygon v-for="(sr, si) in radarSeries" :key="si" :points="radarPolygon(sr)" class="aw-radar-poly" :style="{ fill: (sr.color || '#3b6ef6') + '22', stroke: sr.color || '#3b6ef6' }" />
          <g v-for="(ax, ai) in (data.axes || [])" :key="ai"><text :x="radarAxisPos(ai).x" :y="radarAxisPos(ai).y" class="aw-radar-label">{{ ax }}</text></g>
        </svg>
      </div>
    </div>
    <div v-else-if="normType === 'heatmap'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▩</span><span class="aw-card-title">{{ data.title || '热力图' }}</span></div>
      <div class="aw-heat">
        <div class="aw-heat-row"><span class="aw-heat-corner"></span><span v-for="(c, ci) in (data.cols || [])" :key="ci" class="aw-heat-colhead">{{ c }}</span></div>
        <div v-for="(r, ri) in (data.rows || [])" :key="ri" class="aw-heat-row">
          <span class="aw-heat-rowhead">{{ r }}</span>
          <span v-for="(c, ci) in (data.cols || [])" :key="ci" class="aw-heat-cell" :style="{ background: heatColor((data.values && data.values[ri] && data.values[ri][ci]) || 0) }" :title="r + ' / ' + c + '：' + ((data.values && data.values[ri] && data.values[ri][ci]) || 0)">{{ (data.values && data.values[ri] && data.values[ri][ci]) || 0 }}</span>
        </div>
      </div>
    </div>
    <div v-else-if="normType === 'gauge'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">◔</span><span class="aw-card-title">{{ data.title || '仪表盘' }}</span></div>
      <div class="aw-gauge-wrap">
        <svg class="aw-gauge" viewBox="0 0 200 120">
          <path d="M20 100 A80 80 0 0 1 180 100" class="aw-gauge-bg" />
          <path :d="gaugeArc" class="aw-gauge-fg" :style="{ stroke: valColor(data.tone) }" />
          <text x="100" y="86" text-anchor="middle" class="aw-gauge-val">{{ gaugeValue }}</text>
        </svg>
        <div class="aw-gauge-label">{{ data.unit || '' }} · 目标 {{ data.max != null ? data.max : 100 }}</div>
      </div>
    </div>
    <div v-else-if="normType === 'funnel'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▽</span><span class="aw-card-title">{{ data.title || '漏斗图' }}</span></div>
      <div class="aw-funnel">
        <div v-for="(it, i) in items" :key="i" class="aw-funnel-row">
          <div class="aw-funnel-bar" :style="{ width: funnelWidth(it, i) + '%', background: funnelColor(i) }">{{ it.label }} · {{ it.value }}</div>
        </div>
      </div>
    </div>
    <div v-else-if="normType === 'treemap'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▦</span><span class="aw-card-title">{{ data.title || '矩形树图' }}</span></div>
      <div class="aw-treemap">
        <div v-for="(it, i) in items" :key="i" class="aw-treeitem" :style="{ flex: Math.max(1, Number(it.value) || 1), background: it.color || '#3b6ef6' }"><span>{{ it.label }}</span><b>{{ it.value }}</b></div>
      </div>
    </div>
    <div v-else-if="normType === 'pie'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">●</span><span class="aw-card-title">{{ data.title || '饼图' }}</span></div>
      <div class="aw-donut-wrap">
        <div class="aw-donut" :style="{ background: donutGradient }"><div class="aw-donut-c"><b>{{ donutTotal }}</b><span>总计</span></div></div>
        <div class="aw-legend"><div v-for="(it, i) in items" :key="i" class="aw-legend-row"><i :style="{ background: it.color || '#3b6ef6' }"></i><span class="aw-legend-name">{{ it.label }}</span><b>{{ it.value }}</b><span class="aw-legend-pc">{{ donutTotal ? Math.round(it.value / donutTotal * 100) : 0 }}%</span></div></div>
      </div>
    </div>
    <div v-else-if="normType === 'histogram'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▧</span><span class="aw-card-title">{{ data.title || '直方图' }}</span></div>
      <div class="aw-chart">
        <div class="aw-bars">
          <div v-for="(v, i) in histValues" :key="i" class="aw-barcol"><div class="aw-bar" :style="{ height: (v / histMax * 100) + '%' }"><span class="aw-tip">{{ (data.bins || [])[i] || i }} · {{ v }}</span></div></div>
        </div>
        <div class="aw-xlabels"><span v-for="(b, i) in (data.bins || [])" :key="i">{{ b }}</span></div>
      </div>
    </div>
    <div v-else-if="normType === 'sparkline'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">〜</span><span class="aw-card-title">{{ data.title || '迷你走势' }}</span></div>
      <div class="aw-sparks">
        <div v-for="(it, i) in items" :key="i" class="aw-spark">
          <span class="aw-spark-label">{{ it.label || '走势' }}</span>
          <svg class="aw-spark-svg" viewBox="0 0 120 30" preserveAspectRatio="none"><path :d="sparkPath(it.values || [])" class="aw-spark-line" :style="{ stroke: valColor(it.tone) }" fill="none" /></svg>
          <span class="aw-spark-val">{{ it.values && it.values.length ? it.values[it.values.length - 1] : '' }}</span>
        </div>
      </div>
    </div>
    <div v-else-if="normType === 'bullet'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▮</span><span class="aw-card-title">{{ data.title || '子弹图' }}</span></div>
      <div class="aw-bullets">
        <div v-for="(it, i) in items" :key="i" class="aw-bullet">
          <div class="aw-bullet-h"><span>{{ it.label }}</span><b>{{ it.value }} / {{ it.target || it.max || 100 }}</b></div>
          <div class="aw-bullet-track"><div class="aw-bullet-fill" :style="{ width: bulletPct(it) + '%', background: valColor(it.tone) }"></div><span class="aw-bullet-target" :style="{ left: bulletTargetPct(it) + '%' }"></span></div>
        </div>
      </div>
    </div>
    <div v-else-if="normType === 'compared'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">⇄</span><span class="aw-card-title">{{ data.title || '对比' }}</span></div>
      <div class="aw-compare">
        <div class="aw-compare-side left"><span>{{ (data.left || {}).label || '左' }}</span><b>{{ (data.left || {}).value }}</b></div>
        <div class="aw-compare-mid" :class="{ up: String(data.diff || '').startsWith('+') || String(data.diff || '').startsWith('↑'), down: String(data.diff || '').startsWith('-') || String(data.diff || '').startsWith('↓') }">{{ data.diff || '' }}</div>
        <div class="aw-compare-side right"><span>{{ (data.right || {}).label || '右' }}</span><b>{{ (data.right || {}).value }}</b></div>
      </div>
    </div>
    <div v-else-if="normType === 'kpilist'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">☰</span><span class="aw-card-title">{{ data.title || '指标清单' }}</span></div>
      <div class="aw-kpilist">
        <div v-for="(it, i) in items" :key="i" class="aw-kpilist-row"><span class="aw-kpilist-label">{{ it.label }}</span><b>{{ it.value }}</b><span v-if="it.change" class="aw-kpilist-change" :class="String(it.change).startsWith('-') || String(it.change).startsWith('↓') ? 'down' : 'up'">{{ it.change }}</span></div>
      </div>
    </div>
    <div v-else-if="normType === 'checklist'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">☑</span><span class="aw-card-title">{{ data.title || '检查清单' }}</span></div>
      <div class="aw-checklist">
        <div v-for="(it, i) in items" :key="i" class="aw-check-row" :class="{ done: it.done !== false }"><span class="aw-check-box">{{ it.done === false ? '' : '✓' }}</span><span>{{ it.text || it.label }}</span></div>
      </div>
    </div>
    <div v-else-if="normType === 'grid'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">▦</span><span class="aw-card-title">{{ data.title || '网格卡片' }}</span></div>
      <div class="aw-grid" :style="{ gridTemplateColumns: 'repeat(' + (Number(data.cols) || 3) + ', minmax(0,1fr))' }">
        <div v-for="(it, i) in items" :key="i" class="aw-grid-item"><div class="aw-grid-ic">{{ it.icon || '▦' }}</div><div class="aw-grid-title">{{ it.title }}</div><div v-if="it.desc" class="aw-grid-desc">{{ it.desc }}</div></div>
      </div>
    </div>
    <div v-else-if="normType === 'ranking'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">🏆</span><span class="aw-card-title">{{ data.title || '排行榜' }}</span></div>
      <div class="aw-ranking">
        <div v-for="(it, i) in items" :key="i" class="aw-rank-row"><span class="aw-rank-no" :class="'r' + (i + 1)">{{ i + 1 }}</span><span class="aw-rank-label">{{ it.label }}</span><b class="aw-rank-val">{{ it.value }}</b></div>
      </div>
    </div>
    <div v-else-if="normType === 'tree'" class="aw-card">
      <div class="aw-card-head"><span class="aw-card-ico">🌳</span><span class="aw-card-title">{{ data.title || '树形结构' }}</span></div>
      <div class="aw-tree">
        <div v-for="(node, i) in items" :key="i" class="aw-treenode">
          <div class="aw-tree-label">{{ node.label }}</div>
          <div v-if="node.children && node.children.length" class="aw-tree-children"><div v-for="(ch, j) in node.children" :key="j" class="aw-tree-leaf">{{ ch.label }}</div></div>
        </div>
      </div>
    </div>

    <div v-else class="aw-unknown">
      <div class="aw-unknown-head"><span class="aw-unknown-ico">◇</span><span>暂不支持的组件：{{ type || '未命名' }}</span></div>
      <div class="aw-unknown-body">{{ prettyData() }}</div>
      <div class="aw-unknown-tip">已保留原始内容，可更换说法让我用其它组件呈现</div>
    </div>
  </div>
</template>

<style scoped>
.aw { margin: 10px 0; font-size: 13px; position: relative; }
.aw-toolbar { display: flex; align-items: center; gap: 8px; padding: 2px 2px 6px; opacity: .35; transition: opacity .15s; }
.aw:hover .aw-toolbar { opacity: 1; }
.aw-type { font-size: 10px; color: #b0b8c6; background: #f5f7fa; border-radius: 5px; padding: 1px 6px; letter-spacing: .3px; }
.aw-tb-btn { border: 1px solid #e8ecf3; background: #fff; border-radius: 6px; font-size: 10.5px; color: #6b7688; padding: 2px 7px; cursor: pointer; }
.aw-tb-btn:hover { border-color: #3b6ef6; color: #3b6ef6; }
.aw-card { border: 1px solid #e8ecf3; border-radius: 10px; background: #fff; overflow: hidden; }
.aw-card-head { display: flex; align-items: center; gap: 8px; padding: 11px 14px; background: linear-gradient(100deg,#f8f9ff,#fff); border-bottom: 1px solid #eef1f6; }
.aw-card-ico { color: #3b6ef6; font-size: 15px; }
.aw-card-title { font-weight: 700; color: #1f2430; font-size: 13px; }
.aw-card-sub { margin-left: auto; font-size: 11px; color: #929cad; }
.aw-kpis { display: grid; grid-template-columns: repeat(auto-fit,minmax(140px,1fr)); gap: 10px; }
.aw-kpi { border: 1px solid #e8ecf3; border-radius: 10px; padding: 13px; background: #fff; transition: transform .15s, box-shadow .15s; }
.aw-kpi:hover { transform: translateY(-2px); box-shadow: 0 6px 18px rgba(16,24,40,.08); }
.aw-kpi-top { display: flex; align-items: center; justify-content: space-between; }
.aw-kpi-label { font-size: 12px; color: #525c6e; }
.aw-kpi-ic { width: 26px; height: 26px; border-radius: 8px; background: var(--cb); color: var(--c); display: flex; align-items: center; justify-content: center; font-size: 14px; }
.aw-kpi-val { font-size: 21px; font-weight: 750; color: #1f2430; margin-top: 10px; font-variant-numeric: tabular-nums; }
.aw-kpi-foot { font-size: 11.5px; font-weight: 600; margin-top: 6px; }
.aw-kpi-foot.up { color: #16a34a; }
.aw-kpi-foot.down { color: #ef4444; }
.aw-kpi-cmp { color: #929cad; font-weight: 400; margin-left: 5px; }
.aw-tools { padding: 10px 12px 0; }
.aw-search input { width: 100%; height: 32px; border: 1px solid #e8ecf3; border-radius: 8px; padding: 0 11px; font-size: 12px; outline: 0; }
.aw-search input:focus { border-color: #3b6ef6; box-shadow: 0 0 0 3px rgba(59,110,246,.1); }
.aw-tablewrap { overflow-x: auto; padding: 10px 12px 4px; }
.aw-table { width: 100%; border-collapse: collapse; font-size: 12px; }
.aw-table th { background: #f7f9fc; padding: 9px 10px; text-align: left; font-weight: 600; color: #525c6e; white-space: nowrap; cursor: pointer; user-select: none; border-bottom: 1px solid #e8ecf3; }
.aw-table th:hover { color: #3b6ef6; }
.aw-ar { color: #c2cad8; font-size: 10px; margin-left: 3px; }
.aw-ar.on { color: #3b6ef6; }
.aw-table td { padding: 9px 10px; border-bottom: 1px solid #f0f2f7; color: #525c6e; white-space: nowrap; }
.aw-table tbody tr:hover { background: #f8faff; }
.aw-table tbody tr:last-child td { border-bottom: 0; }
.aw-empty { text-align: center; color: #929cad; padding: 18px 0 !important; }
.aw-badge { display: inline-flex; align-items: center; gap: 5px; padding: 2px 8px; border-radius: 20px; font-size: 11px; font-weight: 600; }
.aw-badge:before { content: ''; width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.aw-b-primary { background: #eef3ff; color: #2563eb; }
.aw-b-success { background: #eafaf0; color: #15803d; }
.aw-b-warning { background: #fff7e8; color: #b45309; }
.aw-b-danger { background: #fef0f0; color: #dc2626; }
.aw-b-info { background: #eef3ff; color: #2563eb; }
.aw-pager { display: flex; gap: 5px; justify-content: flex-end; padding: 0 12px 12px; }
.aw-pager button { min-width: 27px; height: 27px; border: 1px solid #e8ecf3; background: #fff; border-radius: 6px; font-size: 11px; color: #525c6e; }
.aw-pager button:hover:not(:disabled) { border-color: #3b6ef6; color: #3b6ef6; }
.aw-pager button.on { background: #3b6ef6; border-color: #3b6ef6; color: #fff; }
.aw-pager button:disabled { opacity: .45; cursor: default; }
.aw-chart { padding: 14px 14px 12px; }
.aw-bars { height: 165px; display: flex; align-items: flex-end; gap: 2%; border-bottom: 1px solid #e8ecf3; }
.aw-barcol { flex: 1; height: 100%; display: flex; align-items: flex-end; }
.aw-bar { width: 100%; background: #3b6ef6; border-radius: 5px 5px 0 0; min-height: 3px; position: relative; cursor: pointer; transition: filter .15s; }
.aw-bar:nth-child(even) { background: #7fa0fb; }
.aw-bar:hover { filter: brightness(1.08); }
.aw-tip { position: absolute; bottom: calc(100% + 6px); left: 50%; transform: translateX(-50%); background: #1f2430; color: #fff; font-size: 11px; padding: 4px 8px; border-radius: 6px; white-space: nowrap; opacity: 0; pointer-events: none; transition: .15s; z-index: 2; }
.aw-bar:hover .aw-tip { opacity: 1; }
.aw-xlabels { display: flex; gap: 2%; padding-top: 8px; }
.aw-xlabels span { flex: 1; text-align: center; font-size: 10px; color: #929cad; overflow: hidden; }
.aw-line-wrap { padding: 14px 14px 12px; }
.aw-line { width: 100%; height: 180px; display: block; overflow: visible; }
.aw-grid { stroke: #eef1f6; stroke-width: 1; }
.aw-area { fill: rgba(59,110,246,.13); }
.aw-linepath { fill: none; stroke: #3b6ef6; stroke-width: 2.5; stroke-linejoin: round; stroke-linecap: round; }
.aw-dot { fill: #fff; stroke: #3b6ef6; stroke-width: 2.5; }
.aw-line-labels { display: flex; justify-content: space-between; padding-top: 4px; }
.aw-line-labels span { flex: 1; text-align: center; font-size: 10px; color: #929cad; overflow: hidden; }
.aw-donut-wrap { display: flex; align-items: center; justify-content: center; gap: 30px; padding: 18px; flex-wrap: wrap; }
.aw-donut { width: 150px; height: 150px; border-radius: 50%; position: relative; }
.aw-donut:after { content: ''; position: absolute; inset: 27px; background: #fff; border-radius: 50%; }
.aw-donut-c { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; z-index: 2; }
.aw-donut-c b { font-size: 19px; color: #1f2430; }
.aw-donut-c span { font-size: 11px; color: #929cad; }
.aw-legend { min-width: 170px; }
.aw-legend-row { display: flex; align-items: center; gap: 8px; font-size: 12px; padding: 6px 0; color: #525c6e; }
.aw-legend-row i { width: 10px; height: 10px; border-radius: 3px; }
.aw-legend-name { flex: 1; }
.aw-legend-row b { color: #1f2430; font-variant-numeric: tabular-nums; }
.aw-legend-pc { color: #929cad; font-size: 11px; width: 36px; text-align: right; }
.aw-prog { padding: 12px 14px 0; }
.aw-prog:last-child { padding-bottom: 14px; }
.aw-prog-h { display: flex; justify-content: space-between; font-size: 12px; color: #525c6e; margin-bottom: 6px; }
.aw-track { height: 7px; background: #eef1f6; border-radius: 9px; overflow: hidden; }
.aw-fill { height: 100%; border-radius: 9px; transition: width .4s; }
.aw-alert { display: flex; gap: 9px; padding: 11px 13px; border: 1px solid; border-radius: 9px; font-size: 12.5px; line-height: 1.6; }
.aw-alert-ico { flex-shrink: 0; }
.aw-alert b { font-weight: 700; }
.aw-timeline { padding: 14px 16px; }
.aw-ti { display: flex; gap: 11px; position: relative; padding-bottom: 16px; }
.aw-ti:last-child { padding-bottom: 0; }
.aw-ti:before { content: ''; position: absolute; left: 9px; top: 20px; bottom: 0; width: 1.5px; background: #e4e9f2; }
.aw-ti:last-child:before { display: none; }
.aw-ti-dot { width: 19px; height: 19px; border-radius: 50%; background: #eafaf0; color: #16a34a; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; flex-shrink: 0; z-index: 1; }
.aw-ti.wait .aw-ti-dot { background: #eef1f6; color: #929cad; border: 2px solid #cbd3e0; }
.aw-ti-body { flex: 1; }
.aw-ti-title { font-size: 12.5px; font-weight: 600; color: #1f2430; }
.aw-ti-desc { font-size: 11px; color: #929cad; margin-top: 3px; }
.aw-ti-time { font-size: 11px; color: #929cad; white-space: nowrap; }
.aw-steps { display: flex; align-items: center; padding: 16px; flex-wrap: wrap; gap: 0; }
.aw-step { display: flex; align-items: center; gap: 7px; }
.aw-step-n { width: 24px; height: 24px; border-radius: 50%; background: #eef1f6; color: #929cad; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.aw-step.done .aw-step-n { background: #eafaf0; color: #16a34a; }
.aw-step.cur .aw-step-n { background: #3b6ef6; color: #fff; }
.aw-step-t { font-size: 12px; color: #525c6e; white-space: nowrap; }
.aw-step.cur .aw-step-t { color: #3b6ef6; font-weight: 600; }
.aw-stepline { flex: 1; height: 1.5px; background: #e4e9f2; margin: 0 8px; min-width: 12px; }
.aw-cards { display: grid; grid-template-columns: repeat(auto-fit,minmax(150px,1fr)); gap: 10px; }
.aw-quick { border: 1px solid #e8ecf3; border-radius: 10px; padding: 13px; background: #fff; transition: transform .15s, box-shadow .15s; }
.aw-quick:hover { transform: translateY(-2px); box-shadow: 0 6px 18px rgba(16,24,40,.08); }
.aw-quick-ic { width: 30px; height: 30px; border-radius: 9px; background: var(--cb); color: var(--c); display: flex; align-items: center; justify-content: center; font-size: 16px; margin-bottom: 10px; }
.aw-quick-title { font-size: 13px; font-weight: 700; color: #1f2430; }
.aw-quick-desc { font-size: 11px; color: #929cad; margin-top: 4px; line-height: 1.5; }
.aw-quick-tag { display: inline-block; margin-top: 10px; font-size: 11px; color: var(--c); background: var(--cb); padding: 2px 8px; border-radius: 6px; }
.aw-unknown { border: 1px dashed #d8deea; border-radius: 10px; background: #fbfcff; padding: 12px 14px; }
.aw-unknown-head { display: flex; align-items: center; gap: 8px; font-size: 12.5px; font-weight: 700; color: #6b7688; }
.aw-unknown-ico { color: #f59e0b; font-size: 15px; }
.aw-unknown-body { font-size: 11px; color: #929cad; margin: 8px 0 6px; line-height: 1.6; word-break: break-all; font-variant-numeric: tabular-nums; }
.aw-unknown-tip { font-size: 11px; color: #b0b8c6; }
.aw-statgrid { display: grid; grid-template-columns: repeat(auto-fit,minmax(160px,1fr)); gap: 10px; padding: 12px; }
.aw-statitem { display: flex; gap: 10px; align-items: center; border: 1px solid #e8ecf3; border-radius: 10px; padding: 11px 12px; background: #fff; }
.aw-staticon { width: 32px; height: 32px; border-radius: 9px; background: var(--cb); color: var(--c); display: flex; align-items: center; justify-content: center; font-size: 15px; flex-shrink: 0; }
.aw-statlabel { font-size: 11px; color: #6b7688; }
.aw-statval { font-size: 17px; font-weight: 750; color: #1f2430; font-variant-numeric: tabular-nums; }
.aw-statsub { font-size: 10.5px; color: #929cad; }
.aw-stackbars { display: flex; align-items: flex-end; gap: 3%; height: 165px; border-bottom: 1px solid #e8ecf3; }
.aw-stackcol { flex: 1; display: flex; flex-direction: column; align-items: center; height: 100%; justify-content: flex-end; }
.aw-stacktotal { width: 100%; flex: 1; display: flex; flex-direction: column-reverse; justify-content: flex-start; }
.aw-stackseg { width: 100%; }
.aw-stacklabel { font-size: 10px; color: #929cad; padding-top: 6px; }
.aw-stacklegend { display: flex; gap: 14px; flex-wrap: wrap; padding-top: 8px; font-size: 11px; color: #6b7688; }
.aw-stacklegend i { display: inline-block; width: 9px; height: 9px; border-radius: 2px; margin-right: 5px; }
.aw-hbars { padding: 14px; display: flex; flex-direction: column; gap: 10px; }
.aw-hbar { display: flex; align-items: center; gap: 10px; font-size: 12px; }
.aw-hbar-label { width: 84px; color: #525c6e; text-align: right; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.aw-hbar-track { flex: 1; height: 12px; background: #eef1f6; border-radius: 7px; overflow: hidden; }
.aw-hbar-fill { height: 100%; background: #3b6ef6; border-radius: 7px; transition: width .3s; }
.aw-hbar-val { width: 52px; font-variant-numeric: tabular-nums; color: #1f2430; font-weight: 600; }
.aw-scatter-wrap { padding: 10px 14px 12px; }
.aw-scatter { width: 100%; height: 200px; display: block; overflow: visible; }
.aw-scatter-dot { fill: #3b6ef6; fill-opacity: .75; stroke: #fff; stroke-width: 1.5; }
.aw-scatter-axis { display: flex; justify-content: space-between; font-size: 10px; color: #929cad; padding-top: 2px; }
.aw-radar-wrap { display: flex; justify-content: center; padding: 12px; }
.aw-radar { width: 300px; height: 300px; }
.aw-radar-ring { fill: none; stroke: #e8ecf3; stroke-width: 1; }
.aw-radar-poly { stroke-width: 2; }
.aw-radar-label { font-size: 9px; fill: #6b7688; text-anchor: middle; }
.aw-heat { padding: 12px; overflow-x: auto; }
.aw-heat-row { display: flex; }
.aw-heat-corner, .aw-heat-rowhead, .aw-heat-colhead { width: 64px; height: 26px; font-size: 11px; color: #6b7688; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.aw-heat-rowhead { justify-content: flex-end; padding-right: 8px; }
.aw-heat-cell { width: 48px; height: 26px; margin: 2px; border-radius: 4px; font-size: 10.5px; display: flex; align-items: center; justify-content: center; color: #fff; font-weight: 600; }
.aw-gauge-wrap { padding: 12px; text-align: center; }
.aw-gauge { width: 220px; height: 120px; }
.aw-gauge-bg { fill: none; stroke: #eef1f6; stroke-width: 14; stroke-linecap: round; }
.aw-gauge-fg { fill: none; stroke-width: 14; stroke-linecap: round; }
.aw-gauge-val { font-size: 22px; font-weight: 750; fill: #1f2430; }
.aw-gauge-label { font-size: 11px; color: #929cad; }
.aw-funnel { padding: 12px 16px; display: flex; flex-direction: column; gap: 4px; align-items: center; }
.aw-funnel-row { width: 100%; display: flex; justify-content: center; }
.aw-funnel-bar { color: #fff; font-size: 11.5px; text-align: center; padding: 6px 8px; border-radius: 5px; white-space: nowrap; overflow: hidden; }
.aw-treemap { display: flex; gap: 4px; height: 140px; padding: 12px; }
.aw-treeitem { flex: 1; border-radius: 6px; color: #fff; display: flex; flex-direction: column; justify-content: center; align-items: center; font-size: 11px; min-width: 40px; }
.aw-treeitem b { font-size: 13px; }
.aw-sparks { padding: 12px; display: flex; flex-direction: column; gap: 8px; }
.aw-spark { display: flex; align-items: center; gap: 10px; font-size: 12px; }
.aw-spark-label { width: 60px; color: #525c6e; }
.aw-spark-svg { flex: 1; height: 30px; }
.aw-spark-line { stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
.aw-spark-val { width: 44px; text-align: right; font-weight: 600; color: #1f2430; }
.aw-bullets { padding: 12px 14px; display: flex; flex-direction: column; gap: 12px; }
.aw-bullet-h { display: flex; justify-content: space-between; font-size: 12px; color: #525c6e; }
.aw-bullet-track { position: relative; height: 10px; background: #eef1f6; border-radius: 6px; margin-top: 5px; }
.aw-bullet-fill { height: 100%; border-radius: 6px; }
.aw-bullet-target { position: absolute; top: -3px; width: 2px; height: 16px; background: #1f2430; }
.aw-compare { display: flex; align-items: center; gap: 12px; padding: 16px; }
.aw-compare-side { flex: 1; text-align: center; border: 1px solid #e8ecf3; border-radius: 10px; padding: 12px; }
.aw-compare-side span { display: block; font-size: 11px; color: #6b7688; }
.aw-compare-side b { font-size: 20px; color: #1f2430; }
.aw-compare-mid { font-size: 14px; font-weight: 700; color: #6b7688; }
.aw-compare-mid.up { color: #16a34a; }
.aw-compare-mid.down { color: #ef4444; }
.aw-kpilist { padding: 6px 14px 10px; }
.aw-kpilist-row { display: flex; align-items: center; gap: 10px; padding: 8px 0; border-bottom: 1px solid #f0f2f7; font-size: 12.5px; }
.aw-kpilist-row:last-child { border-bottom: 0; }
.aw-kpilist-label { flex: 1; color: #525c6e; }
.aw-kpilist-row b { color: #1f2430; }
.aw-kpilist-change { width: 60px; text-align: right; font-size: 11.5px; }
.aw-kpilist-change.up { color: #16a34a; }
.aw-kpilist-change.down { color: #ef4444; }
.aw-checklist { padding: 12px 14px; display: flex; flex-direction: column; gap: 8px; }
.aw-check-row { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: #525c6e; }
.aw-check-box { width: 18px; height: 18px; border-radius: 5px; border: 1.5px solid #cbd3e0; display: flex; align-items: center; justify-content: center; font-size: 11px; color: #fff; flex-shrink: 0; }
.aw-check-row.done .aw-check-box { background: #16a34a; border-color: #16a34a; }
.aw-grid { padding: 12px; display: grid; gap: 10px; }
.aw-grid-item { border: 1px solid #e8ecf3; border-radius: 10px; padding: 12px; }
.aw-grid-ic { font-size: 18px; }
.aw-grid-title { font-size: 12.5px; font-weight: 600; color: #1f2430; margin-top: 4px; }
.aw-grid-desc { font-size: 11px; color: #929cad; margin-top: 3px; }
.aw-ranking { padding: 10px 14px 12px; }
.aw-rank-row { display: flex; align-items: center; gap: 10px; padding: 8px 0; border-bottom: 1px solid #f0f2f7; font-size: 12.5px; }
.aw-rank-row:last-child { border-bottom: 0; }
.aw-rank-no { width: 22px; height: 22px; border-radius: 50%; background: #eef1f6; color: #6b7688; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 700; }
.aw-rank-no.r1 { background: #fef3c7; color: #b45309; }
.aw-rank-no.r2 { background: #e8ecf3; color: #475569; }
.aw-rank-no.r3 { background: #fde8d7; color: #b45309; }
.aw-rank-label { flex: 1; color: #525c6e; }
.aw-rank-val { color: #1f2430; }
.aw-tree { padding: 12px 14px; }
.aw-treenode { margin-bottom: 8px; }
.aw-tree-label { display: inline-block; padding: 4px 10px; background: #eef3ff; color: #2563eb; border-radius: 6px; font-size: 12px; font-weight: 600; }
.aw-tree-children { margin: 6px 0 0 16px; padding-left: 12px; border-left: 1.5px solid #e4e9f2; display: flex; flex-direction: column; gap: 4px; }
.aw-tree-leaf { font-size: 12px; color: #525c6e; }

</style>
