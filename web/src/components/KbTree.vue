<script setup>
import { ref, onBeforeUnmount } from 'vue'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null },
  selectableFolder: { type: Boolean, default: false }
})

const emit = defineEmits(['select'])
const expanded = ref({})
const hoverTimers = {}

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

function toggle(node) {
  expanded.value[node.id] = !isOpen(node)
}

function onHover(node) {
  if (!hasChildren(node) || isOpen(node)) return
  if (hoverTimers[node.id]) clearTimeout(hoverTimers[node.id])
  hoverTimers[node.id] = setTimeout(() => {
    expanded.value[node.id] = true
    delete hoverTimers[node.id]
  }, 180)
}

function onLeave(node) {
  if (hoverTimers[node.id]) {
    clearTimeout(hoverTimers[node.id])
    delete hoverTimers[node.id]
  }
}

function onSelect(node) {
  if (hasChildren(node) && !props.selectableFolder) {
    toggle(node)
    return
  }
  emit('select', node)
}

onBeforeUnmount(() => {
  Object.keys(hoverTimers).forEach(k => clearTimeout(hoverTimers[k]))
})
</script>

<template>
  <template v-for="node in nodes" :key="node.id">
    <div
      class="row"
      :class="{ active: activeId === node.id }"
      @mouseenter="onHover(node)"
      @mouseleave="onLeave(node)"
      @click="onSelect(node)"
    >
      <span class="tw" :class="{ empty: !hasChildren(node) }">{{ hasChildren(node) ? (isOpen(node) ? '−' : '+') : '' }}</span>
      <span class="ico" :class="hasChildren(node) ? 'folder' : 'doc'"></span>
      <span>{{ node.name }}</span>
    </div>
    <div v-if="hasChildren(node) && isOpen(node)" class="children">
      <KbTree
        :nodes="node.children"
        :active-id="activeId"
        :selectable-folder="selectableFolder"
        @select="emit('select', $event)"
      />
    </div>
  </template>
</template>
