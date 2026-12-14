<template>
  <div class="sk-list" aria-hidden="true">
    <div class="sk-line" v-for="i in rows" :key="i" :style="{ width: widths[(i - 1) % widths.length] + '%' }"></div>
  </div>
</template>

<script setup>
defineProps({
  rows: { type: Number, default: 5 },
  widths: { type: Array, default: () => [88, 72, 94, 65, 80] }
})
</script>
