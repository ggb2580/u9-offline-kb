import { defineStore } from 'pinia'

export const CHANNELS = [
  { key: 'U9', label: 'U9' },
  { key: 'EL', label: 'elearning' },
  { key: 'Netserver', label: '企业平台' },
  { key: 'Flow', label: '公司流程' },
  { key: 'IT', label: '电脑系统及网络' },
  { key: 'APP', label: '手机应用' }
]

export const useKbStore = defineStore('kb', {
  state: () => ({
    channelKey: 'U9',
    account: '',
    userName: '',
    visibleModules: [],
    visibleCategories: [],
    isAdmin: false
  }),
  actions: {
    applyLanding(result) {
      this.account = result.account || ''
      this.userName = result.name || ''
      this.visibleModules = result.visibleModules || []
      this.visibleCategories = result.visibleCategories || []
    },
    reset() {
      this.account = ''
      this.userName = ''
      this.visibleModules = []
      this.visibleCategories = []
    }
  }
})
