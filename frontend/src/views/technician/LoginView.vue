<script setup lang="ts">
import { ref, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { sendTechSmsCode, techLogin, applyTechnician } from '@/api/technician'
import { useAppStore } from '@/stores/app'

/**
 * 技师端独立登录 / 入驻申请（G 阶段）。
 * 身份体系与 C 端用户完全解耦：技师 JWT 由 technician-service 签发（sub=technicianId），
 * 不依赖 C 端账号；入驻申请免登录（手机号 + 验证码），审核通过后方可登录接单。
 */
const router = useRouter()
const app = useAppStore()

const mode = ref<'login' | 'apply'>('login')
const phone = ref('')
const smsCode = ref('')
const error = ref('')
const loading = ref(false)
const countdown = ref(0)
let timer: number | undefined

// ---------- 入驻申请表单 ----------
const applyForm = ref({
  nickname: '',
  realName: '',
  idCard: '',
  cityCode: '411300',
  skillTags: '',
  introduce: '',
  avatar: '',
  idCardUrl: '',
  healthUrl: ''
})

function switchMode(m: 'login' | 'apply') {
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
    const code = await sendTechSmsCode(phone.value)
    // 开发期 mock：后端直接返回验证码
    smsCode.value = code || ''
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

/** 技师登录：成功存技师 token 跳工作台 */
async function submitLogin() {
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
    const res = await techLogin(phone.value, smsCode.value)
    app.setTechToken(res.token)
    app.setClientType('technician')
    const redirect = new URLSearchParams(window.location.search).get('redirect')
    router.push(redirect || '/technician')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

/** 入驻申请：免登录提交，成功后提示等待审核 */
async function submitApply() {
  const f = applyForm.value
  if (!/^1\d{10}$/.test(phone.value)) {
    error.value = '请输入 11 位手机号'
    return
  }
  if (!smsCode.value) {
    error.value = '请先获取验证码'
    return
  }
  if (!f.nickname || !f.realName || !f.idCard || !f.cityCode) {
    error.value = '请填写昵称、姓名、身份证、城市编码'
    return
  }
  if (f.idCard.length !== 18) {
    error.value = '身份证需 18 位'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const qualifications = []
    if (f.idCardUrl) {
      qualifications.push({ type: 1, fileUrl: f.idCardUrl })
    }
    if (f.healthUrl) {
      qualifications.push({ type: 2, fileUrl: f.healthUrl })
    }
    await applyTechnician({
      phone: phone.value,
      nickname: f.nickname,
      realName: f.realName,
      idCard: f.idCard,
      cityCode: f.cityCode,
      skillTags: f.skillTags ? f.skillTags.split(/[,，]/).map((s) => s.trim()).filter(Boolean) : [],
      introduce: f.introduce || undefined,
      avatar: f.avatar || undefined,
      qualifications
    }, smsCode.value)
    error.value = ''
    // 提示 + 回到登录 tab
    switchMode('login')
    router.replace('/technician/login?applied=1')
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
      <h2>技师工作台</h2>
      <p class="muted">技师独立账号体系：手机号 + 短信验证码（开发期验证码由后端直接返回）</p>

      <div class="tabs">
        <button class="tab" :class="{ active: mode === 'login' }" @click="switchMode('login')">技师登录</button>
        <button class="tab" :class="{ active: mode === 'apply' }" @click="switchMode('apply')">入驻申请</button>
      </div>

      <div v-if="mode === 'login'" class="form-block">
        <div class="field">
          <label>手机号</label>
          <input v-model="phone" placeholder="入驻时登记的手机号" maxlength="11" />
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
        <button class="btn primary block" :disabled="loading" @click="submitLogin">
          {{ loading ? '登录中…' : '登录工作台' }}
        </button>
        <p class="muted tip">未入驻技师请先在「入驻申请」提交资料，审核通过后即可登录。</p>
      </div>

      <div v-else class="form-block">
        <div class="field">
          <label>手机号</label>
          <input v-model="phone" placeholder="用于登录与接单联系" maxlength="11" />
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
        <div class="field">
          <label>昵称</label>
          <input v-model="applyForm.nickname" placeholder="对外展示昵称" />
        </div>
        <div class="field">
          <label>真实姓名</label>
          <input v-model="applyForm.realName" placeholder="用于资质审核" />
        </div>
        <div class="field">
          <label>身份证号</label>
          <input v-model="applyForm.idCard" maxlength="18" placeholder="18 位身份证号" />
        </div>
        <div class="field">
          <label>城市编码</label>
          <input v-model="applyForm.cityCode" placeholder="如 411300（南阳）" />
        </div>
        <div class="field">
          <label>技能标签（逗号分隔）</label>
          <input v-model="applyForm.skillTags" placeholder="中式推拿, 精油SPA" />
        </div>
        <div class="field">
          <label>个人简介</label>
          <textarea v-model="applyForm.introduce" rows="3" placeholder="服务经验、擅长项目等" />
        </div>
        <div class="field">
          <label>头像 URL（可选）</label>
          <input v-model="applyForm.avatar" placeholder="https://…（开发期直填）" />
        </div>
        <div class="field">
          <label>身份证照片 URL</label>
          <input v-model="applyForm.idCardUrl" placeholder="https://…（开发期直填）" />
        </div>
        <div class="field">
          <label>健康证照片 URL</label>
          <input v-model="applyForm.healthUrl" placeholder="https://…（开发期直填）" />
        </div>
        <p v-if="error" class="error">{{ error }}</p>
        <button class="btn primary block" :disabled="loading" @click="submitApply">
          {{ loading ? '提交中…' : '提交入驻申请' }}
        </button>
        <p class="muted tip">提交后等待平台审核，审核通过即可登录接单。</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.auth-wrap {
  display: flex;
  justify-content: center;
  padding-top: 48px;
  padding-bottom: 40px;
}

.auth-card {
  width: 440px;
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

.form-block {
  max-height: 62vh;
  overflow-y: auto;
  padding-right: 4px;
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

input,
textarea {
  width: 100%;
  padding: 9px 12px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 14px;
  outline: none;
  font-family: inherit;
  box-sizing: border-box;
}

textarea {
  resize: vertical;
}

input:focus,
textarea:focus {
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
