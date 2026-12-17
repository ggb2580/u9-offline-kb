import axios from 'axios'

const TOKEN_KEY = 'kb_admin_token'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token || '')
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY)
}

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

request.interceptors.request.use(config => {
  const token = getToken()
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  response => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 401) {
        clearToken()
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
        return Promise.reject(new Error(body.message || '未登录'))
      }
      if (body.code !== 0) {
        return Promise.reject(new Error(body.message || '请求失败'))
      }
      return body.data
    }
    return body
  },
  error => {
    if (error.response && error.response.status === 401) {
      clearToken()
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
      return Promise.reject(new Error('未登录或登录已过期'))
    }
    const msg = error.response?.data?.message || error.message || '网络错误'
    return Promise.reject(new Error(msg))
  }
)

export const healthApi = {
  check: () => request.get('/health')
}

export const authApi = {
  login: data => request.post('/auth/admin-login', data),
  logout: () => request.post('/auth/logout'),
  me: () => request.get('/auth/me')
}

export const adminAccountApi = {
  list: () => request.get('/admin/accounts'),
  create: data => request.post('/admin/accounts', data),
  update: (id, data) => request.put(`/admin/accounts/${id}`, data),
  changePassword: (id, data) => request.put(`/admin/accounts/${id}/password`, data),
  remove: id => request.delete(`/admin/accounts/${id}`),
  roles: () => request.get('/admin/roles'),
  sessions: () => request.get('/admin/sessions'),
  revokeSession: data => request.delete('/admin/sessions', { data })
}

export const categoryApi = {
  tree: (channelKey, onlyEnabled = true) => request.get('/categories/tree', { params: { channelKey, onlyEnabled } }),
  get: id => request.get(`/categories/${id}`),
  create: data => request.post('/categories', data),
  update: data => request.put('/categories', data),
  delete: id => request.delete(`/categories/${id}`),
  move: (id, parentId) => request.put(`/categories/${id}/move`, { parentId })
}

export const articleApi = {
  page: params => request.get('/articles', { params }),
  get: id => request.get(`/articles/${id}`),
  create: data => request.post('/articles', data),
  update: data => request.put('/articles', data),
  changeStatus: (id, status) => request.put(`/articles/${id}/status`, { status }),
  delete: id => request.delete(`/articles/${id}`),
  batchCategory: data => request.put('/articles/batch/category/update', data),
  batchStatus: data => request.put('/articles/batch/status/update', data),
  batchDelete: data => request.delete('/articles/batch/delete/all', { data }),
  importFile: (file, params) => {
    const form = new FormData()
    form.append('file', file)
    Object.keys(params || {}).forEach(k => {
      if (params[k] !== undefined && params[k] !== null && params[k] !== '') form.append(k, String(params[k]))
    })
    return request.post('/articles/import', form, { headers: { 'Content-Type': 'multipart/form-data' }, timeout: 180000 })
  }
}

export const accessApi = {
  landing: data => request.post('/access/landing', data),
  visibleCategories: (account, channelKey) => request.get('/access/visible-categories', { params: { account, channelKey } }),
  visibleModules: account => request.get('/access/modules', { params: { account } }),
  granted: account => request.get('/access/granted', { params: { account } }),
  users: () => request.get('/access/users'),
  setEnabled: (id, enabled) => request.put(`/access/users/${id}/enabled`, { enabled }),
  setTenant: (id, tenantId) => request.put(`/access/users/${id}/tenant`, { tenantId }),
  moduleCodes: () => request.get('/access/module-codes'),
  grant: data => request.post('/access/grant', data),
  revoke: data => request.post('/access/revoke', data)
}

export const searchApi = {
  search: params => request.get('/search', { params })
}

export const fileApi = {
  upload: file => {
    const form = new FormData()
    form.append('file', file)
    return request.post('/files/upload', form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  list: () => request.get('/files'),
  remove: url => request.delete('/files', { params: { url } })
}

export const securityApi = {
  getSettings: () => request.get('/security/settings'),
  saveSettings: data => request.put('/security/settings', data),
  displayMode: () => request.get('/security/settings/display'),
  logs: params => request.get('/security/logs', { params })
}

export const aiApi = {
  getConfig: () => request.get('/ai/config'),
  saveConfig: data => request.put('/ai/config', data),
  publicInfo: () => request.get('/ai/public'),
  mcpStatus: () => request.get('/ai/mcp/status'),
  mcpPresets: () => request.get('/ai/mcp/presets'),
  mcpReconnect: () => request.post('/ai/mcp/reconnect', null)
}

export const agentApi = {
  tools: () => request.get('/ai/tools'),
  runs: (sessionId, limit = 20) => request.get('/ai/runs', { params: { sessionId, limit } }),
  runDetail: runId => request.get('/ai/runs/' + encodeURIComponent(runId))
}

export const ragApi = {
  getConfig: () => request.get('/rag/config'),
  saveConfig: data => request.put('/rag/config', data)
}

export const tenantApi = {
  list: () => request.get('/tenants'),
  create: data => request.post('/tenants', data),
  update: (id, data) => request.put(`/tenants/${id}`, data),
  remove: id => request.delete(`/tenants/${id}`)
}

export const knowledgeBaseApi = {
  list: tenantId => request.get('/knowledge-bases', { params: { tenantId } }),
  get: id => request.get(`/knowledge-bases/${id}`),
  create: data => request.post('/knowledge-bases', data),
  update: (id, data) => request.put(`/knowledge-bases/${id}`, data),
  remove: id => request.delete(`/knowledge-bases/${id}`)
}

export const usageApi = {
  stats: () => request.get('/admin/usage/stats'),
  balance: () => request.get('/admin/usage/balance')
}

export const knowledgeApi = {
  list: params => request.get('/knowledge', { params }),
  setTenant: (id, tenantId) => request.put(`/knowledge/${id}/tenant`, { tenantId }),
  get: id => request.get(`/knowledge/${id}`),
  upload: file => {
    const form = new FormData()
    form.append('file', file)
    return request.post('/knowledge/upload', form, { headers: { 'Content-Type': 'multipart/form-data' }, timeout: 120000 })
  },
  content: id => request.get(`/knowledge/${id}/content`),
  updateContent: (id, content) => request.put(`/knowledge/${id}/content`, { content }, { timeout: 120000 }),
  faqs: id => request.get(`/knowledge/${id}/faqs`),
  chunks: id => request.get(`/knowledge/${id}/chunks`),
  saveFaq: (id, faq) => request.post(`/knowledge/${id}/faqs`, faq),
  deleteFaq: faqId => request.delete(`/knowledge/faqs/${faqId}`),
  enrich: id => request.post(`/knowledge/${id}/enrich`, {}),
  reindex: id => request.post(`/knowledge/${id}/reindex`, {}, { timeout: 120000 }),
  search: (q, sessionId) => request.get('/knowledge/search', { params: { q, sessionId } }),
  previewUrl: id => `/api/files/preview/doc/${id}`,
  remove: id => request.delete('/knowledge', { params: { id } })
}

export const chatFileApi = {
  upload: (files, sessionId) => {
    const form = new FormData()
    files.forEach(f => form.append('files', f))
    form.append('sessionId', sessionId)
    return request.post('/chat/files/upload', form, { headers: { 'Content-Type': 'multipart/form-data' }, timeout: 120000 })
  },
  list: sessionId => request.get('/chat/files', { params: { sessionId } }),
  remove: (id, sessionId) => request.delete('/chat/files', { params: { id, sessionId } })
}

export const chatSessionApi = {
  list: () => request.get('/chat/sessions'),
  save: session => request.put('/chat/sessions', session),
  rename: (id, title) => request.put(`/chat/sessions/${encodeURIComponent(id)}/rename`, { title }),
  remove: id => request.delete(`/chat/sessions/${encodeURIComponent(id)}`),
  trim: keep => request.post('/chat/sessions/trim', { keep })
}

export const feedbackApi = {
  submit: data => request.post('/feedback', data),
  list: status => request.get('/feedback/list', { params: { status } }),
  reject: id => request.post(`/feedback/${id}/reject`, {}),
  approveDoc: id => request.post(`/feedback/${id}/approve-doc`, {}),
  approveFaq: id => request.post(`/feedback/${id}/approve-faq`, {})
}

export const approvalApi = {
  pending: runId => request.get('/ai/file-approvals/pending', { params: { runId } }),
  byRun: runId => request.get(`/ai/file-approvals/run/${encodeURIComponent(runId)}`),
  approve: (id, operator = 'admin') => request.post(`/ai/file-approvals/${encodeURIComponent(id)}/approve`, null, { params: { operator } }),
  reject: (id, reason = '', operator = 'admin') => request.post(`/ai/file-approvals/${encodeURIComponent(id)}/reject`, null, { params: { operator, reason } })
}

export async function fetchPreviewBlob(path, params = {}) {
  const res = await request.get(path, { responseType: 'blob', params })
  if (res && res.type && res.type.indexOf('application/json') >= 0) {
    const msg = await new Blob([res]).text()
    let code = 401
    try { code = JSON.parse(msg).code || 401 } catch (e) { code = 401 }
    if (code === 401) {
      clearToken()
      if (window.location.pathname !== '/login') window.location.href = '/login'
    }
    throw new Error(String(code))
  }
  const blob = res instanceof Blob ? res : new Blob([res])
  return URL.createObjectURL(blob)
}

export function revokePreviewBlob(url) {
  if (url && typeof url === 'string' && url.startsWith('blob:')) {
    URL.revokeObjectURL(url)
  }
}

export default request
