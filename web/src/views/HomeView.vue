<script setup>
import { ref, computed, onMounted, watch, nextTick } from 'vue'
import { scheduleToast } from '../utils/toast'
import { useRoute, useRouter } from 'vue-router'
import KbTree from '../components/KbTree.vue'
import SkeletonList from '../components/SkeletonList.vue'
import { CHANNELS, useKbStore } from '../stores/kb'
import { categoryApi, articleApi, accessApi, searchApi, securityApi } from '../api'

const route = useRoute()
const router = useRouter()
const store = useKbStore()

const loading = ref(true)
const booting = ref(true)
const menuTree = ref([])
const activeCategory = ref(null)
const articles = ref([])
const keyword = ref('')
const searched = ref(false)
const searching = ref(false)
const toast = ref(null)
const channelOpen = ref(false)
const westCollapsed = ref(false)
const centerClosed = ref(false)
const mainClosed = ref(false)
const pendingNavTarget = ref(null)
const articleViewMode = ref('SINGLE')
const activeArticleId = ref(null)
const contentScroll = ref(null)
const showBackTop = ref(false)
const articleOutline = ref([])
const outlineOpen = ref(true)
const outlineHover = ref(false)
const outlineVisible = computed(() => articleOutline.value.length > 0)

const MID_MIN = 200
const MID_MAX = 520
const midWidth = ref(Math.min(MID_MAX, Math.max(MID_MIN, Number(localStorage.getItem('kb_dir_width')) || 248)))
const midResizing = ref(false)
const midPanelStyle = computed(() => {
  const s = {}
  if (!centerClosed.value) { s.width = midWidth.value + 'px'; s.minWidth = midWidth.value + 'px' }
  if (westCollapsed.value) s.marginLeft = '0'
  return s
})

function onMidResizeStart(e) {
  const startX = e.clientX
  const startW = midWidth.value
  midResizing.value = true
  document.body.style.userSelect = 'none'
  document.body.style.cursor = 'col-resize'
  function move(ev) {
    midWidth.value = Math.max(MID_MIN, Math.min(MID_MAX, startW + ev.clientX - startX))
  }
  function up() {
    midResizing.value = false
    document.body.style.userSelect = ''
    document.body.style.cursor = ''
    localStorage.setItem('kb_dir_width', String(midWidth.value))
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

const navLinks = [
  { label: '基本操作', keyword: '用户操作' },
  { label: '常见问题', keyword: '常见问题' },
  { label: '报错操作', keyword: '' },
  { label: '意见反馈', keyword: '' },
  { label: '站点导航', keyword: '站点导航' },
  { label: '帮助', keyword: '' }
]

async function applyNav(nav) {
  centerClosed.value = false
  mainClosed.value = false
  activeCategory.value = null
  keyword.value = nav.keyword || ''
  if (keyword.value) {
    await doSearch()
    if (!articles.value.length) {
      keyword.value = ''
      await loadArticles()
    }
  } else {
    await loadArticles()
  }
}

async function onNavClick(nav) {
  if (store.channelKey !== 'U9') {
    pendingNavTarget.value = nav
    store.channelKey = 'U9'
    return
  }
  await applyNav(nav)
}

const channelLabel = computed(() => CHANNELS.find(c => c.key === store.channelKey)?.label || store.channelKey)

const categoryPath = computed(() => {
  const map = {}
  function walk(nodes, parent) {
    for (const n of nodes) {
      map[n.id] = parent ? `${parent} > ${n.name}` : n.name
      if (n.children) walk(n.children, map[n.id])
    }
  }
  walk(menuTree.value, '')
  return map
})

const categoryName = computed(() => {
  const map = {}
  function walk(nodes) {
    for (const n of nodes) {
      map[n.id] = n.name
      if (n.children) walk(n.children)
    }
  }
  walk(menuTree.value)
  return map
})

const activeArticle = computed(() => articles.value.find(a => a.id === activeArticleId.value) || null)
const activeIndex = computed(() => articles.value.findIndex(a => a.id === activeArticleId.value))
const treeActiveId = computed(() => activeCategory.value?.id ?? activeArticle.value?.categoryId ?? null)

const dirGroups = computed(() => {
  const groups = {}
  const order = []
  for (const a of articles.value) {
    const parts = String(a.keywords || '').split('>').map(s => s.trim()).filter(Boolean)
    let name
    if (parts.length >= 2) {
      name = parts[parts.length - 2]
    } else {
      name = categoryName.value[a.categoryId] || '未分类'
    }
    if (!groups[name]) { groups[name] = []; order.push(name) }
    groups[name].push(a)
  }
  return order.map(name => ({ name, articles: groups[name] }))
})

const collapsedGroups = ref({})
function toggleDirGroup(name) {
  collapsedGroups.value[name] = !collapsedGroups.value[name]
}
function dirGroupCount(g) { return g.articles.length }

const activeParentName = computed(() => {
  if (!activeCategory.value) return ''
  const path = categoryPath.value[activeCategory.value.id] || ''
  const parts = path.split(' > ')
  return parts.length > 1 ? parts[parts.length - 2] : parts[0]
})

function formatDate(v) {
  if (!v) return ''
  return String(v).replace('T', ' ').slice(0, 19)
}

function highlight(text) {
  const s = text == null ? '' : String(text)
  if (!searched.value || !keyword.value.trim()) return s
  const k = keyword.value.trim().replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return s.replace(new RegExp(`(${k})`, 'gi'), '<mark>$1</mark>')
}

function showToast(msg) {
  toast.value = msg
  scheduleToast(() => { toast.value = null })
}

function flatten(nodes, out = []) {
  for (const n of nodes) {
    out.push(n)
    if (n.children) flatten(n.children, out)
  }
  return out
}

async function loadTree() {
  loading.value = true
  try {
    if (store.account) {
      menuTree.value = await accessApi.visibleCategories(store.account, store.channelKey)
    } else {
      menuTree.value = await categoryApi.tree(store.channelKey, true)
    }
    if (activeCategory.value && !flatten(menuTree.value).some(n => n.id === activeCategory.value.id)) {
      activeCategory.value = null
    }
  } catch (e) {
    showToast(e.message)
    menuTree.value = []
  } finally {
    loading.value = false
  }
}

async function loadArticles() {
  const params = { current: 1, size: 100, channelKey: store.channelKey, status: 'PUBLISHED' }
  if (activeCategory.value) params.categoryId = activeCategory.value.id
  try {
    const res = await articleApi.page(params)
    articles.value = res.records
    activeArticleId.value = null
    searched.value = false
    articleOutline.value = []
  } catch (e) {
    showToast(e.message)
    articles.value = []
  }
}

function onSelectCategory(node) {
  if (hasChildren(node)) return
  activeCategory.value = node
  keyword.value = ''
  loadArticles()
}

function onSelectAll() {
  activeCategory.value = null
  keyword.value = ''
  searched.value = false
  loadArticles()
}

function openArticle(id) {
  activeArticleId.value = id
  nextTick(() => scrollToArticle(id))
  buildOutline()
}

function backToList() {
  activeArticleId.value = null
  articleOutline.value = []
}

function stepArticle(delta) {
  const idx = activeIndex.value
  const next = articles.value[idx + delta]
  if (next) openArticle(next.id)
}

function hasChildren(node) {
  return node.children && node.children.length > 0
}

function selectChannel(key) {
  store.channelKey = key
  channelOpen.value = false
  keyword.value = ''
}

async function doSearch() {
  if (!keyword.value.trim()) {
    searched.value = false
    await loadArticles()
    return
  }
  searching.value = true
  try {
    const params = { keyword: keyword.value.trim(), channelKey: store.channelKey, current: 1, size: 100 }
    if (store.account) params.account = store.account
    const res = await searchApi.search(params)
    articles.value = res.records
    activeArticleId.value = null
    searched.value = true
  } catch (e) {
    showToast(e.message)
  } finally {
    searching.value = false
  }
}

function scrollContentTop() {
  const box = contentScroll.value
  if (box) box.scrollTo({ top: 0, behavior: 'smooth' })
}

function onContentScroll() {
  const box = contentScroll.value
  showBackTop.value = !!box && box.scrollTop > 300
}

function buildOutline() {
  articleOutline.value = []
  nextTick(() => {
    const box = contentScroll.value
    if (!box) return
    const host = box.querySelector('.article-nav')?.parentElement || box
    const heads = [...host.querySelectorAll('.content h1, .content h2, .content h3, .content h4, .content h5, .content h6')]
    articleOutline.value = heads.map((h, i) => {
      const id = 'outline-h-' + i
      h.id = id
      return { id, level: Number(h.tagName.slice(1)), text: (h.textContent || '').trim() || '无标题' }
    })
  })
}

function jumpToHeading(id) {
  const box = contentScroll.value
  const node = box && box.querySelector('#' + id)
  if (box && node) {
    const top = node.offsetTop - box.offsetTop - 12
    box.scrollTo({ top, behavior: 'smooth' })
  }
}

function toggleOutline() {
  outlineOpen.value = !outlineOpen.value
  outlineHover.value = false
}

function scrollToArticle(id) {
  scrollContentTop()
  const node = document.getElementById('a_' + id)
  if (node) {
    node.style.background = '#fff6c8'
    setTimeout(() => { node.style.background = '' }, 1400)
  }
}

function goAdmin() {
  window.location.href = '/admin'
}

function goAi() {
  router.push('/ai')
}

async function loadViewMode() {
  try {
    const data = await securityApi.displayMode()
    articleViewMode.value = data && data.articleViewMode === 'LIST' ? 'LIST' : 'SINGLE'
  } catch (e) {
    articleViewMode.value = 'SINGLE'
  }
}

onMounted(async () => {
  try {
    await loadViewMode()
    const q = route.query
    if (q.account) {
      try {
        const result = await accessApi.landing({
          account: q.account,
          name: q.name,
          modules: q.modules ? String(q.modules).split(',') : [],
          moduleNames: q.moduleNames ? String(q.moduleNames).split(',') : [],
          timestamp: q.timestamp,
          sign: q.sign
        })
        store.applyLanding(result)
        if (q.channelKey) store.channelKey = q.channelKey
      } catch (e) {
        showToast('U9 跳转参数处理失败：' + e.message)
      }
    }
    await loadTree()
    await loadArticles()
    if (q.article) {
      const aid = Number(q.article)
      if (aid && articles.value.some(a => a.id === aid)) openArticle(aid)
    }
  } finally {
    booting.value = false
  }
})

watch(() => store.channelKey, async () => {
  activeCategory.value = null
  await loadTree()
  await loadArticles()
  if (pendingNavTarget.value) {
    const nav = pendingNavTarget.value
    pendingNavTarget.value = null
    await applyNav(nav)
  }
})
</script>

<template>
  <div id="app">
    <div id="topbar">
      <a v-for="n in navLinks" :key="n.label" class="navlink" @click="onNavClick(n)">{{ n.label }}</a>
      <span class="navsep"></span>
      <div id="searchWrap">
        <input id="searchInput" v-model="keyword" placeholder="输入关键字" @keyup.enter="doSearch">
        <button id="searchBtn" @click="doSearch"><span class="mag"></span></button>
      </div>
      <div id="channelWrap">
        <button id="channelBtn" @click.stop="channelOpen = !channelOpen">{{ channelLabel }}</button>
        <div id="channelMenu" :class="{ show: channelOpen }" @click.stop>
          <div v-for="c in CHANNELS" :key="c.key" @click="selectChannel(c.key)">{{ c.label }}</div>
        </div>
      </div>
      <div id="topRight">
        <button class="ai-entry" @click="goAi"><span class="ai-spark"></span>AI助手</button>
        <a @click="showToast(store.account ? '当前用户：' + (store.userName || store.account) : '当前为游客视图')">{{ store.account ? (store.userName || store.account) : '游客' }}</a>
        <a @click="goAdmin">{{ store.account ? '后台管理' : '登录' }}</a>
      </div>
    </div>

    <div id="main" @click="channelOpen = false">
      <div id="leftPanel" class="panel" :style="westCollapsed ? { display: 'none' } : {}">
        <div class="phead">菜单列表<span class="collapse" @click="westCollapsed = true">«</span></div>
        <div class="pbody">
          <SkeletonList v-if="booting" :rows="8" />
          <template v-else>
            <div class="row" :class="{ active: !activeCategory }" style="cursor:pointer" @click="onSelectAll">
              <span class="tw empty"></span><span class="ico folder"></span><span>全部文章</span>
            </div>
            <KbTree :nodes="menuTree" :active-id="treeActiveId" @select="onSelectCategory" />
          </template>
        </div>
      </div>

      <div id="midPanel" class="panel" :class="{ collapsed: centerClosed, resizing: midResizing }" :style="midPanelStyle">
        <div class="phead" :title="centerClosed ? '展开目录' : '收起目录'" @click="centerClosed = !centerClosed">
          <template v-if="!centerClosed"><span>目录</span><span class="collapse">«</span></template>
          <span v-else class="mid-collapsed-label">目录</span>
        </div>
        <div class="mid-resizer" v-show="!centerClosed" title="拖动调整目录宽度" @mousedown.prevent="onMidResizeStart"></div>
        <div class="pbody" v-show="!centerClosed">
          <SkeletonList v-if="booting" :rows="6" />
          <div v-else-if="!dirGroups.length" class="empty">暂无目录</div>
          <div v-for="g in dirGroups" :key="g.name" v-show="!booting" class="dir-group">
            <div class="dir-group-head" :title="g.name" @click="toggleDirGroup(g.name)">
              <span class="dir-caret" :class="{ collapsed: collapsedGroups[g.name] }">▾</span>
              <span class="ico folder"></span>
              <span class="dir-group-name">{{ g.name }}</span>
              <span class="dir-group-count">{{ g.articles.length }}</span>
            </div>
            <div class="children" v-show="!collapsedGroups[g.name]">
              <div v-for="a in g.articles" :key="a.id" class="row dir-item"
                   :class="{ active: activeArticleId === a.id }" :title="a.title" @click="openArticle(a.id)">
                <span class="ico doc"></span>
                <span class="dir-item-name" v-html="highlight(a.title)"></span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div id="rightPanel" class="panel">
        <div class="phead">
          {{ channelLabel }}：{{ activeParentName || '知识库' }}：{{ activeCategory?.name || '' }}<span class="x" @click="mainClosed = true">×</span>
        </div>
        <div class="pbody" v-show="!mainClosed" ref="contentScroll" @scroll.passive="onContentScroll">
          <div id="crumb">
            当前频道：<b>{{ channelLabel }}</b>　栏目：<b>{{ activeCategory?.name || '全部' }}</b><span v-if="!booting">　文章 {{ articles.length }} / {{ articles.length }} 篇</span><span v-if="searched">　搜索：<b>{{ keyword }}</b></span>
          </div>
          <div id="contentArea">
            <SkeletonList v-if="booting" :rows="7" />
            <div v-else-if="searching" class="empty">搜索中...</div>
            <div v-else-if="!articles.length" class="empty">没有找到匹配的文章</div>
            <template v-else-if="articleViewMode === 'SINGLE'">
              <template v-if="activeArticle">
                <div class="article-nav">
                  <a class="nav-btn" @click="backToList">« 返回列表</a>
                  <a class="nav-btn" :class="{ disabled: activeIndex <= 0 }" @click="stepArticle(-1)">‹ 上一篇</a>
                  <span class="nav-pos">{{ activeIndex + 1 }} / {{ articles.length }}</span>
                  <a class="nav-btn" :class="{ disabled: activeIndex >= articles.length - 1 }" @click="stepArticle(1)">下一篇 ›</a>
                </div>
                <div class="help">
                  <div :id="'a_' + activeArticle.id">
                    <div class="Title" v-html="highlight(activeArticle.title)"></div>
                    <div class="Desc"><span v-html="highlight(activeArticle.keywords || '')"></span> : <a :href="activeArticle.sourceUrl" target="_blank" v-html="highlight((activeArticle.sourceUrl || '').split('/').pop())"></a><br><span v-html="highlight(activeArticle.summary || '')"></span></div>
                    <div class="content" v-html="highlight(activeArticle.content || '')"></div>
                  </div>
                </div>
              </template>
              <div v-else class="article-list">
                <div v-for="a in articles" :key="a.id" class="article-list-item" @click="openArticle(a.id)">
                  <div class="Title" v-html="highlight(a.title)"></div>
                  <div class="Desc"><span v-html="highlight(a.summary || '')"></span></div>
                </div>
              </div>
            </template>
            <div v-else class="help">
              <div v-for="a in articles" :id="'a_' + a.id" :key="a.id">
                <div class="Title" v-html="highlight(a.title)"></div>
                <div class="Desc"><span v-html="highlight(a.keywords || '')"></span> : <a :href="a.sourceUrl" target="_blank" v-html="highlight((a.sourceUrl || '').split('/').pop())"></a><br><span v-html="highlight(a.summary || '')"></span></div>
                <div class="content" v-html="highlight(a.content || '')"></div>
              </div>
            </div>
          </div>
          <button v-if="showBackTop" class="kb-backtop" title="回到顶部" @click="scrollContentTop">
            <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 19V5M5 12l7-7 7 7"/></svg>
            <span>顶部</span>
          </button>
          <div v-if="outlineVisible && activeArticle && articleViewMode === 'SINGLE'"
               class="kb-outline" :class="{ closed: !outlineOpen, peek: !outlineOpen && outlineHover }"
               @mouseenter="outlineHover = true" @mouseleave="outlineHover = false">
            <div class="kb-outline-head">
              <span>目录</span>
              <button class="kb-outline-eye" :title="outlineOpen ? '关闭目录' : '显示目录'" @click="toggleOutline">
                <svg v-if="outlineOpen" viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/><path d="M3 3l18 18"/></svg>
                <svg v-else viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
              </button>
            </div>
            <div class="kb-outline-list">
              <button v-for="h in articleOutline" :key="h.id" class="kb-outline-item" :class="'lvl-' + Math.min(h.level, 4)" :title="h.text" @click="jumpToHeading(h.id)">{{ h.text }}</button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div id="status">
      <span v-if="westCollapsed" style="cursor:pointer;color:#000099" @click="westCollapsed = false">» 展开菜单</span>
      <span v-if="centerClosed" style="cursor:pointer;color:#000099;margin-left:8px" @click="centerClosed = false">» 展开目录</span>
      <span v-if="mainClosed" style="cursor:pointer;color:#000099;margin-left:8px" @click="mainClosed = false">» 展开文章</span>
      <template v-if="!westCollapsed && !centerClosed && !mainClosed">知识库 · 界面依据原站还原 · 当前频道 {{ channelLabel }}<span v-if="!booting"> · 文章 {{ articles.length }} 篇</span></template>
    </div>
    <div id="toast" :class="{ show: !!toast }">{{ toast }}</div>
  </div>
</template>
