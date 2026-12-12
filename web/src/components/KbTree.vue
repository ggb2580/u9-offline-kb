<script setup>
import { ref } from 'vue'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null },
  selectableFolder: { type: Boolean, default: false }
})

const emit = defineEmits(['select'])
const expanded = ref({})

function toggle(node) {
  expanded.value[node.id] = !expanded.value[node.id]
}

function isOpen(node) {
  return expanded.value[node.id] !== false
}

function hasChildren(node) {
  return node.children && node.children.length > 0
}

function onSelect(node) {
  if (hasChildren(node) && !props.selectableFolder) {
    toggle(node)
    return
  }
  emit('select', node)
}
</script>

<template>
  <template v-for="node in nodes" :key="node.id">
    <div class="row" :class="{ active: activeId === node.id }" @click="onSelect(node)">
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
