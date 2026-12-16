<script setup>
import { ref, onMounted } from 'vue'
import { ragApi } from '../../api'
import { scheduleToast } from '../../utils/toast'

const form = ref({
  chunkSize: 512, chunkOverlap: 80, strategy: 'auto', parentChunkSize: 4096, childChunkSize: 384,
  retrievalTopK: 50, vectorThreshold: 0.15, keywordThreshold: 0.3,
  rerankTopK: 10, rerankThreshold: 0.2, rerankEnabled: true,
  rrfK: 60, rrfVectorWeight: 0.7, rrfKeywordWeight: 0.3,
  mmrLambda: 0.7, compositeModelWeight: 0.6, compositeBaseWeight: 0.3, compositeSourceWeight: 0.1
})

const numKeys = ['chunkSize', 'chunkOverlap', 'parentChunkSize', 'childChunkSize', 'retrievalTopK', 'rerankTopK', 'rrfK']
const decKeys = ['vectorThreshold', 'keywordThreshold', 'rerankThreshold', 'rrfVectorWeight', 'rrfKeywordWeight', 'mmrLambda', 'compositeModelWeight', 'compositeBaseWeight', 'compositeSourceWeight']

const loading = ref(false)
const saving = ref(false)
const dirty = ref(false)
const toast = ref(null)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}
function markDirty() { dirty.value = true }

async function load() {
  loading.value = true
  try {
    const d = await ragApi.getConfig()
    form.value = {
      chunkSize: Number(d.chunkSize), chunkOverlap: Number(d.chunkOverlap), strategy: d.strategy || 'auto',
      parentChunkSize: Number(d.parentChunkSize), childChunkSize: Number(d.childChunkSize),
      retrievalTopK: Number(d.retrievalTopK), vectorThreshold: Number(d.vectorThreshold),
      keywordThreshold: Number(d.keywordThreshold), rerankTopK: Number(d.rerankTopK),
      rerankThreshold: Number(d.rerankThreshold), rerankEnabled: d.rerankEnabled === 'true',
      rrfK: Number(d.rrfK), rrfVectorWeight: Number(d.rrfVectorWeight), rrfKeywordWeight: Number(d.rrfKeywordWeight),
      mmrLambda: Number(d.mmrLambda), compositeModelWeight: Number(d.compositeModelWeight),
      compositeBaseWeight: Number(d.compositeBaseWeight), compositeSourceWeight: Number(d.compositeSourceWeight)
    }
    dirty.value = false
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await ragApi.saveConfig({
      chunkSize: String(form.value.chunkSize), chunkOverlap: String(form.value.chunkOverlap), strategy: form.value.strategy,
      parentChunkSize: String(form.value.parentChunkSize), childChunkSize: String(form.value.childChunkSize),
      retrievalTopK: String(form.value.retrievalTopK), vectorThreshold: String(form.value.vectorThreshold),
      keywordThreshold: String(form.value.keywordThreshold), rerankTopK: String(form.value.rerankTopK),
      rerankThreshold: String(form.value.rerankThreshold), rerankEnabled: String(form.value.rerankEnabled),
      rrfK: String(form.value.rrfK), rrfVectorWeight: String(form.value.rrfVectorWeight), rrfKeywordWeight: String(form.value.rrfKeywordWeight),
      mmrLambda: String(form.value.mmrLambda), compositeModelWeight: String(form.value.compositeModelWeight),
      compositeBaseWeight: String(form.value.compositeBaseWeight), compositeSourceWeight: String(form.value.compositeSourceWeight)
    })
    dirty.value = false
    showToast('保存成功，检索参数已即时生效', 'success')
    await load()
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

function resetDefaults() {
  form.value = {
    chunkSize: 512, chunkOverlap: 80, strategy: 'auto', parentChunkSize: 4096, childChunkSize: 384,
    retrievalTopK: 50, vectorThreshold: 0.15, keywordThreshold: 0.3,
    rerankTopK: 10, rerankThreshold: 0.2, rerankEnabled: true,
    rrfK: 60, rrfVectorWeight: 0.7, rrfKeywordWeight: 0.3,
    mmrLambda: 0.7, compositeModelWeight: 0.6, compositeBaseWeight: 0.3, compositeSourceWeight: 0.1
  }
  markDirty()
}

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>RAG 检索配置</h2>
      <button class="km-btn" @click="load" :disabled="loading">刷新</button>
    </div>

    <div class="sec-note">
      这里的参数控制文档如何切片、检索如何召回与重排。<strong>修改保存后即时生效</strong>：检索参数立即作用于 AI 问答；切块参数在文档「重新解析/重建索引」后生效。默认值来自服务端配置文件 rag.*，此处修改会覆盖并持久化。
    </div>

    <div class="sec-card">
      <div class="sec-card-title">文档切块</div>
      <div class="sec-card-desc">决定文档被切成多大片段。片段越大上下文越完整，但检索精度可能下降；overlap 用于保留片段边界的衔接。</div>
      <div class="grid">
        <div class="field"><label>切块大小</label><input type="number" v-model.number="form.chunkSize" @input="markDirty" /><span>字</span></div>
        <div class="field"><label>重叠长度</label><input type="number" v-model.number="form.chunkOverlap" @input="markDirty" /><span>字</span></div>
        <div class="field"><label>切块策略</label>
          <select v-model="form.strategy" @change="markDirty">
            <option value="auto">自动（推荐）</option>
            <option value="heading">按标题层级</option>
            <option value="heuristic">启发式</option>
            <option value="recursive">递归</option>
            <option value="legacy">基础</option>
          </select>
        </div>
        <div class="field"><label>父块大小</label><input type="number" v-model.number="form.parentChunkSize" @input="markDirty" /><span>字</span></div>
        <div class="field"><label>子块大小</label><input type="number" v-model.number="form.childChunkSize" @input="markDirty" /><span>字</span></div>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">召回与阈值</div>
      <div class="sec-card-desc">TopK 控制进入候选的片段数；阈值越低越容易召回（但可能引入不相关片段）。调高阈值可提高精度、降低召回。</div>
      <div class="grid">
        <div class="field"><label>向量召回 TopK</label><input type="number" v-model.number="form.retrievalTopK" @input="markDirty" /></div>
        <div class="field"><label>向量阈值</label><input type="number" step="0.01" v-model.number="form.vectorThreshold" @input="markDirty" /></div>
        <div class="field"><label>关键词阈值</label><input type="number" step="0.01" v-model.number="form.keywordThreshold" @input="markDirty" /></div>
        <div class="field"><label>重排 TopK</label><input type="number" v-model.number="form.rerankTopK" @input="markDirty" /></div>
        <div class="field"><label>重排阈值</label><input type="number" step="0.01" v-model.number="form.rerankThreshold" @input="markDirty" /></div>
        <div class="field"><label>启用重排</label>
          <select v-model="form.rerankEnabled" @change="markDirty">
            <option :value="true">启用</option>
            <option :value="false">关闭</option>
          </select>
        </div>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">融合与多样性</div>
      <div class="sec-card-desc">RRF 权重决定向量检索与关键词检索各占的比重（两者之和建议为 1）。MMR lambda 越大越偏重相关性，越小越偏重结果多样性。</div>
      <div class="grid">
        <div class="field"><label>RRF 平滑常数 K</label><input type="number" v-model.number="form.rrfK" @input="markDirty" /></div>
        <div class="field"><label>向量权重</label><input type="number" step="0.01" v-model.number="form.rrfVectorWeight" @input="markDirty" /></div>
        <div class="field"><label>关键词权重</label><input type="number" step="0.01" v-model.number="form.rrfKeywordWeight" @input="markDirty" /></div>
        <div class="field"><label>MMR lambda</label><input type="number" step="0.01" v-model.number="form.mmrLambda" @input="markDirty" /></div>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">重排综合打分权重</div>
      <div class="sec-card-desc">重排后片段的最终得分 = 模型分×权重 + 基础分×权重 + 来源分×权重（三者之和建议为 1）。</div>
      <div class="grid">
        <div class="field"><label>模型分权重</label><input type="number" step="0.01" v-model.number="form.compositeModelWeight" @input="markDirty" /></div>
        <div class="field"><label>基础分权重</label><input type="number" step="0.01" v-model.number="form.compositeBaseWeight" @input="markDirty" /></div>
        <div class="field"><label>来源分权重</label><input type="number" step="0.01" v-model.number="form.compositeSourceWeight" @input="markDirty" /></div>
      </div>
    </div>

    <div class="sec-actions">
      <button class="km-btn primary" @click="save" :disabled="saving || loading">{{ saving ? '保存中…' : '保存并即时生效' }}</button>
      <button class="km-btn" @click="resetDefaults">恢复默认值</button>
      <span v-if="dirty" class="sec-dirty">有未保存的修改</span>
    </div>

    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>

<style scoped>
.sec-note { background: #fff9e8; border: 1px solid #f5e3ab; color: #946a15; padding: 11px 14px; font-size: 13px; margin-bottom: 16px; line-height: 1.7; border-radius: 8px; }
.sec-note strong { color: #8a6010; }
.sec-card { background: #fff; border: 1px solid #eceff5; padding: 18px 20px; margin-bottom: 14px; border-radius: 12px; box-shadow: 0 1px 3px rgba(16,24,40,.04); }
.sec-card-title { font-weight: 600; color: #1e293b; margin-bottom: 8px; font-size: 14px; }
.sec-card-desc { color: #94a3b8; font-size: 13px; line-height: 1.7; margin-bottom: 14px; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 12px 18px; }
.field { display: flex; align-items: center; gap: 8px; }
.field label { width: 110px; flex-shrink: 0; color: #526075; font-size: 13px; }
.field input, .field select { flex: 1; min-width: 0; height: 38px; border: 1px solid #e4e9f2; border-radius: 10px; padding: 0 13px; font-size: 13px; font-family: inherit; outline: none; box-sizing: border-box; transition: border-color .16s, box-shadow .16s; }
.field select { appearance: none; -webkit-appearance: none; cursor: pointer; padding-right: 34px; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 24 24' fill='none' stroke='%2364748b' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E"); background-repeat: no-repeat; background-position: right 12px center; }
.field input:focus, .field select:focus { border-color: #8aa2ff; box-shadow: 0 0 0 3px rgba(59,91,219,.12); }
.field span { color: #94a3b8; font-size: 12px; white-space: nowrap; }
.sec-actions { display: flex; align-items: center; gap: 14px; padding: 6px 0 20px; }
.sec-dirty { color: #d97706; font-size: 13px; }
.km-toast { position: fixed; top: 20px; left: 50%; transform: translateX(-50%); padding: 10px 20px; background: #1e293b; color: #fff; z-index: 999; font-size: 13px; border-radius: 8px; box-shadow: 0 12px 32px rgba(16,24,40,.22); }
.km-toast.success { background: #1a7f43; }
.km-toast.error { background: #d64545; }
</style>
