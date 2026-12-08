<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminLogin } from '@/api/auth'
import { useAppStore } from '@/stores/app'

const router = useRouter()
const app = useAppStore()

const username = ref('admin')
const password = ref('admin123')
const error = ref('')
const loading = ref(false)

async function submit() {
  if (!username.value || !password.value) {
    error.value = '请输入用户名与密码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const res = await adminLogin(username.value, password.value)
    app.setToken(res.token)
    app.setAdminInfo(res.user)
    router.push('/admin/home')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-card">
      <div class="brand">
        <div class="logo">
          <svg viewBox="0 0 32 32" width="30" height="30" aria-hidden="true">
            <path
              d="M16 2c-5.5 0-10 4.5-10 10 0 2 .6 3.9 1.6 5.5L6 29l8-3.4c.6.1 1.3.2 2 .2 5.5 0 10-4.5 10-10S21.5 2 16 2z"
              fill="none"
              stroke="#fff"
              stroke-width="2.4"
              stroke-linejoin="round"
            />
            <path d="M11 14h10M11 18h6" stroke="#fff" stroke-width="2.2" stroke-linecap="round" />
          </svg>
        </div>
        <div>
          <h1>服务管理平台</h1>
          <p class="slogan">Admin Console · 运营管理后台</p>
        </div>
      </div>

      <div class="form">
        <div class="field">
          <label>用户名</label>
          <input
            v-model="username"
            placeholder="请输入用户名"
            autocomplete="username"
            @keyup.enter="submit"
          />
        </div>
        <div class="field">
          <label>密码</label>
          <input
            v-model="password"
            type="password"
            placeholder="请输入密码"
            autocomplete="current-password"
            @keyup.enter="submit"
          />
        </div>

        <p v-if="error" class="error">{{ error }}</p>

        <button class="login-btn" :disabled="loading" @click="submit">
          {{ loading ? '登录中…' : '登 录' }}
        </button>
      </div>

      <p class="hint">开发期默认账号：admin / admin123</p>
    </div>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(150deg, #eef3ff 0%, #f6f2ff 46%, #e9f7f3 100%);
  padding: 24px;
}

.auth-card {
  width: 400px;
  max-width: 100%;
  background: rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 16px;
  box-shadow: 0 18px 48px rgba(51, 112, 255, 0.12), 0 2px 8px rgba(15, 23, 42, 0.04);
  padding: 36px 34px 26px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 30px;
}

.logo {
  width: 52px;
  height: 52px;
  border-radius: 14px;
  background: linear-gradient(135deg, #3370ff 0%, #6f5bff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 18px rgba(51, 112, 255, 0.35);
  flex-shrink: 0;
}

h1 {
  font-size: 17px;
  font-weight: 600;
  color: var(--text);
  line-height: 1.3;
}

.slogan {
  font-size: 12px;
  color: var(--text-3);
  margin-top: 3px;
}

.field {
  margin-bottom: 18px;
}

.field label {
  display: block;
  font-size: 13px;
  font-weight: 500;
  color: var(--text-2);
  margin-bottom: 7px;
}

.field input {
  width: 100%;
  padding: 11px 14px;
  border: 1px solid var(--border);
  border-radius: 10px;
  font-size: 14px;
  outline: none;
  background: #fff;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.field input:focus {
  border-color: var(--primary);
  box-shadow: 0 0 0 3px rgba(51, 112, 255, 0.12);
}

.login-btn {
  width: 100%;
  padding: 12px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, #3370ff 0%, #5b5bff 100%);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 2px;
  cursor: pointer;
  transition: opacity 0.2s, transform 0.1s;
  box-shadow: 0 8px 20px rgba(51, 112, 255, 0.3);
}

.login-btn:hover:not(:disabled) {
  opacity: 0.92;
}

.login-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.login-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.error {
  color: var(--danger);
  font-size: 13px;
  margin: -6px 0 12px;
}

.hint {
  text-align: center;
  font-size: 12px;
  color: var(--text-3);
  margin-top: 24px;
}
</style>
