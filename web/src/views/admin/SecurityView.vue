<script setup>
import { ref, onMounted } from 'vue'
import { scheduleToast } from '../../utils/toast'
import { securityApi } from '../../api'

const form = ref({
  ipAllow: '',
  ratePerMinute: '120',
  trustProxy: 'false',
  authUsername: 'admin',
  authPassword: ''
})
const loading = ref(false)
const saving = ref(false)
const toast = ref(null)
const dirty = ref(false)

function showToast(msg, type = '') {
  toast.value = { msg, type }
  scheduleToast(() => { toast.value = null })
}

async function load() {
  loading.value = true
  try {
    const data = await securityApi.getSettings()
    form.value = {
      ipAllow: data.ipAllow || '',
      ratePerMinute: String(data.ratePerMinute ?? 120),
      trustProxy: String(data.trustProxy) === 'true' ? 'true' : 'false',
      authUsername: data.authUsername || 'admin',
      authPassword: ''
    }
    dirty.value = false
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function markDirty() { dirty.value = true }

async function save() {
  const rate = Number(form.value.ratePerMinute)
  if (!Number.isInteger(rate) || rate < 0) {
    showToast('限流阈值必须是非负整数', 'error')
    return
  }
  saving.value = true
  try {
    const payload = {
      ipAllow: form.value.ipAllow,
      ratePerMinute: String(rate),
      trustProxy: form.value.trustProxy,
      authUsername: form.value.authUsername,
      articleViewMode: form.value.articleViewMode
    }
    if (form.value.authPassword) {
      payload.authPassword = form.value.authPassword
    }
    await securityApi.saveSettings(payload)
    dirty.value = false
    form.value.authPassword = ''
    showToast('保存成功，配置已即时生效，无需重启', 'success')
    await load()
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="admin-page">
    <div class="page-head">
      <h2>安全配置</h2>
      <button class="km-btn" @click="load" :disabled="loading">刷新</button>
    </div>

    <div class="sec-note">
      此处修改即时生效，无需重启服务。前台只读接口（文章 / 栏目 / 搜索）对游客开放，配置仅影响匿名抓包限流与后台管理入口。
    </div>

    <div class="sec-card">
      <div class="sec-card-title">IP 访问白名单</div>
      <div class="sec-card-desc">仅对后台管理接口生效。留空表示不启用；填写后，只有名单内 IP 能操作后台，前台浏览不受影响。多个 IP 用英文逗号分隔。</div>
      <textarea v-model="form.ipAllow" @input="markDirty" rows="3" placeholder="例如：192.168.1.10,10.0.0.8　留空则不启用"></textarea>
      <div class="sec-hint">支持 IPv4 / IPv6。服务器在 Nginx 等反向代理后面时，需开启下方"信任代理头"才能取到真实 IP。</div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">匿名请求限流</div>
      <div class="sec-card-desc">未登录访客每分钟可请求前台接口的次数，超过返回 429。已登录的后台操作不受此限制。填 0 表示不限流。</div>
      <div class="sec-row">
        <label>每分钟上限</label>
        <input type="number" v-model="form.ratePerMinute" @input="markDirty" min="0" step="1" />
        <span class="sec-unit">次 / 分钟 / IP</span>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">反向代理</div>
      <div class="sec-card-desc">若网站部署在 Nginx 后面，开启后将从 X-Forwarded-For / X-Real-IP 读取客户端真实 IP。直连部署请保持关闭，避免伪造 IP 绕过限制。</div>
      <div class="sec-row">
        <label>信任代理头</label>
        <select v-model="form.trustProxy" @change="markDirty">
          <option value="false">关闭（直连）</option>
          <option value="true">开启（有反向代理）</option>
        </select>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">前台文章查看方式</div>
      <div class="sec-card-desc">控制知识库前台点击文章后的展示方式。单篇阅读：点文章只看这一篇，可返回列表/切换上下篇；长页列表：所有文章全文排在一页，点目录滚动定位。修改后前台刷新即可生效。</div>
      <div class="sec-row">
        <label>查看方式</label>
        <select v-model="form.articleViewMode" @change="markDirty">
          <option value="SINGLE">单篇阅读（点一篇看一篇）</option>
          <option value="LIST">长页列表（全部文章排一页）</option>
        </select>
      </div>
    </div>

    <div class="sec-card">
      <div class="sec-card-title">管理员账号</div>
      <div class="sec-card-desc">后台登录账号与密码。留空密码表示不修改。</div>
      <div class="sec-row">
        <label>登录账号</label>
        <input type="text" v-model="form.authUsername" @input="markDirty" />
      </div>
      <div class="sec-row">
        <label>登录密码</label>
        <input type="password" v-model="form.authPassword" @input="markDirty" placeholder="留空则不修改" autocomplete="new-password" />
      </div>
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
.sec-card textarea, .sec-card input, .sec-card select { width: 100%; max-width: 560px; box-sizing: border-box; border: 1px solid #e4e9f2; border-radius: 10px; padding: 0 13px; height: 38px; font-size: 13px; font-family: inherit; outline: none; transition: border-color .16s, box-shadow .16s; }
.sec-card textarea { height: auto; padding: 10px 13px; }
.sec-card select { appearance: none; -webkit-appearance: none; cursor: pointer; padding-right: 34px; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 24 24' fill='none' stroke='%2364748b' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E"); background-repeat: no-repeat; background-position: right 12px center; }
.sec-card textarea:focus, .sec-card input:focus, .sec-card select:focus { border-color: #8aa2ff; box-shadow: 0 0 0 3px rgba(59,91,219,.12); }
.sec-card textarea { resize: vertical; line-height: 1.6; }
.sec-hint { color: #94a3b8; font-size: 12px; margin-top: 8px; }
.sec-row { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.sec-row label { width: 110px; flex-shrink: 0; color: #526075; font-size: 13px; font-weight: 500; }
.sec-row input, .sec-row select { max-width: 300px; }
.sec-unit { color: #94a3b8; font-size: 12px; }
.sec-actions { display: flex; align-items: center; gap: 14px; padding: 6px 0 20px; }
.sec-dirty { color: #d97706; font-size: 13px; }
.km-toast { position: fixed; top: 20px; left: 50%; transform: translateX(-50%); padding: 10px 20px; background: #1e293b; color: #fff; z-index: 999; font-size: 13px; border-radius: 8px; box-shadow: 0 12px 32px rgba(16,24,40,.22); }
.km-toast.success { background: #1a7f43; }
.km-toast.error { background: #d64545; }
</style>
