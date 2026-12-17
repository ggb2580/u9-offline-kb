<script setup>
import { ref, onMounted } from 'vue'
import request from '../../api'

const tab = ref('monitor')
const days = ref(7)
const overview = ref(null)
const loading = ref(false)

// 评测
const cases = ref([])
const results = ref([])
const summary = ref(null)
const newCase = ref({ name: '', question: '', expectedKeywords: '', forbiddenKeywords: '', expectedTool: '', category: '' })
const running = ref(false)

// 记忆
const memories = ref([])
const memPrincipal = ref(localStorage.getItem('admin_principal') || 'admin:admin')

// 定时任务
const tasks = ref([])
const newTask = ref({ name: '', prompt: '', frequency: 'DAILY', runTime: '09:00', dayOfWeek: 1 })

async function loadMonitor() {
  loading.value = true
  try {
    const r = await request.get('/ai/monitor/overview', { params: { days: days.value } })
    overview.value = r
  } catch (e) {
    overview.value = null
  } finally {
    loading.value = false
  }
}

async function loadCases() {
  try {
    cases.value = (await request.get('/ai/eval/cases')) || []
  } catch (e) { cases.value = [] }
}

async function loadResults() {
  try {
    results.value = (await request.get('/ai/eval/results')) || []
    summary.value = await request.get('/ai/eval/summary').catch(() => null)
  } catch (e) { results.value = [] }
}

async function saveCase() {
  if (!newCase.value.question) return
  await request.post('/ai/eval/cases', newCase.value)
  newCase.value = { name: '', question: '', expectedKeywords: '', forbiddenKeywords: '', expectedTool: '', category: '' }
  await loadCases()
}

async function removeCase(id) {
  await request.delete(`/ai/eval/cases/${id}`)
  await loadCases()
}

async function runEval() {
  running.value = true
  try {
    results.value = (await request.post('/ai/eval/run', null, { params: { principal: memPrincipal.value } })) || []
    summary.value = await request.get('/ai/eval/summary').catch(() => null)
  } finally {
    running.value = false
  }
}

async function loadMemories() {
  try {
    memories.value = (await request.get('/ai/memories', { params: { principal: memPrincipal.value } })) || []
  } catch (e) { memories.value = [] }
}

async function removeMemory(id) {
  await request.delete(`/ai/memories/${id}`, { params: { principal: memPrincipal.value } })
  await loadMemories()
}

async function loadTasks() {
  try {
    tasks.value = (await request.get('/ai/scheduled-tasks')) || []
  } catch (e) { tasks.value = [] }
}

async function createTask() {
  if (!newTask.value.name || !newTask.value.prompt) return
  await request.post('/ai/scheduled-tasks', { ...newTask.value, principal: memPrincipal.value })
  newTask.value = { name: '', prompt: '', frequency: 'DAILY', runTime: '09:00', dayOfWeek: 1 }
  await loadTasks()
}

async function toggleTask(t) {
  await request.post(`/ai/scheduled-tasks/${t.id}/toggle`, null, { params: { enabled: !t.enabled } })
  await loadTasks()
}

async function removeTask(id) {
  await request.delete(`/ai/scheduled-tasks/${id}`, { params: { principal: memPrincipal.value } })
  await loadTasks()
}

function switchTab(t) {
  tab.value = t
  if (t === 'monitor') loadMonitor()
  if (t === 'eval') { loadCases(); loadResults() }
  if (t === 'memory') loadMemories()
  if (t === 'scheduled') loadTasks()
}

onMounted(() => loadMonitor())
</script>

<template>
  <div class="agent-admin">
    <div class="agent-tabs">
      <button :class="{ active: tab === 'monitor' }" @click="switchTab('monitor')">监控总览</button>
      <button :class="{ active: tab === 'eval' }" @click="switchTab('eval')">评测</button>
      <button :class="{ active: tab === 'memory' }" @click="switchTab('memory')">长期记忆</button>
      <button :class="{ active: tab === 'scheduled' }" @click="switchTab('scheduled')">定时任务</button>
    </div>

    <!-- 监控 -->
    <div v-if="tab === 'monitor'" class="agent-panel">
      <div class="agent-toolbar">
        <label>统计天数
          <select v-model.number="days" @change="loadMonitor">
            <option :value="7">近 7 天</option>
            <option :value="30">近 30 天</option>
            <option :value="90">近 90 天</option>
          </select>
        </label>
      </div>
      <div v-if="overview" class="agent-cards">
        <div class="agent-card"><span>总运行次数</span><b>{{ overview.totalRuns }}</b></div>
        <div class="agent-card"><span>成功率</span><b>{{ overview.successRate }}%</b></div>
        <div class="agent-card"><span>失败次数</span><b>{{ overview.failedRuns }}</b></div>
        <div class="agent-card"><span>工具调用次数</span><b>{{ overview.toolCalls }}</b></div>
        <div class="agent-card"><span>平均耗时</span><b>{{ overview.avgElapsedMs }} ms</b></div>
        <div class="agent-card"><span>Token 消耗</span><b>{{ overview.totalTokens }}</b></div>
        <div class="agent-card"><span>成本</span><b>{{ overview.totalCost }}</b></div>
      </div>
      <div v-if="overview && overview.toolStats && overview.toolStats.length" class="agent-section">
        <h4>工具调用统计</h4>
        <table class="agent-table">
          <thead><tr><th>工具</th><th>调用次数</th><th>失败次数</th></tr></thead>
          <tbody>
            <tr v-for="t in overview.toolStats" :key="t.name">
              <td>{{ t.name }}</td><td>{{ t.calls }}</td><td>{{ t.failures }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-if="overview && overview.daily && overview.daily.length" class="agent-section">
        <h4>每日运行趋势</h4>
        <table class="agent-table">
          <thead><tr><th>日期</th><th>运行</th><th>成功</th><th>失败</th><th>Token</th></tr></thead>
          <tbody>
            <tr v-for="d in overview.daily" :key="d.date">
              <td>{{ d.date }}</td><td>{{ d.runs }}</td><td>{{ d.success }}</td><td>{{ d.failed }}</td><td>{{ d.tokens }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- 评测 -->
    <div v-if="tab === 'eval'" class="agent-panel">
      <div class="agent-section">
        <h4>新增评测用例</h4>
        <div class="agent-form">
          <input v-model="newCase.name" placeholder="用例名称" />
          <input v-model="newCase.question" placeholder="测试问题" />
          <input v-model="newCase.expectedKeywords" placeholder="期望关键词(逗号分隔)" />
          <input v-model="newCase.forbiddenKeywords" placeholder="禁止关键词(逗号分隔)" />
          <input v-model="newCase.expectedTool" placeholder="期望工具(可选)" />
          <input v-model="newCase.category" placeholder="分类(可选)" />
          <button class="btn primary" @click="saveCase">添加</button>
          <button class="btn" :disabled="running" @click="runEval">{{ running ? '评测中…' : '运行全部评测' }}</button>
        </div>
      </div>
      <div v-if="summary" class="agent-cards">
        <div class="agent-card"><span>用例数</span><b>{{ summary.total }}</b></div>
        <div class="agent-card"><span>通过</span><b>{{ summary.passed }}</b></div>
        <div class="agent-card"><span>失败</span><b>{{ summary.failed }}</b></div>
        <div class="agent-card"><span>通过率</span><b>{{ summary.passRate }}%</b></div>
      </div>
      <div class="agent-section">
        <h4>评测用例（{{ cases.length }}）</h4>
        <table class="agent-table">
          <thead><tr><th>名称</th><th>问题</th><th>期望关键词</th><th>期望工具</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="c in cases" :key="c.id">
              <td>{{ c.name }}</td><td>{{ c.question }}</td><td>{{ c.expectedKeywords }}</td><td>{{ c.expectedTool }}</td>
              <td><button class="btn" @click="removeCase(c.id)">删除</button></td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="agent-section">
        <h4>最近评测结果（{{ results.length }}）</h4>
        <table class="agent-table">
          <thead><tr><th>用例</th><th>通过</th><th>命中关键词</th><th>未命中</th><th>工具</th></tr></thead>
          <tbody>
            <tr v-for="r in results" :key="r.id">
              <td>{{ r.caseName }}</td>
              <td :class="{ ok: r.passed, bad: !r.passed }">{{ r.passed ? '通过' : '失败' }}</td>
              <td>{{ r.hitKeywords }}</td><td>{{ r.missKeywords }}</td><td>{{ r.toolsUsed }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- 记忆 -->
    <div v-if="tab === 'memory'" class="agent-panel">
      <div class="agent-toolbar">
        <label>用户 Principal
          <input v-model="memPrincipal" placeholder="admin:admin 或 tenant:1" @change="loadMemories" />
        </label>
        <button class="btn" @click="loadMemories">刷新</button>
      </div>
      <table class="agent-table">
        <thead><tr><th>类型</th><th>标题</th><th>内容</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="m in memories" :key="m.id">
            <td>{{ m.kind }}</td><td>{{ m.title }}</td><td>{{ m.content }}</td>
            <td><button class="btn" @click="removeMemory(m.id)">删除</button></td>
          </tr>
          <tr v-if="!memories.length"><td colspan="4" class="empty">暂无长期记忆（可在对话中让 Agent 记住偏好）</td></tr>
        </tbody>
      </table>
    </div>

    <!-- 定时任务 -->
    <div v-if="tab === 'scheduled'" class="agent-panel">
      <div class="agent-section">
        <h4>新建定时任务</h4>
        <div class="agent-form">
          <input v-model="newTask.name" placeholder="任务名称" />
          <input v-model="newTask.prompt" placeholder="交给 Agent 执行的指令" />
          <select v-model="newTask.frequency">
            <option value="DAILY">每天</option>
            <option value="WEEKLY">每周</option>
            <option value="HOURLY">每小时</option>
            <option value="ONCE">单次</option>
          </select>
          <input v-model="newTask.runTime" placeholder="HH:mm 如 09:00" />
          <button class="btn primary" @click="createTask">创建</button>
        </div>
      </div>
      <table class="agent-table">
        <thead><tr><th>名称</th><th>指令</th><th>频率</th><th>时间</th><th>启用</th><th>上次状态</th><th>下次执行</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="t in tasks" :key="t.id">
            <td>{{ t.name }}</td><td>{{ t.prompt }}</td><td>{{ t.frequency }}</td><td>{{ t.runTime }}</td>
            <td><input type="checkbox" :checked="!!t.enabled" @change="toggleTask(t)" /></td>
            <td :class="{ ok: t.lastStatus === 'SUCCESS', bad: t.lastStatus === 'FAILED' }">{{ t.lastStatus || '-' }}</td>
            <td>{{ t.nextRunAt || '-' }}</td>
            <td><button class="btn" @click="removeTask(t.id)">删除</button></td>
          </tr>
          <tr v-if="!tasks.length"><td colspan="8" class="empty">暂无定时任务</td></tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.agent-admin { padding: 16px; }
.agent-tabs { display: flex; gap: 8px; margin-bottom: 16px; border-bottom: 1px solid #e5e7eb; }
.agent-tabs button { border: none; background: transparent; padding: 8px 14px; cursor: pointer; color: #64748b; font-size: 14px; }
.agent-tabs button.active { color: #2563eb; font-weight: 600; border-bottom: 2px solid #2563eb; }
.agent-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 12px; margin-bottom: 16px; }
.agent-card { background: #f8fafc; border: 1px solid #e5e7eb; border-radius: 8px; padding: 12px; display: flex; flex-direction: column; gap: 6px; }
.agent-card span { font-size: 12px; color: #64748b; }
.agent-card b { font-size: 20px; }
.agent-section { margin-bottom: 18px; }
.agent-section h4 { margin: 0 0 8px; font-size: 14px; }
.agent-form { display: flex; flex-wrap: wrap; gap: 8px; }
.agent-form input, .agent-form select { padding: 6px 8px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 13px; }
.agent-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.agent-table th, .agent-table td { border-bottom: 1px solid #eef2f7; padding: 8px 10px; text-align: left; word-break: break-all; }
.agent-table th { color: #64748b; font-weight: 500; background: #f8fafc; }
.agent-table td.ok { color: #059669; }
.agent-table td.bad { color: #dc2626; }
.agent-toolbar { display: flex; gap: 12px; align-items: center; margin-bottom: 12px; font-size: 13px; }
.agent-toolbar input { padding: 6px 8px; border: 1px solid #cbd5e1; border-radius: 6px; }
.btn { padding: 6px 12px; border-radius: 6px; border: 1px solid #cbd5e1; background: #fff; cursor: pointer; font-size: 13px; }
.btn.primary { background: #2563eb; color: #fff; border-color: #2563eb; }
.empty { text-align: center; color: #94a3b8; padding: 24px; }
</style>
