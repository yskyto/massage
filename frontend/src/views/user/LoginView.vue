<script setup lang="ts">
import { ref, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { sendSmsCode, register, login } from '@/api/user'
import { useAppStore } from '@/stores/app'

const router = useRouter()
const app = useAppStore()

const mode = ref<'login' | 'register'>('login')
const phone = ref('')
const smsCode = ref('')
const error = ref('')
const loading = ref(false)
const countdown = ref(0)
let timer: number | undefined

function switchMode(m: 'login' | 'register') {
  mode.value = m
  error.value = ''
}

async function handleSendSms() {
  if (!/^1\d{10}$/.test(phone.value)) {
    error.value = '请输入 11 位手机号'
    return
  }
  error.value = ''
  try {
    const code = await sendSmsCode(phone.value)
    // 开发期 mock：后端直接返回验证码
    smsCode.value = code || ''
    error.value = ''
    countdown.value = 60
    timer = window.setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) {
        window.clearInterval(timer)
      }
    }, 1000)
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function submit() {
  if (!/^1\d{10}$/.test(phone.value)) {
    error.value = '请输入 11 位手机号'
    return
  }
  if (!smsCode.value) {
    error.value = '请先获取验证码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const res = mode.value === 'register' ? await register(phone.value, smsCode.value) : await login(phone.value, smsCode.value)
    app.setToken(res.token)
    app.setClientType('user')
    // 401 跳转带来的 redirect 回跳；无则进入用户中心
    const redirect = new URLSearchParams(window.location.search).get('redirect')
    router.push(redirect || '/user/account')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

onUnmounted(() => {
  if (timer) {
    window.clearInterval(timer)
  }
})
</script>

<template>
  <div class="auth-wrap">
    <div class="card auth-card">
      <h2>用户登录 / 注册</h2>
      <p class="muted">手机号 + 短信验证码（开发期验证码由后端直接返回）</p>

      <div class="tabs">
        <button class="tab" :class="{ active: mode === 'login' }" @click="switchMode('login')">登录</button>
        <button class="tab" :class="{ active: mode === 'register' }" @click="switchMode('register')">注册</button>
      </div>

      <div class="field">
        <label>手机号</label>
        <input v-model="phone" placeholder="如 13800000001" maxlength="11" />
      </div>

      <div class="field">
        <label>验证码</label>
        <div class="row">
          <input v-model="smsCode" placeholder="6 位验证码" maxlength="6" class="grow" />
          <button class="btn" :disabled="countdown > 0" @click="handleSendSms">
            {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
          </button>
        </div>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <button class="btn primary block" :disabled="loading" @click="submit">
        {{ loading ? '提交中…' : mode === 'register' ? '注册并登录' : '登录' }}
      </button>

      <p class="muted tip">登录成功后将自动携带 token 访问受保护接口（实名 / 地址管理）。</p>
    </div>
  </div>
</template>

<style scoped>
.auth-wrap {
  display: flex;
  justify-content: center;
  padding-top: 48px;
}

.auth-card {
  width: 420px;
  max-width: 100%;
}

h2 {
  font-size: 18px;
  margin-bottom: 6px;
}

.muted {
  color: var(--text-2);
  font-size: 13px;
  margin-bottom: 16px;
}

.tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 16px;
}

.tab {
  flex: 1;
  padding: 8px;
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 6px;
  cursor: pointer;
  font-size: 14px;
  color: var(--text-2);
}

.tab.active {
  border-color: var(--primary);
  color: var(--primary);
  background: var(--primary-weak);
}

.field {
  margin-bottom: 14px;
}

.field label {
  display: block;
  font-size: 13px;
  color: var(--text-2);
  margin-bottom: 6px;
}

input {
  width: 100%;
  padding: 9px 12px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 14px;
  outline: none;
}

input:focus {
  border-color: var(--primary);
}

.row {
  display: flex;
  gap: 8px;
}

.grow {
  flex: 1;
}

.btn {
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 6px;
  padding: 8px 14px;
  font-size: 14px;
  cursor: pointer;
  white-space: nowrap;
}

.btn.primary {
  background: var(--primary);
  border-color: var(--primary);
  color: #fff;
}

.btn.block {
  width: 100%;
  padding: 10px;
  margin-top: 4px;
}

.btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.error {
  color: var(--danger);
  font-size: 13px;
  margin-bottom: 10px;
}

.tip {
  margin-top: 12px;
  margin-bottom: 0;
}
</style>
