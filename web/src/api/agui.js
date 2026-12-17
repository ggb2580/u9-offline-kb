import { getToken } from './index'

let config = {
  endpoint: '/api/agui/run',
  token: null
}

export function configureAgui(options = {}) {
  config = { ...config, ...options }
}

export function getAguiConfig() {
  return { ...config }
}

export async function getAiPublicConfig() {
  try {
    const res = await fetch('/api/ai/public', { headers: { Accept: 'application/json' } })
    if (!res.ok) return null
    const body = await res.json()
    return body && body.code === 0 ? body.data : null
  } catch (e) {
    return null
  }
}

async function* httpStream(messages, signal, sessionId, approvedApprovalId) {
  const token = config.token !== null ? config.token : getToken()
  const headers = { 'Content-Type': 'application/json', Accept: 'text/event-stream' }
  if (token) headers.Authorization = 'Bearer ' + token
  let response
  try {
    response = await fetch(config.endpoint, {
      method: 'POST',
      headers,
      body: JSON.stringify({ messages, threadId: config.threadId || sessionId || null, sessionId: sessionId || null, approvedApprovalId: approvedApprovalId || null }),
      signal
    })
  } catch (e) {
    yield { type: 'RUN_ERROR', message: '无法连接智能体服务：' + (e.message || '网络错误') }
    return
  }
  if (!response.ok || !response.body) {
    yield { type: 'RUN_ERROR', message: '智能体服务返回 ' + response.status }
    return
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  try {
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
  } finally {
    try { reader.releaseLock() } catch (e) { void e }
  }
}

export function streamAgui(messages, signal, sessionId, approvedApprovalId) {
  return httpStream(messages, signal, sessionId, approvedApprovalId)
}
