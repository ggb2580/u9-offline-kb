<script setup>
import { ref, onBeforeUnmount } from 'vue'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null },
  selectableFolder: { type: Boolean, default: false }
})

const emit = defineEmits(['select'])
const expanded = ref({})
const openTimers = {}
const closeTimers = {}
const OPEN_DELAY = 500
const CLOSE_DELAY = 300

function hasChildren(node) {
  return node.children && node.children.length > 0
}

function containsActive(node, activeId) {
  if (activeId == null) return false
  if (node.id === activeId) return true
  return (node.children || []).some(child => containsActive(child, activeId))
}

function isOpen(node) {
  if (expanded.value[node.id] !== undefined) return expanded.value[node.id]
  return containsActive(node, props.activeId)
}

function clearOpen(node) {
  if (openTimers[node.id]) {
    clearTimeout(openTimers[node.id])
    delete openTimers[node.id]
  }
}

function clearClose(node) {
  if (closeTimers[node.id]) {
    clearTimeout(closeTimers[node.id])
    delete closeTimers[node.id]
  }
}

function onEnter(node) {
  if (!hasChildren(node)) return
  clearClose(node)
  if (isOpen(node)) return
  clearOpen(node)
  openTimers[node.id] = setTimeout(() => {
    expanded.value[node.id] = true
    delete openTimers[node.id]
  }, OPEN_DELAY)
}

function onLeave(node) {
  clearOpen(node)
  if (!hasChildren(node) || !isOpen(node)) return
  if (containsActive(node, props.activeId)) return
  clearClose(node)
  closeTimers[node.id] = setTimeout(() => {
    expanded.value[node.id] = false
    delete closeTimers[node.id]
  }, CLOSE_DELAY)
}

function toggle(node) {
  clearOpen(node)
  clearClose(node)
  expanded.value[node.id] = !isOpen(node)
}

function onSelect(node) {
  if (hasChildren(node) && !props.selectableFolder) {
    toggle(node)
    return
  }
  emit('select', node)
}

function beforeEnter(el) {
  el.style.height = '0px'
  el.style.opacity = '0'
}

function enter(el) {
  void el.offsetHeight
  el.style.height = el.scrollHeight + 'px'
  el.style.opacity = '1'
}

function afterEnter(el) {
  el.style.height = ''
  el.style.opacity = ''
}

function beforeLeave(el) {
  el.style.height = el.scrollHeight + 'px'
  el.style.opacity = '1'
}

function leave(el) {
  void el.offsetHeight
  el.style.height = '0px'
  el.style.opacity = '0'
}

onBeforeUnmount(() => {
  Object.keys(openTimers).forEach(k => clearTimeout(openTimers[k]))
  Object.keys(closeTimers).forEach(k => clearTimeout(closeTimers[k]))
})
</script>

<template>
  <template v-for="node in nodes" :key="node.id">
    <div class="node-wrap" @mouseenter="onEnter(node)" @mouseleave="onLeave(node)">
      <div
        class="row"
        :class="{ active: activeId === node.id }"
        @click="onSelect(node)"
      >
        <span class="tw" :class="{ empty: !hasChildren(node) }">{{ hasChildren(node) ? (isOpen(node) ? '−' : '+') : '' }}</span>
        <span class="ico" :class="hasChildren(node) ? 'folder' : 'doc'"></span>
        <span>{{ node.name }}</span>
      </div>
      <Transition
        name="tree"
        @before-enter="beforeEnter"
        @enter="enter"
        @after-enter="afterEnter"
        @before-leave="beforeLeave"
        @leave="leave"
      >
        <div v-if="hasChildren(node) && isOpen(node)" class="children">
          <KbTree
            :nodes="node.children"
            :active-id="activeId"
            :selectable-folder="selectableFolder"
            @select="emit('select', $event)"
          />
        </div>
      </Transition>
    </div>
  </template>
</template>
