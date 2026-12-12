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
  background: #eef2ea;
}
.login-box {
  width: 360px;
  background: #fff;
  border: 1px solid #b9c9ad;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.12);
}
.login-head {
  height: 44px;
  line-height: 44px;
  background: #92c47c;
  color: #fff;
  font-size: 16px;
  font-weight: bold;
  padding: 0 16px;
}
.login-body {
  padding: 24px;
  display: flex;
  flex-direction: column;
}
.login-body label {
  font-size: 13px;
  color: #333;
  margin: 0 0 6px;
}
.login-body input {
  height: 34px;
  border: 1px solid #b9c9ad;
  padding: 0 10px;
  font-size: 14px;
  margin-bottom: 16px;
  box-sizing: border-box;
  outline: none;
}
.login-body input:focus {
  border-color: #5a9450;
}
.login-error {
  color: #c00;
  font-size: 13px;
  margin: -6px 0 12px;
}
.login-btn {
  height: 36px;
  background: #5a9450;
  color: #fff;
  border: 0;
  cursor: pointer;
  font-size: 14px;
}
.login-btn:disabled {
  opacity: 0.6;
  cursor: default;
}
.login-back {
  margin-top: 14px;
  font-size: 12px;
  color: #000099;
  cursor: pointer;
  text-align: center;
}
</style>
