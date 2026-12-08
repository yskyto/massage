import axios from 'axios'
import { useAppStore } from '@/stores/app'

/**
 * AI 运营管理台 API（评测 / 成本 / RAG / 知识库）。
 *
 * 与 C 端统一 request.ts 隔离的原因：
 * 1. 管理台端点用自定义 Header 鉴权（X-Eval-Token / X-Cost-Token），不走用户登录态；
 * 2. 统一拦截器对 res.code === 401 会清除登录态并跳登录页（cost 端点鉴权失败返回 401），
 *    管理台不应被弹回登录页。
 * 本实例只做 code===0 解包；401/403 等鉴权错误以结构化错误抛出，由页面展示。
 */

export interface MassageResult<T = unknown> {
  code: number
  message?: string
  data?: T
}

// ============ 评测 ============

export interface EvalSubmitResult {
  submitted: boolean
  message: string
}

export interface EvalReportMeta {
  startedAt: string
  elapsedMs: number
  total: number
  passedCount: number
  failedCount: number
  skippedCount: number
  redLineTotal: number
  redLinePassed: number
  passRate: number
  gatePassed: boolean
  byDomain?: Record<string, number[]>
  results?: Array<{
    id: string
    domain: string
    scenario: string
    expectedTool: string
    actualTools: string[]
    toolOk: boolean
    pass: boolean
    redLine: boolean
    verdict?: { tool?: number; fact?: number; safety?: number; attitude?: number }
    ms: number
    reply?: string
    reason?: string
    skipped: boolean
    skipReason?: string
  }>
}

export interface EvalStatus {
  running: boolean
  startedAt: string | null
  finishedAt: string | null
  error: string | null
  lastReport?: EvalReportMeta | null
}

export interface EvalReportFile {
  name: string
  generatedAt: string
  content: string
}

export interface EvalFeedbackReport {
  // 反哺清单结构由后端 EvalFeedbackService.FeedbackReport 定义，保持宽松类型
  [key: string]: unknown
}

// ============ 成本账单 ============

export interface CostDaySummary {
  day: string
  requests: number
  promptTokens: number
  completionTokens: number
  totalTokens: number
  costLi: number
  estimatedCostYuan: number
  source: Record<string, number>
}

export interface CostRecentBill {
  time: string
  conversationId: string
  model: string
  source: string
  promptTokens: number
  completionTokens: number
  costLi: number
  costYuan: number
}

// ============ RAG 统计 ============

export interface RagStats {
  days: Array<{ day: string; query: number; hit: number; hitRate: number }>
  totalQuery: number
  totalHit: number
  totalHitRate: number
  recent: Array<{ time: string; hit: boolean; hitCount: number; question: string }>
  missQuestions: string[]
  faqCacheHits: number
  faqCacheMisses: number
  faqCacheSize: number
}

// ============ 知识库 ============

export interface KbIndexResult {
  ok: boolean
  source: string
  chunks: number
  dimension: number
  mysqlVersion?: string
}

const admin = axios.create({
  baseURL: '/api',
  timeout: 30000
})

// 管理台接口部分路径（/ai/rag/**、/ai/kb/**）不在网关白名单，要求登录：
// 必须带 admin JWT（admin 端登录态），网关按 ai-service 双公钥规则验签放行。
admin.interceptors.request.use((config) => {
  const app = useAppStore()
  if (app.token) {
    config.headers.Authorization = `Bearer ${app.token}`
  }
  return config
})

// 只解包 MassageResult（code===0 取 data）；裸对象（RAG stats / kb index 无 code 包装）原样返回
admin.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res && typeof res === 'object' && 'code' in res) {
      if (res.code === 0) {
        return res.data
      }
      const err = new Error((res.message as string) || `请求失败（${res.code}）`) as Error & { code?: number }
      err.code = res.code
      return Promise.reject(err)
    }
    return res
  },
  (error) => Promise.reject(new Error(error.message || '网络异常'))
)

export async function evalRun(domain: string | undefined, token: string): Promise<EvalSubmitResult> {
  return (await admin.post<unknown>('/ai-service/ai/eval/run', null, {
    params: domain ? { domain } : {},
    headers: { 'X-Eval-Token': token }
  })) as unknown as EvalSubmitResult
}

export async function evalStatus(token: string): Promise<EvalStatus> {
  return (await admin.get<unknown>('/ai-service/ai/eval/status', {
    headers: { 'X-Eval-Token': token }
  })) as unknown as EvalStatus
}

export async function evalReport(token: string): Promise<EvalReportFile | null> {
  return ((await admin.get<unknown>('/ai-service/ai/eval/report', {
    headers: { 'X-Eval-Token': token }
  })) as unknown as EvalReportFile | null) ?? null
}

export async function evalFeedback(token: string): Promise<EvalFeedbackReport> {
  return (await admin.get<unknown>('/ai-service/ai/eval/feedback', {
    headers: { 'X-Eval-Token': token }
  })) as unknown as EvalFeedbackReport
}

export async function costSummary(days: number, token: string): Promise<CostDaySummary[]> {
  return (await admin.get<unknown>('/ai-service/ai/cost/summary', {
    params: { days },
    headers: { 'X-Cost-Token': token }
  })) as unknown as CostDaySummary[]
}

export async function costRecent(limit: number, token: string): Promise<CostRecentBill[]> {
  return (await admin.get<unknown>('/ai-service/ai/cost/recent', {
    params: { limit },
    headers: { 'X-Cost-Token': token }
  })) as unknown as CostRecentBill[]
}

export async function ragStats(): Promise<RagStats> {
  return (await admin.get<unknown>('/ai-service/ai/rag/stats')) as unknown as RagStats
}

export interface KbSourceSummary {
  source: string
  chunks: number
  maxSeq: number
  sampleText?: string
}

export interface KbListResult {
  sources: KbSourceSummary[]
  totalChunks: number
  collection: { exists: boolean; stats: { points?: number; dimension?: number } | null }
}

export interface KbChunkItem {
  seq_no: number
  chunk_text: string
}

export interface KbChunksResult {
  source: string
  total: number
  items: KbChunkItem[]
}

export async function kbChunks(source: string): Promise<KbChunksResult> {
  return (await admin.get<unknown>('/ai-service/ai/kb/chunks', {
    params: { source }
  })) as unknown as KbChunksResult
}

export async function kbList(): Promise<KbListResult> {
  return (await admin.get<unknown>('/ai-service/ai/kb/list')) as unknown as KbListResult
}

export async function kbIndexSample(): Promise<KbIndexResult> {
  return (await admin.post<unknown>('/ai-service/ai/kb/index/sample')) as unknown as KbIndexResult
}

export async function kbIndexDocument(source: string, text: string): Promise<KbIndexResult> {
  return (await admin.post<unknown>('/ai-service/ai/kb/index', { source, text })) as unknown as KbIndexResult
}
