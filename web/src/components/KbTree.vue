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
  <ul class="km-tree">
    <li v-for="node in nodes" :key="node.id">
      <div class="node-row" :class="{ active: activeId === node.id }" @click="onSelect(node)">
        <span
          class="toggle"
          :class="{ leaf: !hasChildren(node) }"
          @click.stop="hasChildren(node) && toggle(node)"
        >{{ hasChildren(node) ? (isOpen(node) ? '−' : '+') : '' }}</span>
        <span class="ico" :class="hasChildren(node) ? 'ico-folder' : 'ico-doc'"></span>
        <a @click.stop="onSelect(node)">{{ node.name }}</a>
      </div>
      <KbTree
        v-if="hasChildren(node) && isOpen(node)"
        :nodes="node.children"
        :active-id="activeId"
        :selectable-folder="selectableFolder"
        @select="emit('select', $event)"
      />
    </li>
  </ul>
</template>
