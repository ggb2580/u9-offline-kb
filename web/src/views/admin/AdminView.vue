<script setup>
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'

const router = useRouter()
const route = useRoute()
const navCollapsed = ref(false)

const menus = [
  { path: '/admin/articles', label: '文章管理', icon: 'doc' },
  { path: '/admin/categories', label: '栏目管理', icon: 'folder' },
  { path: '/admin/grants', label: '权限授权', icon: 'key' },
  { path: '/admin/users', label: '用户管理', icon: 'user' },
  { path: '/admin/files', label: '图片管理', icon: 'img' }
]

function isActive(path) {
  if (path === '/admin/articles') return route.path.startsWith('/admin/article')
  return route.path === path
}

function goFront() {
  window.location.href = '/'
}
</script>

<template>
  <div class="km-admin">
    <div class="km-topbar">
      <div class="brand"><span class="logo">U9</span> 知识库管理后台</div>
      <div class="spacer"></div>
      <div class="user-info">
        <span>管理员</span>
        <button class="btn-link" @click="goFront">返回前台</button>
      </div>
    </div>

    <div class="admin-layout">
      <div class="admin-nav" :style="navCollapsed ? { width: '36px' } : {}">
        <div class="admin-nav-head">
          <template v-if="!navCollapsed"><span>功能菜单</span></template>
          <button class="tool" @click="navCollapsed = !navCollapsed">{{ navCollapsed ? '»' : '«' }}</button>
        </div>
        <div class="admin-nav-body" v-show="!navCollapsed">
          <div
            v-for="m in menus"
            :key="m.path"
            class="admin-nav-item"
            :class="{ active: isActive(m.path) }"
            @click="router.push(m.path)"
          >
            <span class="nav-ico">{{ m.icon === 'folder' ? '📁' : m.icon === 'doc' ? '📄' : m.icon === 'key' ? '🔑' : m.icon === 'user' ? '👤' : '🖼' }}</span>
            <span>{{ m.label }}</span>
          </div>
        </div>
      </div>

      <div class="admin-main">
        <router-view />
      </div>
    </div>
  </div>
</template>
