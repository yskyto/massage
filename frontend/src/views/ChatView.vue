<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { chatStream } from '@/api/chat'

interface Msg {
  role: 'user' | 'assistant'
  content: string
}

const router = useRouter()
const app = useAppStore()

const messages = ref<Msg[]>([])
const input = ref('')
const sending = ref(false)
const conversationId = ref('')
const listEl = ref<HTMLElement | null>(null)
const controller = ref<AbortController | null>(null)

const CONV_KEY = 'c_chat_conversation_id'

const quickQuestions = [
  '取消预约收费吗',
  '有哪些优惠券活动可以使用',
  '怎么预约技师上门',
  '技师服务可以开票吗'
]

const loggedIn = computed(() => !!app.token)

function scrollBottom() {
  nextTick(() => {
    listEl.value?.scrollTo({ top: listEl.value.scrollHeight, behavior: 'smooth' })
  })
}

async function send(text?: string) {
  // 客服匿名可聊（网关白名单 + ai-service 游客模式）；涉及个人数据的话题由后端工具层引导登录
  const msg = (text ?? input.value).trim()
  if (!msg || sending.value) return
  input.value = ''
  messages.value.push({ role: 'user', content: msg })
  scrollBottom()

  // 追加一条 assistant 占位，流式增量累积
  const aiMsg: Msg = { role: 'assistant', content: '' }
  messages.value.push(aiMsg)
  sending.value = true
  scrollBottom()

  controller.value = new AbortController()
  try {
    await chatStream(
      msg,
      conversationId.value || undefined,
      {
        onDelta: (content) => {
          aiMsg.content += content
          scrollBottom()
        },
        onDone: (ev) => {
          if (ev.conversationId) {
            conversationId.value = ev.conversationId
            localStorage.setItem(CONV_KEY, ev.conversationId)
          }
          if (!aiMsg.content) {
            aiMsg.content = '抱歉，我没有理解您的问题，建议转人工客服处理。'
          }
        },
        onError: (m) => {
          aiMsg.content = m || '服务暂时不可用，请稍后再试或转人工客服。'
        }
      },
      controller.value.signal
    )
  } catch (e) {
    // Abort 由用户主动停止，不覆盖已生成内容
    if ((e as Error).name !== 'AbortError') {
      if (!aiMsg.content) {
        aiMsg.content = (e as Error).message || '网络异常，请稍后再试。'
      } else {
        aiMsg.content += '\n\n（连接中断，请检查网络后继续）'
      }
    }
  } finally {
    sending.value = false
    scrollBottom()
  }
}

function stop() {
  controller.value?.abort()
}

function newConversation() {
  controller.value?.abort()
  sending.value = false
  conversationId.value = ''
  localStorage.removeItem(CONV_KEY)
  messages.value = [
    { role: 'assistant', content: '您好，我是上门优服智能客服，服务规则、优惠活动、订单问题都可以问我。' }
  ]
  scrollBottom()
}

function goLogin() {
  router.push({ path: '/user/login', query: { redirect: '/chat' } })
}

onMounted(() => {
  app.restore()
  conversationId.value = localStorage.getItem(CONV_KEY) || ''
  messages.value = [
    { role: 'assistant', content: '您好，我是上门优服智能客服。退改规则、优惠活动、预约问题都可以直接问我～' }
  ]
})
</script>

<template>
  <div class="c-chat">
    <!-- ===== 顶栏 ===== -->
    <header class="chat-head">
      <div class="back" @click="router.push('/')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 6-6 6 6 6"/></svg>
      </div>
      <div class="title">
        <span class="dot"></span>
        智能客服
      </div>
      <div class="new" @click="newConversation">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M12 4v16M4 12h16"/></svg>
        新会话
      </div>
    </header>

    <!-- ===== 未登录提示 ===== -->
    <div v-if="!loggedIn" class="login-tip">
      <span>游客可咨询服务问题；登录后 AI 客服可查订单、优惠券等个人信息</span>
      <b @click="goLogin">去登录</b>
    </div>

    <!-- ===== 消息区 ===== -->
    <div ref="listEl" class="msg-list">
      <div v-for="(m, i) in messages" :key="i" :class="['row', m.role]">
        <div v-if="m.role === 'assistant'" class="avatar">
          <svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 3a5 5 0 0 0-5 5v1H6a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-6a2 2 0 0 0-2-2h-1V8a5 5 0 0 0-5-5z"/><path d="M9.5 14.5a1 1 0 1 1-2 0 1 1 0 0 1 2 0zM16.5 14.5a1 1 0 1 1-2 0 1 1 0 0 1 2 0z"/></svg>
        </div>
        <div class="bubble">
          <span v-if="m.role === 'assistant' && !m.content && sending" class="typing">
            <i></i><i></i><i></i>
          </span>
          <template v-else>{{ m.content }}</template>
        </div>
      </div>

      <!-- ===== 快捷问题 ===== -->
      <div v-if="!sending && messages.length <= 1" class="quick">
        <div
          v-for="q in quickQuestions"
          :key="q"
          class="chip"
          @click="send(q)"
        >{{ q }}</div>
      </div>
    </div>

    <!-- ===== 输入区（游客可发；个人话题由后端引导登录） ===== -->
    <footer class="input-bar">
      <div class="box">
        <textarea
          v-model="input"
          rows="1"
          placeholder="请输入您的问题…"
          :disabled="sending"
          @keydown.enter.exact.prevent="send()"
        />
        <button v-if="sending" class="stop" @click="stop">停止</button>
        <button v-else class="send" :disabled="!input.trim()" @click="send()">发送</button>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.c-chat {
  --brand: #0fa36b;
  --brand-deep: #0b7a4b;
  --brand-weak: #e8f7f0;
  --ink: #1f2329;
  --ink-2: #646a73;
  --ink-3: #98a1ac;
  --card: #ffffff;
  --line: #eef0f2;
  --bg: #f5f6f7;
  max-width: 520px;
  margin: 0 auto;
  height: 100dvh;
  display: flex;
  flex-direction: column;
  background: var(--bg);
  color: var(--ink);
}

/* ===== 顶栏 ===== */
.chat-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  background: var(--card);
  border-bottom: 1px solid var(--line);
  flex-shrink: 0;
}
.back {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  cursor: pointer;
}
.back:hover {
  background: var(--brand-weak);
}
.back svg {
  width: 20px;
  height: 20px;
  color: var(--ink);
}
.title {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: 16px;
  font-weight: 700;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--brand);
  box-shadow: 0 0 0 3px var(--brand-weak);
}
.new {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  color: var(--brand-deep);
  cursor: pointer;
  padding: 6px 10px;
  border-radius: 999px;
  background: var(--brand-weak);
  font-weight: 600;
  flex-shrink: 0;
}
.new svg {
  width: 13px;
  height: 13px;
}

/* ===== 未登录提示 ===== */
.login-tip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 16px;
  background: linear-gradient(90deg, #fff8e8, #ffe9d6);
  font-size: 12px;
  color: var(--ink-2);
  flex-shrink: 0;
}
.login-tip b {
  color: #ff7a45;
  font-weight: 700;
  cursor: pointer;
}

/* ===== 消息区 ===== */
.msg-list {
  flex: 1;
  overflow-y: auto;
  padding: 16px 14px;
  scroll-behavior: smooth;
}
.row {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
  align-items: flex-start;
}
.row.user {
  flex-direction: row-reverse;
}
.avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(150deg, var(--brand), #2bc48b);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.avatar svg {
  width: 20px;
  height: 20px;
}
.bubble {
  max-width: 76%;
  padding: 10px 13px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}
.row.assistant .bubble {
  background: var(--card);
  border: 1px solid var(--line);
  border-top-left-radius: 4px;
}
.row.user .bubble {
  background: linear-gradient(90deg, var(--brand), #18b87a);
  color: #fff;
  border-top-right-radius: 4px;
}

/* 正在输入动画 */
.typing {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  height: 18px;
}
.typing i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--ink-3);
  animation: blink 1.2s infinite;
}
.typing i:nth-child(2) {
  animation-delay: 0.2s;
}
.typing i:nth-child(3) {
  animation-delay: 0.4s;
}
@keyframes blink {
  0%, 80%, 100% {
    opacity: 0.25;
  }
  40% {
    opacity: 1;
  }
}

/* 快捷问题 */
.quick {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;
}
.chip {
  font-size: 12px;
  color: var(--brand-deep);
  background: var(--brand-weak);
  border: 1px solid #cdeeda;
  padding: 7px 12px;
  border-radius: 999px;
  cursor: pointer;
}
.chip:active {
  background: #d8f2e5;
}

/* ===== 输入区 ===== */
.input-bar {
  background: var(--card);
  border-top: 1px solid var(--line);
  padding: 10px 12px calc(10px + env(safe-area-inset-bottom));
  flex-shrink: 0;
}
.box {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  background: var(--bg);
  border-radius: 14px;
  padding: 8px 8px 8px 12px;
}
textarea {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  resize: none;
  font-size: 14px;
  line-height: 1.5;
  color: var(--ink);
  max-height: 96px;
  min-height: 22px;
  font-family: inherit;
}
textarea::placeholder {
  color: var(--ink-3);
}
textarea:disabled {
  opacity: 0.6;
}
.send {
  border: none;
  outline: none;
  background: linear-gradient(90deg, var(--brand), #18b87a);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  padding: 8px 18px;
  border-radius: 999px;
  cursor: pointer;
  flex-shrink: 0;
}
.send:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
.stop {
  border: 1px solid var(--ink-3);
  background: var(--card);
  color: var(--ink-2);
  font-size: 13px;
  padding: 8px 16px;
  border-radius: 999px;
  cursor: pointer;
  flex-shrink: 0;
}
</style>
