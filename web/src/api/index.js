import axios from 'axios'

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

request.interceptors.response.use(
  response => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code !== 0) {
        return Promise.reject(new Error(body.message || '请求失败'))
      }
      return body.data
    }
    return body
  },
  error => {
    const msg = error.response?.data?.message || error.message || '网络错误'
    return Promise.reject(new Error(msg))
  }
)

export const healthApi = {
  check: () => request.get('/health')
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
  delete: id => request.delete(`/articles/${id}`)
}

export const accessApi = {
  landing: data => request.post('/access/landing', data),
  visibleCategories: (account, channelKey) => request.get('/access/visible-categories', { params: { account, channelKey } }),
  visibleModules: account => request.get('/access/modules', { params: { account } }),
  granted: account => request.get('/access/granted', { params: { account } }),
  users: () => request.get('/access/users'),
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

export default request
