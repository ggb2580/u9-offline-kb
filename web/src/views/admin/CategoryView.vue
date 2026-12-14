<script setup>
import { ref, onMounted } from 'vue'
import { scheduleToast } from '../../utils/toast'
import KbTree from '../../components/KbTree.vue'
import { CHANNELS } from '../../stores/kb'
import { categoryApi } from '../../api'

const channelKey = ref('U9')
const tree = ref([])
const selected = ref(null)
const form = ref({ id: null, parentId: 0, channelKey: 'U9', name: '', code: '', u9ModuleCode: '', sortNo: 0, enabled: true, remark: '' })
const toast = ref(null)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function loadTree() {
  try { tree.value = await categoryApi.tree(channelKey.value, false) } catch (e) { showToast(e.message, 'error') }
}

function resetForm() {
  form.value = { id: null, parentId: 0, channelKey: channelKey.value, name: '', code: '', u9ModuleCode: '', sortNo: 0, enabled: true, remark: '' }
  selected.value = null
}

function onSelect(node) {
  selected.value = node
  form.value = {
    id: node.id, parentId: node.parentId || 0, channelKey: node.channelKey,
    name: node.name, code: node.code || '', u9ModuleCode: node.u9ModuleCode || '',
    sortNo: node.sortNo || 0, enabled: node.enabled, remark: node.remark || ''
  }
}

async function save() {
  if (!form.value.name.trim()) { showToast('栏目名称不能为空', 'error'); return }
  try {
    if (form.value.id) await categoryApi.update(form.value)
    else await categoryApi.create(form.value)
    showToast('已保存', 'success')
    resetForm()
    loadTree()
  } catch (e) { showToast(e.message, 'error') }
}

async function remove() {
  if (!form.value.id) return
  if (!confirm(`确定删除栏目「${form.value.name}」？`)) return
  try {
    await categoryApi.delete(form.value.id)
    showToast('已删除', 'success')
    resetForm()
    loadTree()
  } catch (e) { showToast(e.message, 'error') }
}

onMounted(loadTree)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>栏目维护</h2>
      <div class="head-tools">
        <select v-model="channelKey" @change="loadTree" class="tb-select">
          <option v-for="c in CHANNELS" :key="c.key" :value="c.key">{{ c.label }}</option>
        </select>
      </div>
    </div>
    <div class="split-layout">
      <div class="split-left">
        <div class="mini-head">栏目树</div>
        <div class="split-body">
          <KbTree :nodes="tree" :active-id="selected?.id" :selectable-folder="true" @select="onSelect" />
          <div class="tree-actions"><button class="km-btn" @click="resetForm">+ 新增栏目</button></div>
        </div>
      </div>
      <div class="split-right">
        <div class="mini-head">{{ form.id ? '编辑栏目' : '新增栏目' }}</div>
        <div class="split-body form-panel">
          <div class="form-row two">
            <div>
              <label>栏目名称 <span class="req">*</span></label>
              <input v-model="form.name" class="tb-input full">
            </div>
            <div>
              <label>编码</label>
              <input v-model="form.code" class="tb-input full">
            </div>
          </div>
          <div class="form-row two">
            <div>
              <label>上级栏目ID</label>
              <input v-model.number="form.parentId" type="number" class="tb-input full">
            </div>
            <div>
              <label>排序号</label>
              <input v-model.number="form.sortNo" type="number" class="tb-input full">
            </div>
          </div>
          <div class="form-row">
            <label>对应 U9 模块编码</label>
            <input v-model="form.u9ModuleCode" class="tb-input full" placeholder="如 pur:po；留空表示公共栏目（所有人可见）">
          </div>
          <div class="form-row">
            <label>备注</label>
            <input v-model="form.remark" class="tb-input full">
          </div>
          <div class="form-row">
            <label class="inline"><input v-model="form.enabled" type="checkbox"> 启用</label>
          </div>
          <div class="form-actions">
            <button class="km-btn primary" @click="save">保存</button>
            <button class="km-btn danger" :disabled="!form.id" @click="remove">删除</button>
          </div>
        </div>
      </div>
    </div>
    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>
