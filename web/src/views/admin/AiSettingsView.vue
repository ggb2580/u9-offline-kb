<script setup>
import { ref, onMounted, computed } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { aiApi } from '../../api'

const form = ref({
  enabled: 'true',
  mode: 'mock',
  provider: 'zhipu',
  baseUrl: '',
  apiKey: '',
  model: '',
  systemPrompt: '',
  temperature: '0.7',
  maxTokens: '1024',
  embeddingBaseUrl: '',
  embeddingModel: '',
  embeddingApiKey: '',
  rerankProvider: 'model',
  rerankModel: '',
  rerankBaseUrl: '',
  rerankApiKey: '',
  aguiTimeoutSeconds: '300',
  aiRetry: '1',
  dailyTokenLimit: '0',
  monthlyBudget: '0',
  budgetAlertPercent: '80',
  sessionKeepCount: '0',
  fallbackModels: '',
  auditEnabled: '0',
  maskEnabled: '0',
  aiAgentEnabled: '0',
  aiAgentMaxRounds: '3',
  outboundHostAllowList: '',
  webSearchBaseUrl: '',
  webSearchApiKey: '',
  mcpServers: '',
  priceJson: '[]'
})

const priceRows = ref([])

const PRESETS = {
  deepseek: {
    label: 'DeepSeek',
    baseUrl: 'https://api.deepseek.com/chat/completions',
    model: 'deepseek-flash',
    hint: 'DeepSeek 接口。到平台创建 API Key 填入下方。请按你的服务端实际支持的模型名填写，例如 deepseek-flash / deepseek-v4-pro，填错会在对话时返回 400 错误。'
  },
  zhipu: {
    label: '智谱 GLM（免费）',
    baseUrl: 'https://open.bigmodel.cn/api/paas/v4/chat/completions',
    model: 'glm-4-flash',
    hint: 'GLM-Flash 系列长期免费。到 open.bigmodel.cn 注册后在控制台创建 API Key，填入下方即可。'
  },
  siliconflow: {
    label: '硅基流动 SiliconFlow',
    baseUrl: 'https://api.siliconflow.cn/v1/chat/completions',
    model: 'Qwen/Qwen2.5-7B-Instruct',
    hint: '部分开源模型免费，需实名认证。到 cloud.siliconflow.cn 创建 API Key。'
  },
  custom: {
    label: '自定义 / 其他厂商',
    baseUrl: '',
    model: '',
    hint: '任何 OpenAI 兼容的 /chat/completions 地址都可接入。换厂商只需改地址、模型名和密钥，代码不用动。'
  }
}

const mcpPresets = ref([])
const mcpStatus = ref({ servers: [] })
async function reloadMcpStatus() {
  try { mcpStatus.value = await aiApi.mcpStatus() || { servers: [] } } catch (e) { mcpStatus.value = { servers: [] } }
}
async function loadMcpPresets() {
  try { mcpPresets.value = await aiApi.mcpPresets() || [] } catch (e) { mcpPresets.value = [] }
}
function applyMcpPreset(p) {
  const cur = (form.value.mcpServers || '').trim()
  form.value.mcpServers = cur ? (cur + '\n' + p.config) : p.config
  markDirty()
}

const loading = ref(false)
const saving = ref(false)
const dirty = ref(false)
const toast = ref(null)

const currentPreset = computed(() => PRESETS[form.value.provider] || PRESETS.custom)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

function markDirty() { dirty.value = true }

async function load() {
  loading.value = true
  try {
    const data = await aiApi.getConfig()
    form.value = {
      enabled: data.enabled || 'true',
      mode: data.mode || 'mock',
      provider: data.provider || 'zhipu',
      baseUrl: data.baseUrl || '',
      apiKey: data.apiKey || '',
      model: data.model || '',
      systemPrompt: data.systemPrompt || '',
      temperature: data.temperature || '0.7',
      maxTokens: data.maxTokens || '1024',
      embeddingBaseUrl: data.embeddingBaseUrl || '',
      embeddingModel: data.embeddingModel || '',
      embeddingApiKey: data.embeddingApiKey || '',
      rerankProvider: data.rerankProvider || 'model',
      rerankModel: data.rerankModel || '',
      rerankBaseUrl: data.rerankBaseUrl || '',
      rerankApiKey: data.rerankApiKey || '',
      aguiTimeoutSeconds: data.aguiTimeoutSeconds || '300',
      aiRetry: data.aiRetry || '1',
      dailyTokenLimit: data.dailyTokenLimit || '0',
      monthlyBudget: data.monthlyBudget || '0',
      budgetAlertPercent: data.budgetAlertPercent || '80',
      sessionKeepCount: data.sessionKeepCount || '0',
      fallbackModels: data.fallbackModels || '',
      auditEnabled: data.auditEnabled || '0',
      maskEnabled: data.maskEnabled || '0',
      aiAgentEnabled: data.aiAgentEnabled || '0',
      aiAgentMaxRounds: data.aiAgentMaxRounds || '3',
      outboundHostAllowList: data.outboundHostAllowList || '',
      webSearchBaseUrl: data.webSearchBaseUrl || '',
      mcpServers: data.mcpServers || '',
      webSearchApiKey: data.webSearchApiKey || '',
      priceJson: data.priceJson || '[]'
    }
    try { priceRows.value = JSON.parse(form.value.priceJson) || [] } catch (e) { priceRows.value = [] }
    dirty.value = false
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function applyPreset(key) {
  const p = PRESETS[key]
  if (!p) return
  form.value.provider = key
  form.value.baseUrl = p.baseUrl || form.value.baseUrl
  form.value.model = p.model || form.value.model
  markDirty()
}

async function save() {
  const temp = Number(form.value.temperature)
  if (Number.isNaN(temp) || temp < 0 || temp > 2) {
    showToast('温度必须是 0~2 之间的数字', 'error')
    return
  }
  const maxTokens = Number(form.value.maxTokens)
  if (!Number.isInteger(maxTokens) || maxTokens < 1) {
    showToast('最大 token 数必须是正整数', 'error')
    return
  }
  if (form.value.mode === 'online' && !form.value.apiKey.trim()) {
    showToast('在线模式需要填写 API Key，或切回演示模式', 'error')
    return
  }
  saving.value = true
  try {
    await aiApi.saveConfig({
      enabled: form.value.enabled,
      mode: form.value.mode,
      provider: form.value.provider,
      baseUrl: form.value.baseUrl.trim(),
      apiKey: form.value.apiKey.trim(),
      model: form.value.model.trim(),
      systemPrompt: form.value.systemPrompt,
      temperature: String(temp),
      maxTokens: String(maxTokens),
      embeddingBaseUrl: form.value.embeddingBaseUrl.trim(),
      embeddingModel: form.value.embeddingModel.trim(),
      embeddingApiKey: form.value.embeddingApiKey.trim(),
      rerankProvider: form.value.rerankProvider,
      rerankModel: form.value.rerankModel.trim(),
      rerankBaseUrl: form.value.rerankBaseUrl.trim(),
      rerankApiKey: form.value.rerankApiKey.trim(),
      aguiTimeoutSeconds: form.value.aguiTimeoutSeconds.trim(),
      aiRetry: form.value.aiRetry.trim(),
      dailyTokenLimit: form.value.dailyTokenLimit.trim(),
      monthlyBudget: form.value.monthlyBudget.trim(),
      budgetAlertPercent: form.value.budgetAlertPercent.trim(),
      sessionKeepCount: form.value.sessionKeepCount.trim(),
      fallbackModels: form.value.fallbackModels.trim(),
      auditEnabled: form.value.auditEnabled,
      maskEnabled: form.value.maskEnabled,
      aiAgentEnabled: form.value.aiAgentEnabled,
      aiAgentMaxRounds: form.value.aiAgentMaxRounds.trim(),
      outboundHostAllowList: form.value.outboundHostAllowList.trim(),
      mcpServers: form.value.mcpServers,
      webSearchBaseUrl: form.value.webSearchBaseUrl.trim(),
      webSearchApiKey: form.value.webSearchApiKey.trim(),
      priceJson: JSON.stringify(priceRows.value.map(r => ({ model: (r.model || '').trim(), in: String(r.in ?? ''), out: String(r.out ?? '') })))
    })
    dirty.value = false
    showToast('保存成功，配置已即时生效（无需重启）', 'success')
    await load()
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

onMounted(() => { load(); loadMcpPresets(); reloadMcpStatus() })
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>AI 配置</h2>
      <button class="km-btn" @click="load" :disabled="loading">刷新</button>
    </div>

    <div class="sec-note">
      所有配置保存在服务端，保存后立即生效、无需重启。API Key 仅后端使用，不会下发到浏览器。当前运行模式由下方「运行模式」决定。
    </div>

    <div class="sec-card">
      <div class="sec-card-title">运行状态</div>
      <div class="sec-card-desc">关闭后，前台「AI助手」将提示已关闭，且不响应任何对话请求。</div>
      <div class="sec-row">
        <label>启用助手</label>
        <select v-model="form.enabled" @change="markDirty">
          <option value="true">启用</option>
          <option value="false">关闭</option>
        </select>
      </div>
      <div class="sec-row">
        <label>运行模式</label>
        <select v-model="form.mode" @change="markDirty">
          <option value="mock">演示模式（本地模拟，无需密钥）</option>
          <option value="online">在线模式（调用大模型 API）</option>
        </select>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">模型厂商</div>
      <div class="sec-card-desc">选一个预设会填入对应的接口地址和模型名，之后仍可手动修改，兼容任何 OpenAI 格式的接口。</div>
      <div class="preset-row">
        <button
          v-for="(p, key) in PRESETS"
          :key="key"
          class="preset-btn"
          :class="{ on: form.provider === key }"
          @click="applyPreset(key)"
        >{{ p.label }}</button>
      </div>
      <div class="sec-hint">{{ currentPreset.hint }}</div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">接口参数</div>
      <div class="sec-row">
        <label>接口地址</label>
        <input type="text" v-model="form.baseUrl" @input="markDirty" placeholder="https://.../chat/completions" />
      </div>
      <div class="sec-row">
        <label>模型名称</label>
        <input type="text" v-model="form.model" @input="markDirty" placeholder="例如 deepseek-chat / glm-4-flash" />
      </div>
      <div class="sec-row">
        <label>API Key</label>
        <input type="password" v-model="form.apiKey" @input="markDirty" placeholder="留空或保持掩码表示不修改" autocomplete="new-password" />
        <span class="sec-unit">已配置时显示掩码，不修改请保持原样</span>
      </div>
      <div class="sec-row">
        <label>温度</label>
        <input type="number" v-model="form.temperature" @input="markDirty" min="0" max="2" step="0.1" />
        <span class="sec-unit">0~2，越低越稳定</span>
      </div>
      <div class="sec-row">
        <label>最大 token</label>
        <input type="number" v-model="form.maxTokens" @input="markDirty" min="1" step="1" />
        <span class="sec-unit">单次回复上限</span>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">系统提示词</div>
      <div class="sec-card-desc">定义助手的角色与回答风格。检索到的知识库内容会连同此提示词一起送给模型。</div>
      <textarea v-model="form.systemPrompt" @input="markDirty" rows="5" placeholder="你是企业知识库智能助手……"></textarea>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">向量模型（Embedding）</div>
      <div class="sec-card-desc">用于把文档切片转成向量做语义检索。更换模型后需在「知识文档」页对文档重新重建索引。密钥留空则复用对话 API Key。</div>
      <div class="sec-row">
        <label>接口地址</label>
        <input type="text" v-model="form.embeddingBaseUrl" @input="markDirty" placeholder="https://.../v1/embeddings" />
      </div>
      <div class="sec-row">
        <label>模型名称</label>
        <input type="text" v-model="form.embeddingModel" @input="markDirty" placeholder="例如 BAAI/bge-m3" />
      </div>
      <div class="sec-row">
        <label>API Key</label>
        <input type="password" v-model="form.embeddingApiKey" @input="markDirty" placeholder="留空复用对话 API Key" autocomplete="new-password" />
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">重排模型（Rerank）</div>
      <div class="sec-card-desc">对检索候选做相关性重排。专用模型比对话大模型打分更快更准更省。失败时自动降级为对话模型打分；关闭则完全跳过重排。</div>
      <div class="sec-row">
        <label>重排方式</label>
        <select v-model="form.rerankProvider" @change="markDirty">
          <option value="model">专用重排模型（推荐）</option>
          <option value="llm">对话模型打分（较慢）</option>
          <option value="off">关闭重排</option>
        </select>
      </div>
      <template v-if="form.rerankProvider === 'model'">
        <div class="sec-row">
          <label>接口地址</label>
          <input type="text" v-model="form.rerankBaseUrl" @input="markDirty" placeholder="https://api.siliconflow.cn/v1/rerank" />
        </div>
        <div class="sec-row">
          <label>模型名称</label>
          <input type="text" v-model="form.rerankModel" @input="markDirty" placeholder="BAAI/bge-reranker-v2-m3" />
        </div>
        <div class="sec-row">
          <label>API Key</label>
          <input type="password" v-model="form.rerankApiKey" @input="markDirty" placeholder="留空复用向量模型 API Key" autocomplete="new-password" />
        </div>
      </template>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">运行策略与成本控制</div>
      <div class="sec-card-desc">控制单次请求超时、重试、每日用量上限与预算告警。0 表示不限制。每日 token 上限达到后前台问答会提示暂停；预算告警阈值用于用量统计页提示。</div>
      <div class="sec-row">
        <label>请求超时（秒）</label>
        <input type="number" min="30" v-model="form.aguiTimeoutSeconds" @input="markDirty" />
      </div>
      <div class="sec-row">
        <label>失败重试次数</label>
        <input type="number" min="0" max="3" v-model="form.aiRetry" @input="markDirty" />
      </div>
      <div class="sec-row">
        <label>每日 Token 上限</label>
        <input type="number" min="0" v-model="form.dailyTokenLimit" @input="markDirty" placeholder="0 = 不限" />
      </div>
      <div class="sec-row">
        <label>月度预算（元）</label>
        <input type="number" min="0" step="0.01" v-model="form.monthlyBudget" @input="markDirty" placeholder="0 = 不设置" />
      </div>
      <div class="sec-row">
        <label>预算告警阈值（%）</label>
        <input type="number" min="1" max="100" v-model="form.budgetAlertPercent" @input="markDirty" />
      </div>
      <div class="sec-row">
        <label>降级模型链</label>
        <input type="text" v-model="form.fallbackModels" @input="markDirty" placeholder="逗号分隔,主模型失败时依次尝试" />
      </div>
      <div class="sec-row">
        <label>会话保留条数</label>
        <input type="number" min="0" v-model="form.sessionKeepCount" @input="markDirty" placeholder="0 = 全部保留" />
      </div>
      <div class="sec-row">
        <label>请求审计</label>
        <select v-model="form.auditEnabled" @change="markDirty">
          <option value="0">关闭</option>
          <option value="1">记录到操作日志</option>
        </select>
      </div>
      <div class="sec-row">
        <label>输入输出脱敏</label>
        <select v-model="form.maskEnabled" @change="markDirty">
          <option value="0">关闭</option>
          <option value="1">开启（手机号/身份证脱敏）</option>
        </select>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">Agent 工具循环</div>
      <div class="sec-card-desc">开启后模型可在回答时调用只读工具（知识库检索、文档统计），并根据工具结果继续推理。需所选模型支持 tool_calls / function calling，否则请保持关闭。</div>
      <div class="sec-row">
        <label>启用工具循环</label>
        <select v-model="form.aiAgentEnabled" @change="markDirty">
          <option value="0">关闭</option>
          <option value="1">开启（需模型支持 tool_calls）</option>
        </select>
      </div>
      <div class="sec-row">
        <label>最大循环轮次</label>
        <input type="number" min="1" max="5" v-model="form.aiAgentMaxRounds" @input="markDirty" />
      </div>
      <div class="sec-hint">工具调用过程会在前台以步骤卡片展示。轮次越多，单次问答可能消耗越多 token。</div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">出站域名白名单</div>
      <div class="sec-card-desc">模型/向量/重排接口只允许访问这些域名，防止密钥被诱导发往恶意地址。逗号分隔，留空则使用内置默认（智谱、DeepSeek、硅基流动、OpenAI、阿里云百炼、Moonshot 及本机）。</div>
      <div class="sec-row">
        <label>允许的域名</label>
        <input type="text" v-model="form.outboundHostAllowList" @input="markDirty" placeholder="api.myvendor.com,api.siliconflow.cn" />
      </div>
      <div class="sec-hint">填写自定义厂商域名时建议同时保留默认域名，用英文逗号分隔；填 * 表示允许任意域名（不推荐）。</div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">模型单价（成本统计）</div>
      <div class="sec-card-desc">单位：元 / 每百万 token。用于用量统计页计算花费与预算告警，不影响实际请求。新增模型单价在此添加。</div>
      <div v-for="(row, idx) in priceRows" :key="idx" class="sec-row">
        <label>模型 {{ idx + 1 }}</label>
        <input type="text" v-model="row.model" @input="markDirty" placeholder="模型名，如 deepseek-chat" />
        <input type="number" step="0.01" min="0" v-model="row.in" @input="markDirty" placeholder="输入单价" />
        <input type="number" step="0.01" min="0" v-model="row.out" @input="markDirty" placeholder="输出单价" />
        <button class="preset-btn" @click="priceRows.splice(idx, 1); markDirty()">删除</button>
      </div>
      <button class="preset-btn" @click="priceRows.push({ model: '', in: '0', out: '0' }); markDirty()">＋ 添加模型单价</button>
    </div>

    <div class="sec-actions">
      <button class="km-btn primary" @click="save" :disabled="saving || loading">
        {{ saving ? '保存中...' : '保存并立即生效' }}
      </button>
      <span v-if="dirty" class="sec-dirty">有未保存的修改</span>
    </div>

    <div v-if="toast" class="km-toast" :class="toast.type">{{ toast.msg }}</div>
  </div>
</template>

<style scoped>
.sec-note { background: #fff9e8; border: 1px solid #f5e3ab; color: #946a15; padding: 11px 14px; font-size: 13px; margin-bottom: 16px; line-height: 1.6; border-radius: 8px; }
.sec-card { background: #fff; border: 1px solid #eceff5; padding: 18px 20px; margin-bottom: 14px; border-radius: 12px; box-shadow: 0 1px 3px rgba(16,24,40,.04); }
.sec-card-title { font-weight: 600; color: #1e293b; margin-bottom: 8px; font-size: 14px; }
.sec-card-desc { color: #94a3b8; font-size: 13px; line-height: 1.7; margin-bottom: 14px; }
.sec-card textarea, .sec-card input, .sec-card select { width: 100%; max-width: 640px; box-sizing: border-box; border: 1px solid #e4e9f2; border-radius: 10px; padding: 0 13px; height: 38px; font-size: 13px; font-family: inherit; outline: none; transition: border-color .16s, box-shadow .16s; }
.sec-card textarea { height: auto; padding: 10px 13px; }
.sec-card select { appearance: none; -webkit-appearance: none; cursor: pointer; padding-right: 34px; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 24 24' fill='none' stroke='%2364748b' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E"); background-repeat: no-repeat; background-position: right 12px center; }
.sec-card textarea:focus, .sec-card input:focus, .sec-card select:focus { border-color: #8aa2ff; box-shadow: 0 0 0 3px rgba(59,91,219,.12); }
.sec-card textarea { resize: vertical; line-height: 1.6; }
.sec-hint { color: #94a3b8; font-size: 12px; margin-top: 10px; line-height: 1.6; }
.sec-row { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.sec-row label { width: 110px; flex-shrink: 0; color: #526075; font-size: 13px; font-weight: 500; }
.sec-row input, .sec-row select { max-width: 420px; }
.sec-unit { color: #94a3b8; font-size: 12px; }
.preset-row { display: flex; gap: 10px; flex-wrap: wrap; }
.preset-btn { padding: 8px 14px; border: 1px solid #e2e8f2; background: #fff; color: #526075; font-size: 13px; border-radius: 7px; cursor: pointer; transition: all .12s; }
.preset-btn:hover { border-color: #c7d3f0; color: #2f49b3; }
.preset-btn.on { border-color: #3b5bdb; color: #3b5bdb; background: #f5f7ff; }
.sec-actions { display: flex; align-items: center; gap: 14px; padding: 6px 0 20px; }
.sec-dirty { color: #d97706; font-size: 13px; }
.km-toast { position: fixed; top: 20px; left: 50%; transform: translateX(-50%); padding: 10px 20px; background: #1e293b; color: #fff; z-index: 999; font-size: 13px; border-radius: 8px; box-shadow: 0 12px 32px rgba(16,24,40,.22); }
.km-toast.success { background: #1a7f43; }
.km-toast.error { background: #d64545; }
</style>
