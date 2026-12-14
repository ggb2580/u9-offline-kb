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
    <div class="login-box">
      <div class="login-head">知识库管理后台</div>
      <div class="login-body">
        <label>账号</label>
        <input v-model="username" type="text" placeholder="请输入账号" @keyup.enter="login" />
        <label>密码</label>
        <input v-model="password" type="password" placeholder="请输入密码" @keyup.enter="login" />
        <div v-if="error" class="login-error">{{ error }}</div>
        <button class="login-btn" :disabled="loading" @click="login">{{ loading ? '登录中...' : '登 录' }}</button>
        <a class="login-back" @click="router.push('/')">返回知识库首页</a>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-wrap {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f4f6fb;
}
.login-box {
  width: 380px;
  background: #fff;
  border: 1px solid #eceff5;
  border-radius: 14px;
  box-shadow: 0 12px 40px rgba(16, 24, 40, .1);
  overflow: hidden;
}
.login-head {
  height: 56px;
  line-height: 56px;
  color: #1e293b;
  font-size: 18px;
  font-weight: 600;
  padding: 0 26px;
  border-bottom: 1px solid #eef1f7;
}
.login-body {
  padding: 28px 26px 26px;
  display: flex;
  flex-direction: column;
}
.login-body label {
  font-size: 13px;
  color: #526075;
  margin: 0 0 8px;
  font-weight: 500;
}
.login-body input {
  height: 40px;
  border: 1px solid #e2e8f2;
  border-radius: 8px;
  padding: 0 12px;
  font-size: 14px;
  margin-bottom: 18px;
  box-sizing: border-box;
  outline: none;
  transition: border-color .15s, box-shadow .15s;
}
.login-body input:focus {
  border-color: #3b5bdb;
  box-shadow: 0 0 0 3px rgba(59, 91, 219, .12);
}
.login-error {
  color: #dc2626;
  font-size: 13px;
  margin: -8px 0 12px;
}
.login-btn {
  height: 42px;
  background: #3b5bdb;
  color: #fff;
  border: 0;
  border-radius: 8px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 600;
  transition: background .15s;
}
.login-btn:hover:not(:disabled) {
  background: #2f49b3;
}
.login-btn:disabled {
  opacity: 0.6;
  cursor: default;
}
.login-back {
  margin-top: 16px;
  font-size: 12px;
  color: #3b5bdb;
  cursor: pointer;
  text-align: center;
}
.login-back:hover {
  color: #2f49b3;
}
</style>
