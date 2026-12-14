import { getToken } from './index'

let config = {
  mode: 'mock',
  endpoint: '/api/agui/run',
  token: null
}

export function configureAgui(options = {}) {
  config = { ...config, ...options }
}

export function getAguiConfig() {
  return { ...config }
}

const DEMO_KB = [
  {
    keys: ['采购', '订单', 'po'],
    text: '在 U9 里，采购订单的标准流程是：\n\n1. 采购部门根据需求生成**采购订单**\n2. 订单审核通过后，做**采购收货单**入库\n3. 收货单审核后生成**采购入库单**并更新库存\n4. 财务根据供应商发票做**应付单**结算\n\n你可以在左侧菜单的「U9 → 供应链 → 采购管理」下查看对应的操作手册。需要我展开某一步的详细说明吗？'
  },
  {
    keys: ['报表', '统计', '查询'],
    text: 'U9 的报表分两类：\n\n- **业务报表**：如采购明细表、销售统计表，在对应业务模块的「报表」菜单里\n- **财务报表**：如资产负债表、利润表，在「财务管理 → 总账」下\n\n查询时记得先选对**组织**和**期间**，否则会查不到数据。你想查哪一类报表？'
  },
  {
    keys: ['报销', '费用'],
    text: '费用报销流程一般是：\n\n1. 员工发起**费用报销单**，填写费用明细和金额\n2. 部门主管审批\n3. 财务审核\n4. 出纳付款\n\n具体审批节点会根据金额和公司制度变化。左侧「费用报销」栏目里有详细的操作截图。'
  }
]

function pickDemo(text) {
  const lower = String(text || '').toLowerCase()
  for (const item of DEMO_KB) {
    if (item.keys.some(k => lower.indexOf(k) >= 0)) return item.text
  }
  return '这是 AI 助手的界面演示。\n\n目前对接需求还没确定，这条回复来自**本地模拟数据**，用来展示对话和流式输出效果。\n\n需求确定后，只需在 `api/agui.js` 里把 `mode` 切成 `http` 并配置智能体地址，就能接真实的 AG-UI 服务——界面这一层不用改。'
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms))
}

async function* mockStream(messages, signal) {
  yield { type: 'RUN_STARTED', threadId: 'demo' }
  const last = [...messages].reverse().find(m => m.role === 'user')
  const full = pickDemo(last ? last.content : '')
  const messageId = 'm_' + Date.now()
  yield { type: 'TEXT_MESSAGE_START', messageId, role: 'assistant' }
  let i = 0
  while (i < full.length) {
    if (signal && signal.aborted) {
      yield { type: 'RUN_FINISHED', result: 'aborted' }
      return
    }
    const step = 3 + Math.floor(Math.random() * 5)
    const chunk = full.slice(i, i + step)
    i += step
    yield { type: 'TEXT_MESSAGE_CONTENT', messageId, delta: chunk }
    await sleep(16)
  }
  yield { type: 'TEXT_MESSAGE_END', messageId }
  yield { type: 'RUN_FINISHED', result: 'success' }
}

async function* httpStream(messages, signal) {
  const token = config.token !== null ? config.token : getToken()
  const headers = { 'Content-Type': 'application/json', Accept: 'text/event-stream' }
  if (token) headers.Authorization = 'Bearer ' + token
  const response = await fetch(config.endpoint, {
    method: 'POST',
    headers,
    body: JSON.stringify({ messages, threadId: config.threadId || null }),
    signal
  })
  if (!response.ok || !response.body) {
    yield { type: 'RUN_ERROR', message: '智能体服务返回 ' + response.status }
    return
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const parts = buffer.split('\n\n')
    buffer = parts.pop() || ''
    for (const part of parts) {
      const dataLine = part.split('\n').find(l => l.startsWith('data:'))
      if (!dataLine) continue
      const payload = dataLine.slice(5).trim()
      if (!payload || payload === '[DONE]') continue
      try {
        yield JSON.parse(payload)
      } catch (e) {
        yield { type: 'RAW', data: payload }
      }
    }
  }
}

export function streamAgui(messages, signal) {
  return config.mode === 'http' ? httpStream(messages, signal) : mockStream(messages, signal)
}
