<script setup>
import { ref, computed, watch, onMounted } from 'vue'

const props = defineProps({
  current: { type: Number, default: 1 },
  total: { type: Number, default: 0 },
  pageSize: { type: Number, default: 15 },
  pageSizeOptions: { type: Array, default: () => [10, 15, 30, 50] },
  storageKey: { type: String, default: '' }
})
const emit = defineEmits(['update:current', 'update:pageSize', 'change'])

const jump = ref(null)
const totalPages = computed(() => Math.max(1, Math.ceil(props.total / props.pageSize)))
const pageSizeModel = computed({
  get: () => props.pageSize,
  set: v => emit('update:pageSize', v)
})

const pageKey = () => props.storageKey ? 'kb_page_' + props.storageKey : ''

function storage() {
  try { return window.localStorage } catch (e) { return null }
}

onMounted(() => {
  const store = storage()
  const key = pageKey()
  if (!store || !key) return
  const saved = Number(store.getItem(key))
  if (Number.isInteger(saved) && saved >= 1 && saved !== props.current) {
    emit('update:current', saved)
    emit('change', saved)
  }
})

watch(() => props.total, () => {
  if (props.current > totalPages.value) {
    remember(totalPages.value)
    emit('update:current', totalPages.value)
  }
})

function remember(v) {
  const store = storage()
  const key = pageKey()
  if (store && key) store.setItem(key, String(v))
}

function apply(target) {
  remember(target)
  emit('update:current', target)
  emit('change', target)
}

function go(p) {
  const target = Math.min(totalPages.value, Math.max(1, p))
  if (target === props.current) return
  apply(target)
}

function changeSize() {
  apply(1)
}

function gotoJump() {
  const p = Number(jump.value)
  if (!Number.isInteger(p) || p < 1 || p > totalPages.value) return
  go(p)
  jump.value = null
}
</script>

<template>
  <div class="pager">
    <span class="pager-total">共 <b>{{ total }}</b> 条 · 第 <b>{{ current }}</b> / {{ totalPages }} 页</span>
    <select v-model.number="pageSizeModel" class="tb-select" @change="changeSize" title="每页条数">
      <option v-for="n in pageSizeOptions" :key="n" :value="n">{{ n }} 条/页</option>
    </select>
    <button class="km-btn" :disabled="current <= 1" @click="go(1)">首页</button>
    <button class="km-btn" :disabled="current <= 1" @click="go(current - 1)">上一页</button>
    <button class="km-btn" :disabled="current >= totalPages" @click="go(current + 1)">下一页</button>
    <button class="km-btn" :disabled="current >= totalPages" @click="go(totalPages)">末页</button>
    <span class="pager-jump">跳至
      <input type="number" v-model="jump" min="1" :max="totalPages" class="pager-input" @keyup.enter="gotoJump" placeholder="页码">
      页
    </span>
    <button class="km-btn" @click="gotoJump">跳转</button>
  </div>
</template>
