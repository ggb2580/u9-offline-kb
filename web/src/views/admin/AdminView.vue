<script setup>
import { ref, computed } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { useRouter, useRoute } from 'vue-router'

const router = useRouter()
const route = useRoute()
const navCollapsed = ref(false)
const expanded = ref({ 0: true, 1: true, 2: true, 3: true })
const toast = ref(null)

const topNav = [
  { key: 'article', label: '内容管理', path: '/admin/articles' },
  { key: 'category', label: '栏目管理', path: '/admin/categories' },
  { key: 'media', label: '资源管理', path: '/admin/files?type=image' },
  { key: 'system', label: '系统管理', path: '/admin/users' }
]

const menus = [
  { name: '内容管理', children: [
    { name: '文章列表', path: '/admin/articles' },
    { name: '新增文章', path: '/admin/articles/new' },
    { name: '文件导入', path: '/admin/articles/import' },
    { name: '待审核', path: '/admin/articles', query: { status: 'PENDING' } }
  ] },
  { name: '栏目管理', children: [{ name: '栏目维护', path: '/admin/categories' }] },
  { name: '资源管理', children: [
    { name: '图片管理', path: '/admin/files', query: { type: 'image' } },
    { name: '附件管理', path: '/admin/files', query: { type: 'attachment' } }
  ] },
  { name: '系统管理', children: [
    { name: '用户管理', path: '/admin/users' },
    { name: '权限授权', path: '/admin/grants' },
    { name: '安全配置', path: '/admin/security' },
    { name: '知识文档', path: '/admin/knowledge' },
    { name: '反馈审核', path: '/admin/feedback' },
    { name: 'AI配置', path: '/admin/ai' },
    { name: 'RAG配置', path: '/admin/rag' },
    { name: '组件设计', path: '/ui-design.html', external: true },
    { name: '操作日志', path: '/admin/logs' }
  ] }
]

const currentTop = computed(() => {
  if (route.path.startsWith('/admin/article')) return 'article'
  if (route.path.startsWith('/admin/categor')) return 'category'
  if (route.path.startsWith('/admin/files')) return 'media'
  return 'system'
})

const currentPage = computed(() => {
  if (route.path === '/admin/articles/new') return '内容管理 / 新增文章'
  if (route.path === '/admin/articles/import') return '内容管理 / 文件导入'
  if (/^\/admin\/articles\/\d+\/edit$/.test(route.path)) return '内容管理 / 编辑文章'
  if (route.path === '/admin/files') {
    return route.query.type === 'attachment' ? '资源管理 / 附件管理' : '资源管理 / 图片管理'
  }
  if (route.path === '/admin/security') return '系统管理 / 安全配置'
  if (route.path === '/admin/knowledge') return '系统管理 / 知识文档'
  if (route.path === '/admin/feedback') return '系统管理 / 反馈审核'
  if (route.path === '/admin/ai') return '系统管理 / AI配置'
  if (route.path === '/admin/rag') return '系统管理 / RAG配置'
  for (const g of menus) {
    for (const item of g.children) {
      if (isActive(item)) return `${g.name} / ${item.name}`
    }
  }
  if (route.path.startsWith('/admin/articles')) return '内容管理 / 文章列表'
  return '内容管理'
})

function showToast(msg) {
  toast.value = msg
  scheduleToast(() => { toast.value = null })
}

function isActive(item) {
  if (item.name === '待审核') return route.path === '/admin/articles' && route.query.status === 'PENDING'
  if (item.path === '/admin/articles') return route.path === '/admin/articles' && !route.query.status
  if (item.query) return route.path === item.path && Object.keys(item.query).every(k => route.query[k] === item.query[k])
  return route.path === item.path && !route.query.type
}

function go(item) {
  if (item.external) {
    window.open(item.path, '_blank')
    return
  }
  router.push({ path: item.path, query: item.query || {} })
}

function toggle(i) {
  expanded.value[i] = !expanded.value[i]
}

function goFront() {
  router.push('/')
}
</script>

<template>
  <div id="app">
    <div id="topbar">
      <span class="brand">知识库管理后台</span>
      <a v-for="n in topNav" :key="n.key" class="navlink" :class="{ on: currentTop === n.key }" @click="router.push(n.path)">{{ n.label }}</a>
      <div id="topRight">
        <span>管理员</span>
        <a @click="goFront">返回前台</a>
      </div>
    </div>

    <div id="main">
      <div id="leftPanel" class="panel" :style="navCollapsed ? { display: 'none' } : {}">
        <div class="phead">后台菜单<span class="collapse" @click="navCollapsed = true">«</span></div>
        <div class="pbody">
          <div v-for="(g, i) in menus" :key="g.name">
            <div class="row" @click="toggle(i)">
              <span class="tw">{{ expanded[i] !== false ? '−' : '+' }}</span>
              <span class="ico folder"></span>
              <span>{{ g.name }}</span>
            </div>
            <div v-if="expanded[i] !== false" class="children">
              <div v-for="item in g.children" :key="item.name" class="row" :class="{ active: isActive(item) }" @click="go(item)">
                <span class="tw empty"></span>
                <span class="ico doc"></span>
                <span>{{ item.name }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div id="rightPanel" class="panel admin-scroll">
        <router-view />
      </div>
    </div>

    <div id="status">
      <span v-if="navCollapsed" style="cursor:pointer;color:#000099" @click="navCollapsed = false">» 展开后台菜单</span>
      <template v-else>知识库管理后台 · 当前位置：{{ currentPage }}</template>
    </div>
    <div id="toast" :class="{ show: !!toast }">{{ toast }}</div>
  </div>
</template>
