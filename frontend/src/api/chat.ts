import { useAppStore } from '@/stores/app'

/**
 * 智能客服 SSE 流式客户端。
 * 后端事件协议（AiChatController）：
 *   event: delta  data: {"type":"delta","content":"增量文本","conversationId":"..."}
 *   event: done   data: {"type":"done","conversationId":"...","replySource":"PRIMARY","totalTokens":..}
 *   event: error  data: {"type":"error","content":"兜底/错误消息","conversationId":"..."}
 * 401/403/429 等前置错误在建立流之前以普通 JSON 返回（非 SSE），按 HTTP 状态处理。
 *
 * 用 fetch + ReadableStream 手动解析（EventSource 不支持 POST body，而对话接口是 POST）。
 */

export interface ChatStreamEvent {
  type: 'delta' | 'done' | 'error'
  content?: string
  conversationId?: string
  replySource?: string
  totalTokens?: number
}

export interface ChatStreamHandlers {
  /** 每个增量片段（后端按 token 推送） */
  onDelta: (content: string, conversationId: string) => void
  /** 流结束（正常完成） */
  onDone: (ev: ChatStreamEvent) => void
  /** 错误/兜底（error 事件或非 SSE 前置错误） */
  onError: (message: string) => void
}

/** 发起一次流式对话；conversationId 为空新建会话，续聊传上次返回的 conversationId */
export async function chatStream(
  message: string,
  conversationId: string | undefined,
  handlers: ChatStreamHandlers,
  signal?: AbortSignal
): Promise<void> {
  const app = useAppStore()
  let token = app.token || ''

  // 游客优先策略：匿名可聊（网关白名单 + ai-service 游客模式）。
  // 若本地残留无效/过期 token，首次请求 401 → 清除本地 token，降级为游客重试一次。
  // 若会话归属不符（403，如游客会话被登录态续聊、服务端已重新绑定），弃旧会话重建重试一次。
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      await doStream(message, conversationId, token, handlers, signal)
      return
    } catch (err) {
      const e = err as { status?: number; message?: string }
      if (e.status === 401 && token) {
        // 401 = token 无效/过期：清除本地登录态，游客身份重发（常规问题无需登录）
        app.clearToken()
        token = ''
        continue
      }
      if (e.status === 403 && conversationId) {
        // 403 = 无权访问该会话（归属不符）：放弃旧会话，重建新会话重试一次
        conversationId = undefined
        continue
      }
      throw err
    }
  }
}

/** 单次流式请求；前置错误抛 { status, message } 供上层降级/展示 */
async function doStream(
  message: string,
  conversationId: string | undefined,
  token: string,
  handlers: ChatStreamHandlers,
  signal?: AbortSignal
): Promise<void> {
  const resp = await fetch('/api/ai-service/ai/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({ message, conversationId: conversationId || null }),
    signal
  })

  // 前置错误（401/403/429/5xx）：普通 JSON，非 SSE
  if (!resp.ok) {
    let msg = `请求失败（${resp.status}）`
    try {
      const j = await resp.json()
      msg = j?.message || msg
    } catch {
      /* 非 JSON 响应保持默认文案 */
    }
    const err = new Error(msg) as Error & { status?: number }
    err.status = resp.status
    throw err
  }
  if (!resp.body) {
    throw new Error('浏览器不支持流式读取')
  }

  const reader = resp.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let idx = buffer.indexOf('\n\n')
    while (idx >= 0) {
      handleBlock(buffer.slice(0, idx), handlers)
      buffer = buffer.slice(idx + 2)
      idx = buffer.indexOf('\n\n')
    }
  }
  if (buffer.trim()) {
    handleBlock(buffer, handlers)
  }
}

/** 解析单个 SSE 事件块（event: x / data: json） */
function handleBlock(block: string, handlers: ChatStreamHandlers) {
  let event = 'message'
  let data = ''
  for (const line of block.split('\n')) {
    const t = line.trim()
    if (t.startsWith('event:')) event = t.slice(6).trim()
    else if (t.startsWith('data:')) data += t.slice(5).trim()
  }
  if (!data) return
  let ev: ChatStreamEvent
  try {
    ev = JSON.parse(data) as ChatStreamEvent
  } catch {
    return
  }
  if (event === 'delta' || ev.type === 'delta') {
    handlers.onDelta(ev.content || '', ev.conversationId || '')
  } else if (event === 'done' || ev.type === 'done') {
    handlers.onDone(ev)
  } else if (event === 'error' || ev.type === 'error') {
    handlers.onError(ev.content || '服务暂时不可用，请稍后再试')
  }
}
