<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { authApi, setToken, getToken } from '../api'

const router = useRouter()
const username = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)

if (getToken()) {
  router.replace('/admin')
}

async function login() {
  error.value = ''
  if (!username.value.trim() || !password.value) {
    error.value = '请输入账号和密码'
    return
  }
  loading.value = true
  try {
    const result = await authApi.login({ username: username.value.trim(), password: password.value })
    setToken(result.token)
    try { localStorage.setItem('kb_admin_role', result.role || '') } catch (e) { void e }
    router.replace('/admin')
  } catch (e) {
    error.value = e.message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-wrap">
    <div class="login-glow"></div>
    <div class="login-grid"></div>
    <div class="login-topbar">
      <div class="brandmark">
        <span class="brandmark-logo">
          <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/><path d="M9.5 7h7M9.5 11h5"/></svg>
        </span>
        <span class="brandmark-text">U9 知识库<small>KNOWLEDGE BASE</small></span>
      </div>
      <a class="login-top-back" @click="router.push('/')">返回首页 <span>↗</span></a>
    </div>

    <div class="login-main">
      <div class="login-intro">
        <div class="intro-eyebrow">KNOWLEDGE BASE · CONSOLE</div>
        <h1>让知识，<br /><em>触手可及。</em></h1>
        <p>上传、解析、检索一体化管理。每一次提问，都有据可循。</p>
        <div class="intro-features">
          <span class="feat"><i></i>智能解析与向量化</span>
          <span class="feat"><i></i>AI 溯源问答</span>
          <span class="feat"><i></i>多栏目权限管理</span>
        </div>
      </div>

      <div class="login-card">
        <div class="card-head">
          <h2>欢迎回来</h2>
          <p>登录以进入管理后台</p>
        </div>
        <form class="login-form" @submit.prevent="login">
          <div class="field">
            <label for="lg-user">账号</label>
            <div class="input-shell">
              <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.7"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7"/></svg>
              <input id="lg-user" v-model="username" type="text" placeholder="请输入账号" autocomplete="username" @keyup.enter="login" />
            </div>
          </div>
          <div class="field">
            <label for="lg-pwd">密码</label>
            <div class="input-shell">
              <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.7"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></svg>
              <input id="lg-pwd" v-model="password" type="password" placeholder="请输入密码" autocomplete="current-password" @keyup.enter="login" />
            </div>
          </div>
          <transition name="err">
            <div v-if="error" class="login-error"><svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 8v5M12 16.5v.5"/></svg>{{ error }}</div>
          </transition>
          <button class="login-btn" type="submit" :disabled="loading">
            <span>{{ loading ? '登录中…' : '登 录' }}</span>
            <svg v-if="!loading" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12h14M13 6l6 6-6 6"/></svg>
            <span v-else class="btn-spinner"></span>
          </button>
        </form>
        <div class="card-foot">U9 知识库管理后台 · 内部系统</div>
      </div>
    </div>

    <div class="login-footer">© 2026 U9 Knowledge Base · 安全登录</div>
  </div>
</template>

<style scoped>
.login-wrap {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #f4f6fb;
  color: #1f2937;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "Microsoft YaHei", sans-serif;
}
.login-glow {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(50% 45% at 20% 15%, rgba(59, 91, 219, .09), transparent 70%),
    radial-gradient(45% 45% at 88% 85%, rgba(34, 184, 207, .07), transparent 70%);
  pointer-events: none;
}
.login-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(59,91,219,.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(59,91,219,.035) 1px, transparent 1px);
  background-size: 46px 46px;
  mask-image: radial-gradient(70% 70% at 50% 45%, #000 20%, transparent 100%);
  -webkit-mask-image: radial-gradient(70% 70% at 50% 45%, #000 20%, transparent 100%);
  pointer-events: none;
}
.login-topbar {
  position: relative;
  z-index: 2;
  height: 66px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 42px;
  background: rgba(255,255,255,.75);
  border-bottom: 1px solid #eceff6;
  backdrop-filter: blur(10px);
}
.brandmark {
  display: flex;
  align-items: center;
  gap: 11px;
  color: #1e293b;
}
.brandmark-logo {
  width: 38px;
  height: 38px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 11px;
  color: #fff;
  background: linear-gradient(135deg, #3b5bdb, #22b8cf);
  box-shadow: 0 4px 12px rgba(59,91,219,.3);
}
.brandmark-text {
  display: flex;
  flex-direction: column;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.15;
  letter-spacing: .3px;
}
.brandmark-text small {
  margin-top: 3px;
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 2px;
  color: #94a3b8;
}
.login-top-back {
  font-size: 13px;
  font-weight: 600;
  color: #64748b;
  padding: 7px 15px;
  border: 1px solid #e2e8f2;
  border-radius: 999px;
  cursor: pointer;
  transition: all .18s;
}
.login-top-back:hover { color: #2f49b3; border-color: #c7d3f0; background: #f2f5fc; }
.login-top-back span { margin-left: 3px; }

.login-main {
  position: relative;
  z-index: 2;
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 80px;
  padding: 40px 42px 60px;
  max-width: 1120px;
  width: 100%;
  margin: 0 auto;
}
.login-intro { flex: 1; max-width: 500px; }
.intro-eyebrow {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 2.4px;
  color: #3b5bdb;
  padding: 6px 13px;
  background: #eef2ff;
  border: 1px solid #dbe4ff;
  border-radius: 999px;
  margin-bottom: 26px;
}
.login-intro h1 {
  margin: 0 0 20px;
  font-size: clamp(38px, 4.2vw, 54px);
  line-height: 1.2;
  font-weight: 800;
  letter-spacing: -1px;
  color: #1e293b;
}
.login-intro h1 em {
  font-style: normal;
  background: linear-gradient(100deg, #3b5bdb, #22b8cf 80%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.login-intro p {
  margin: 0;
  font-size: 15px;
  line-height: 1.8;
  color: #64748b;
}
.intro-features {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 22px;
  margin-top: 32px;
}
.feat {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13px;
  font-weight: 500;
  color: #475569;
}
.feat i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #22b8cf;
  box-shadow: 0 0 0 4px rgba(34, 184, 207, .14);
}

.login-card {
  width: 400px;
  max-width: 100%;
  background: #fff;
  border: 1px solid #e8ecf4;
  border-radius: 18px;
  padding: 36px 34px 0;
  box-shadow: 0 20px 50px rgba(16,24,40,.1), 0 2px 8px rgba(16,24,40,.04);
}
.card-head { margin-bottom: 28px; }
.card-head h2 {
  margin: 0 0 7px;
  font-size: 24px;
  font-weight: 700;
  color: #1e293b;
  letter-spacing: -.3px;
}
.card-head p { margin: 0; font-size: 13px; color: #94a3b8; }
.login-form .field { margin-bottom: 20px; }
.field label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin-bottom: 9px;
}
.input-shell {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 46px;
  padding: 0 14px;
  background: #f8fafc;
  border: 1px solid #e2e8f2;
  border-radius: 10px;
  color: #94a3b8;
  transition: border-color .18s, background .18s, box-shadow .18s;
}
.input-shell:focus-within {
  border-color: #8aa2ff;
  background: #fff;
  box-shadow: 0 0 0 3px rgba(59,91,219,.12);
  color: #3b5bdb;
}
.input-shell input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: 0;
  background: transparent;
  color: #1e293b;
  font-size: 14px;
  font-family: inherit;
}
.input-shell input::placeholder { color: #a8b2c4; }
.login-error {
  display: flex;
  align-items: center;
  gap: 7px;
  color: #dc2626;
  font-size: 12.5px;
  margin: -4px 0 16px;
}
.err-enter-active, .err-leave-active { transition: opacity .2s, transform .2s; }
.err-enter-from, .err-leave-to { opacity: 0; transform: translateY(-4px); }
.login-btn {
  width: 100%;
  height: 46px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  margin-top: 8px;
  border: 0;
  border-radius: 10px;
  background: linear-gradient(100deg, #3454d1 0%, #2f7fd6 100%);
  color: #fff;
  font-size: 14.5px;
  font-weight: 600;
  letter-spacing: 3px;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(47,110,214,.26);
  transition: transform .16s, box-shadow .16s, opacity .16s;
}
.login-btn:hover:not(:disabled) {
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(47,110,214,.36);
}
.login-btn:active:not(:disabled) { transform: translateY(0); }
.login-btn:disabled { opacity: .6; cursor: default; }
.btn-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid rgba(255,255,255,.4);
  border-right-color: transparent;
  border-radius: 50%;
  animation: spin .7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.card-foot {
  margin: 28px -34px 0;
  padding: 16px 34px;
  border-top: 1px solid #eef1f6;
  text-align: center;
  font-size: 11.5px;
  color: #94a3b8;
}
.login-footer {
  position: relative;
  z-index: 2;
  text-align: center;
  padding: 18px;
  font-size: 11.5px;
  color: #94a3b8;
}

@media (max-width: 880px) {
  .login-main { flex-direction: column; gap: 36px; padding: 30px 24px 40px; }
  .login-intro { text-align: center; }
  .intro-features { justify-content: center; }
  .login-topbar { padding: 0 22px; }
}
</style>
