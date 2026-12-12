<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import KbTree from '../components/KbTree.vue'
import { CHANNELS, useKbStore } from '../stores/kb'
import { categoryApi, articleApi, accessApi, searchApi } from '../api'

const route = useRoute()
const store = useKbStore()

const loading = ref(true)
const menuTree = ref([])
const activeCategory = ref(null)
const articles = ref([])
const currentArticle = ref(null)
const keyword = ref('')
const searching = ref(false)
const toast = ref(null)
const westCollapsed = ref(false)
const centerCollapsed = ref(false)
const mainCollapsed = ref(false)

const channelLabel = computed(() => CHANNELS.find(c => c.key === store.channelKey)?.label || store.channelKey)

function formatDate(v) {
  if (!v) return ''
  return String(v).replace('T', ' ').slice(0, 19)
}

function highlight(text) {
  if (!keyword.value.trim() || !text) return text
  const k = keyword.value.trim().replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return text.replace(new RegExp(`(${k})`, 'gi'), '<span class="highlight">$1</span>')
}

function showToast(msg, type = '') {
  toast.value = { msg, type }
  setTimeout(() => { toast.value = null }, 2600)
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
    if (menuTree.value.length && !activeCategory.value) {
      activeCategory.value = flatten(menuTree.value)[0]
    }
  } catch (e) {
    showToast(e.message, 'error')
    menuTree.value = []
  } finally {
    loading.value = false
  }
}

async function loadArticles() {
  if (!activeCategory.value) {
    articles.value = []
    return
  }
  try {
    const res = await articleApi.page({ current: 1, size: 50, channelKey: store.channelKey, categoryId: activeCategory.value.id })
    articles.value = res.records
    currentArticle.value = res.records.length ? await articleApi.get(res.records[0].id) : null
  } catch (e) {
    showToast(e.message, 'error')
  }
}

function onSelectCategory(node) {
  activeCategory.value = node
  keyword.value = ''
  loadArticles()
}

async function openArticle(id) {
  try {
    currentArticle.value = await articleApi.get(id)
  } catch (e) {
    showToast(e.message, 'error')
  }
}

async function doSearch() {
  if (!keyword.value.trim()) {
    loadArticles()
    return
  }
  searching.value = true
  try {
    const params = { keyword: keyword.value.trim(), channelKey: store.channelKey, current: 1, size: 50 }
    if (store.account) params.account = store.account
    const res = await searchApi.search(params)
    articles.value = res.records
    currentArticle.value = null
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    searching.value = false
  }
}

function goAdmin() {
  window.location.href = '/admin/'
}

onMounted(async () => {
  const q = route.query
  if (q.account) {
    try {
      const result = await accessApi.landing({
        account: q.account,
        name: q.name,
        modules: q.modules ? String(q.modules).split(',') : [],
        timestamp: q.timestamp,
        sign: q.sign
      })
      store.applyLanding(result)
      if (q.channelKey) store.channelKey = q.channelKey
    } catch (e) {
      showToast('U9 跳转参数处理失败：' + e.message, 'error')
    }
  }
  await loadTree()
  if (articles.value.length === 0) await loadArticles()
})

watch(() => store.channelKey, async () => {
  activeCategory.value = null
  await loadTree()
  await loadArticles()
})
</script>

<template>
  <div class="km-home">
    <div class="km-topbar">
      <div class="brand"><span class="logo">U9</span> 知识库</div>
      <div class="channel-switch">
        <select v-model="store.channelKey">
          <option v-for="c in CHANNELS" :key="c.key" :value="c.key">{{ c.label }}</option>
        </select>
      </div>
      <div class="spacer"></div>
      <div class="user-info">
        <template v-if="store.account"><span>欢迎，{{ store.userName || store.account }}</span></template>
        <template v-else><span>游客</span></template>
        <button class="btn-link" @click="goAdmin">后台管理</button>
      </div>
    </div>

    <div class="km-subbar">
      <span class="crumb">当前位置：<b>{{ channelLabel }}</b></span>
      <span v-if="activeCategory" class="crumb"> &gt; <b>{{ activeCategory.name }}</b></span>
    </div>

    <div class="km-layout">
      <div class="km-panel km-panel-west" :style="westCollapsed ? { width: '30px' } : {}">
        <div class="km-panel-head">
          <template v-if="!westCollapsed"><span class="title">菜单列表</span></template>
          <button class="tool" @click="westCollapsed = !westCollapsed" :title="westCollapsed ? '展开' : '折叠'">{{ westCollapsed ? '»' : '«' }}</button>
        </div>
        <div class="km-panel-body" v-show="!westCollapsed">
          <div class="km-searchbar">
            <input v-model="keyword" @keyup.enter="doSearch" placeholder="输入关键字搜索">
            <button @click="doSearch">搜索</button>
          </div>
          <div v-if="loading" class="km-loading">加载中...</div>
          <KbTree v-else :nodes="menuTree" :active-id="activeCategory?.id" @select="onSelectCategory" />
        </div>
      </div>

      <div class="km-panel km-panel-center" :style="centerCollapsed ? { width: '30px' } : {}">
        <div class="km-panel-head">
          <template v-if="!centerCollapsed"><span class="title">知识库 / 目录</span></template>
          <button class="tool" @click="centerCollapsed = !centerCollapsed">×</button>
        </div>
        <div class="km-panel-body" v-show="!centerCollapsed">
          <div class="km-article-list">
            <li v-for="a in articles" :key="a.id" @click="openArticle(a.id)" style="cursor:pointer">
              <div class="a-title" v-html="highlight(a.title)"></div>
              <div class="a-meta">更新于 {{ formatDate(a.updatedAt) }}</div>
            </li>
            <li v-if="!articles.length && !loading" class="km-empty">暂无文章</li>
          </div>
        </div>
      </div>

      <div class="km-panel km-panel-main" :style="mainCollapsed ? { width: '30px' } : {}">
        <div class="km-panel-head">
          <template v-if="!mainCollapsed"><span class="title">{{ channelLabel }}：{{ activeCategory?.name || '知识库' }}</span></template>
          <button class="tool" @click="mainCollapsed = !mainCollapsed">×</button>
        </div>
        <div class="km-panel-body" v-show="!mainCollapsed">
          <div v-if="searching" class="km-loading">搜索中...</div>
          <div v-else-if="currentArticle" class="km-article-content">
            <h1>{{ currentArticle.title }}</h1>
            <div class="meta">
              路径：{{ channelLabel }} &gt; {{ activeCategory?.name || '' }}
              &nbsp;|&nbsp; 更新人：{{ currentArticle.updatedBy || 'system' }}
              &nbsp;|&nbsp; 更新于 {{ formatDate(currentArticle.updatedAt) }}
            </div>
            <div v-html="currentArticle.content"></div>
          </div>
          <div v-else class="km-empty">请选择一篇文章阅读</div>
        </div>
      </div>
    </div>

    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
