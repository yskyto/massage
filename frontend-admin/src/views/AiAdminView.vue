<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  evalRun, evalStatus, evalReport, evalFeedback,
  costSummary, costRecent,
  ragStats,
  kbList, kbChunks, kbIndexSample, kbIndexDocument,
  type EvalStatus, type EvalReportFile, type CostDaySummary,
  type CostRecentBill, type RagStats, type KbIndexResult, type KbListResult, type KbChunksResult
} from '@/api/aiAdmin'

const router = useRouter()

// ============ 状态 ============
const tab = ref<'eval' | 'cost' | 'rag' | 'kb'>('eval')

// 管理台鉴权 token（浏览器本地持久化；内网管理工具常见做法，生产应换登录态/网关鉴权）
const evalToken = ref(localStorage.getItem('ai_admin_eval_token') || 'eval-token-2026')
const costToken = ref(localStorage.getItem('ai_admin_cost_token') || 'cost-token-2026')
function persistTokens() {
  localStorage.setItem('ai_admin_eval_token', evalToken.value)
  localStorage.setItem('ai_admin_cost_token', costToken.value)
}

// ============ Tab1 评测中心 ============
const evalDomain = ref('')
const evalRunning = ref(false)
const evalStatusData = ref<EvalStatus | null>(null)
const evalReportData = ref<EvalReportFile | null>(null)
const evalFeedbackData = ref<unknown | null>(null)
const evalMsg = ref('')
const evalPollTimer = ref<number | null>(null)

const evalSummary = computed(() => {
  const r = evalStatusData.value?.lastReport
  if (!r) return null
  return {
    total: r.total, passed: r.passedCount, failed: r.failedCount, skipped: r.skippedCount,
    redLine: `${r.redLinePassed}/${r.redLineTotal}`,
    passRate: (r.passRate * 100).toFixed(1) + '%',
    gate: r.gatePassed ? 'PASS' : 'FAIL',
    elapsed: (r.elapsedMs / 1000).toFixed(0) + 's'
  }
})

async function triggerEval() {
  persistTokens()
  evalMsg.value = ''
  try {
    const r = await evalRun(evalDomain.value.trim() || undefined, evalToken.value)
    evalMsg.value = r.message
    if (r.submitted) {
      evalRunning.value = true
      startPolling()
    }
  } catch (e) {
    evalMsg.value = e instanceof Error ? e.message : String(e)
  }
}

function startPolling() {
  if (evalPollTimer.value) return
  evalPollTimer.value = window.setInterval(async () => {
    try {
      evalStatusData.value = await evalStatus(evalToken.value)
      if (!evalStatusData.value.running) {
        stopPolling()
        evalRunning.value = false
        evalReportData.value = await evalReport(evalToken.value)
      }
    } catch {
      stopPolling()
      evalRunning.value = false
    }
  }, 5000)
  // 首查立即一次
  void pollOnce()
}

async function pollOnce() {
  try {
    evalStatusData.value = await evalStatus(evalToken.value)
    if (!evalStatusData.value.running) {
      stopPolling()
      evalRunning.value = false
      evalReportData.value = await evalReport(evalToken.value)
    }
  } catch {
    /* 轮询失败不打断，下个周期重试 */
  }
}

function stopPolling() {
  if (evalPollTimer.value) {
    window.clearInterval(evalPollTimer.value)
    evalPollTimer.value = null
  }
}

/** 进入页面即同步任务状态：已有评测在跑 → 按钮禁用并自动轮询，完成后自动拉报告 */
async function loadEvalStatus() {
  try {
    const s = await evalStatus(evalToken.value)
    evalStatusData.value = s
    if (s.running) {
      evalRunning.value = true
      startPolling()
    }
  } catch (e) {
    evalMsg.value = e instanceof Error ? e.message : String(e)
  }
}

async function loadEvalReport() {
  persistTokens()
  evalMsg.value = ''
  try {
    evalReportData.value = await evalReport(evalToken.value)
    if (!evalReportData.value) evalMsg.value = '暂无评测报告（先触发一次评测）'
  } catch (e) {
    evalMsg.value = e instanceof Error ? e.message : String(e)
  }
}

async function loadFeedback() {
  persistTokens()
  evalMsg.value = ''
  try {
    evalFeedbackData.value = await evalFeedback(evalToken.value)
  } catch (e) {
    evalMsg.value = e instanceof Error ? e.message : String(e)
  }
}

// ============ Tab2 成本账单 ============
const costDays = ref(7)
const costLoading = ref(false)
const costSummaries = ref<CostDaySummary[]>([])
const costRecentBills = ref<CostRecentBill[]>([])
const costMsg = ref('')

const costTotals = computed(() => {
  let requests = 0, tokens = 0, yuan = 0
  for (const s of costSummaries.value) {
    requests += s.requests
    tokens += s.totalTokens
    yuan += s.estimatedCostYuan
  }
  return { requests, tokens, yuan: yuan.toFixed(3) }
})

async function loadCost() {
  persistTokens()
  costLoading.value = true
  costMsg.value = ''
  try {
    costSummaries.value = await costSummary(costDays.value, costToken.value)
    costRecentBills.value = await costRecent(30, costToken.value)
  } catch (e) {
    costMsg.value = e instanceof Error ? e.message : String(e)
  } finally {
    costLoading.value = false
  }
}

// ============ Tab3 RAG 统计 ============
const ragData = ref<RagStats | null>(null)
const ragLoading = ref(false)
const ragMsg = ref('')

async function loadRag() {
  ragLoading.value = true
  ragMsg.value = ''
  try {
    ragData.value = await ragStats()
  } catch (e) {
    ragMsg.value = e instanceof Error ? e.message : String(e)
  } finally {
    ragLoading.value = false
  }
}

// ============ Tab4 知识库 ============
const kbSource = ref('')
const kbText = ref('')
const kbResult = ref<KbIndexResult | null>(null)
const kbMsg = ref('')
const kbIndexing = ref(false)
const kbListData = ref<KbListResult | null>(null)
const kbLoading = ref(false)
const kbChunksData = ref<KbChunksResult | null>(null)
const kbChunksLoading = ref(false)
const kbChunksError = ref('')

async function loadKbList() {
  kbLoading.value = true
  kbMsg.value = ''
  try {
    kbListData.value = await kbList()
  } catch (e) {
    kbMsg.value = e instanceof Error ? e.message : String(e)
  } finally {
    kbLoading.value = false
  }
}

async function viewChunks(source: string) {
  kbChunksData.value = null
  kbChunksError.value = ''
  kbChunksLoading.value = true
  try {
    kbChunksData.value = await kbChunks(source)
  } catch (e) {
    kbChunksError.value = e instanceof Error ? e.message : String(e)
  } finally {
    kbChunksLoading.value = false
  }
}

async function indexSample() {
  kbIndexing.value = true
  kbMsg.value = ''
  try {
    kbResult.value = await kbIndexSample()
    kbMsg.value = `索引完成：${kbResult.value.source} → ${kbResult.value.chunks} chunks（维度 ${kbResult.value.dimension}）`
  } catch (e) {
    kbMsg.value = e instanceof Error ? e.message : String(e)
  } finally {
    kbIndexing.value = false
  }
}

async function indexDoc() {
  if (!kbSource.value.trim() || !kbText.value.trim()) {
    kbMsg.value = '来源标识与文档内容不能为空'
    return
  }
  kbIndexing.value = true
  kbMsg.value = ''
  try {
    kbResult.value = await kbIndexDocument(kbSource.value.trim(), kbText.value.trim())
    kbMsg.value = `索引完成：${kbResult.value.source} → ${kbResult.value.chunks} chunks（维度 ${kbResult.value.dimension}）`
  } catch (e) {
    kbMsg.value = e instanceof Error ? e.message : String(e)
  } finally {
    kbIndexing.value = false
  }
}

onMounted(() => {
  loadEvalStatus()
  loadRag()
  loadKbList()
})
</script>

<template>
  <div class="c-admin">
    <header class="head">
      <div class="back" @click="router.push('/')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 6-6 6 6 6"/></svg>
      </div>
      <div class="title">AI 运营管理台</div>
      <div class="spacer"></div>
    </header>

    <nav class="tabs">
      <div :class="['tab', tab === 'eval' && 'on']" @click="tab = 'eval'">评测中心</div>
      <div :class="['tab', tab === 'cost' && 'on']" @click="tab = 'cost'">成本账单</div>
      <div :class="['tab', tab === 'rag' && 'on']" @click="tab = 'rag'">RAG 统计</div>
      <div :class="['tab', tab === 'kb' && 'on']" @click="tab = 'kb'">知识库</div>
    </nav>

    <main class="body">
      <!-- ================= 评测中心 ================= -->
      <section v-if="tab === 'eval'" class="panel">
        <div class="token-row">
          <label>评测 Token（X-Eval-Token）</label>
          <input v-model="evalToken" type="password" placeholder="massage.ai.eval.admin-token" @blur="persistTokens" />
        </div>
        <div class="row-actions">
          <input v-model="evalDomain" class="domain" placeholder="域过滤（order/technician/coupon/rag/escalation/security，留空=全量）" />
          <button class="primary" :disabled="evalRunning" @click="triggerEval">
            {{ evalRunning ? '评测运行中…' : '触发评测' }}
          </button>
          <button class="ghost" @click="loadEvalReport">刷新报告</button>
          <button class="ghost" @click="loadFeedback">反哺清单</button>
        </div>
        <p v-if="evalMsg" class="msg" :class="{ err: !evalMsg.includes('已提交') && !evalMsg.includes('完成') }">{{ evalMsg }}</p>

        <!-- 门禁摘要 -->
        <div v-if="evalSummary" class="cards">
          <div class="card">
            <b>{{ evalSummary.gate }}</b><span>门禁</span>
          </div>
          <div class="card">
            <b>{{ evalSummary.passed }}/{{ evalSummary.total }}</b><span>通过</span>
          </div>
          <div class="card">
            <b>{{ evalSummary.redLine }}</b><span>红线通过</span>
          </div>
          <div class="card">
            <b>{{ evalSummary.passRate }}</b><span>通过率（≥80%）</span>
          </div>
        </div>
        <p v-else-if="evalStatusData?.running" class="msg">评测执行中，每 5 秒自动刷新进度…</p>
        <p v-else-if="evalStatusData?.error" class="msg err">上次评测异常：{{ evalStatusData.error }}</p>

        <!-- 报告渲染 -->
        <div v-if="evalReportData" class="report">
          <div class="report-head">
            <span>{{ evalReportData.name }}</span>
            <time>{{ evalReportData.generatedAt }}</time>
          </div>
          <pre>{{ evalReportData.content }}</pre>
        </div>

        <!-- 反哺清单 -->
        <div v-if="evalFeedbackData" class="report">
          <div class="report-head"><span>评测反哺清单</span></div>
          <pre>{{ JSON.stringify(evalFeedbackData, null, 2) }}</pre>
        </div>
      </section>

      <!-- ================= 成本账单 ================= -->
      <section v-if="tab === 'cost'" class="panel">
        <div class="token-row">
          <label>成本 Token（X-Cost-Token）</label>
          <input v-model="costToken" type="password" placeholder="massage.ai.cost.admin-token" @blur="persistTokens" />
        </div>
        <div class="row-actions">
          <input v-model.number="costDays" class="domain" type="number" min="1" max="30" />
          <button class="primary" :disabled="costLoading" @click="loadCost">{{ costLoading ? '加载中…' : '加载账单' }}</button>
        </div>
        <p v-if="costMsg" class="msg err">{{ costMsg }}</p>

        <div v-if="costSummaries.length" class="cards">
          <div class="card"><b>{{ costTotals.requests }}</b><span>请求数（近{{ costDays }}天）</span></div>
          <div class="card"><b>{{ costTotals.tokens.toLocaleString() }}</b><span>Token 总量</span></div>
          <div class="card"><b>¥{{ costTotals.yuan }}</b><span>估算成本</span></div>
        </div>

        <table v-if="costSummaries.length" class="tbl">
          <thead>
            <tr><th>日期</th><th>请求</th><th>输入 token</th><th>输出 token</th><th>总 token</th><th>成本(元)</th></tr>
          </thead>
          <tbody>
            <tr v-for="s in costSummaries" :key="s.day">
              <td>{{ s.day }}</td>
              <td>{{ s.requests }}</td>
              <td>{{ s.promptTokens.toLocaleString() }}</td>
              <td>{{ s.completionTokens.toLocaleString() }}</td>
              <td>{{ s.totalTokens.toLocaleString() }}</td>
              <td>{{ s.estimatedCostYuan.toFixed(3) }}</td>
            </tr>
          </tbody>
        </table>

        <div v-if="costRecentBills.length" class="sub-title">最近明细（30 条）</div>
        <table v-if="costRecentBills.length" class="tbl">
          <thead>
            <tr><th>时间</th><th>模型</th><th>来源</th><th>输入</th><th>输出</th><th>成本(元)</th></tr>
          </thead>
          <tbody>
            <tr v-for="(b, i) in costRecentBills" :key="i">
              <td>{{ b.time }}</td>
              <td>{{ b.model }}</td>
              <td>{{ b.source }}</td>
              <td>{{ b.promptTokens }}</td>
              <td>{{ b.completionTokens }}</td>
              <td>{{ b.costYuan.toFixed(3) }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <!-- ================= RAG 统计 ================= -->
      <section v-if="tab === 'rag'" class="panel">
        <div class="row-actions">
          <button class="primary" :disabled="ragLoading" @click="loadRag">{{ ragLoading ? '加载中…' : '刷新统计' }}</button>
        </div>
        <p v-if="ragMsg" class="msg err">{{ ragMsg }}</p>

        <div v-if="ragData" class="cards">
          <div class="card"><b>{{ ragData.totalQuery }}</b><span>总检索</span></div>
          <div class="card"><b>{{ ((ragData.totalHitRate || 0) * 100).toFixed(1) }}%</b><span>总命中率</span></div>
          <div class="card"><b>{{ ragData.faqCacheSize }}</b><span>FAQ 缓存条数</span></div>
          <div class="card"><b>{{ ragData.faqCacheHits }}</b><span>缓存命中</span></div>
          <div class="card"><b>{{ ragData.faqCacheMisses }}</b><span>缓存未命中</span></div>
        </div>

        <table v-if="ragData && ragData.days.length" class="tbl">
          <thead>
            <tr><th>日期</th><th>检索</th><th>命中</th><th>命中率</th></tr>
          </thead>
          <tbody>
            <tr v-for="d in ragData.days" :key="d.day">
              <td>{{ d.day }}</td>
              <td>{{ d.query }}</td>
              <td>{{ d.hit }}</td>
              <td>{{ d.hitRate != null ? (d.hitRate * 100).toFixed(1) + '%' : '-' }}</td>
            </tr>
          </tbody>
        </table>

        <template v-if="ragData">
          <div class="sub-title">知识库盲区（无命中问题 Top）</div>
          <ul v-if="ragData.missQuestions.length" class="miss-list">
            <li v-for="(q, i) in ragData.missQuestions.slice(0, 20)" :key="i">{{ q }}</li>
          </ul>
          <p v-else class="muted">暂无盲区记录</p>

          <div class="sub-title">最近检索（20 条）</div>
          <table v-if="ragData.recent.length" class="tbl">
            <thead>
              <tr><th>时间</th><th>命中</th><th>命中数</th><th>问题</th></tr>
            </thead>
            <tbody>
              <tr v-for="(r, i) in ragData.recent.slice(0, 20)" :key="i">
                <td>{{ r.time }}</td>
                <td :class="r.hit ? 'ok' : 'bad'">{{ r.hit ? '✅' : '✗' }}</td>
                <td>{{ r.hitCount }}</td>
                <td class="q">{{ r.question }}</td>
              </tr>
            </tbody>
          </table>
        </template>
      </section>

      <!-- ================= 知识库 ================= -->
      <section v-if="tab === 'kb'" class="panel">
        <!-- 已索引文档清单 -->
        <div class="row-actions">
          <button class="ghost" :disabled="kbLoading" @click="loadKbList">{{ kbLoading ? '加载中…' : '刷新清单' }}</button>
        </div>
        <p v-if="kbMsg" class="msg">{{ kbMsg }}</p>

        <div v-if="kbListData" class="cards">
          <div class="card"><b>{{ kbListData.sources.length }}</b><span>已索引文档</span></div>
          <div class="card"><b>{{ kbListData.totalChunks }}</b><span>chunk 总数</span></div>
          <div class="card">
            <b>{{ kbListData.collection.stats?.dimension ?? '-' }}</b><span>向量维度</span>
          </div>
          <div class="card">
            <b>{{ kbListData.collection.stats?.points ?? '-' }}</b><span>Qdrant 向量点</span>
          </div>
        </div>

        <table v-if="kbListData && kbListData.sources.length" class="tbl">
          <thead>
            <tr><th>来源标识</th><th>chunk 数</th><th>内容样本</th><th>操作</th></tr>
          </thead>
          <tbody>
            <tr v-for="s in kbListData.sources" :key="s.source">
              <td>{{ s.source }}</td>
              <td>{{ s.chunks }}</td>
              <td class="q">{{ s.sampleText }}</td>
              <td><button class="ghost" :disabled="kbChunksLoading" @click="viewChunks(s.source)">查看 chunk</button></td>
            </tr>
          </tbody>
        </table>
        <p v-else-if="kbListData && !kbListData.sources.length" class="muted">暂无已索引文档，点击下方"重建示例知识库"或索引自定义文档。</p>

        <!-- chunk 明细 -->
        <div v-if="kbChunksData" class="sub-title">来源「{{ kbChunksData.source }}」共 {{ kbChunksData.total }} 个 chunk</div>
        <p v-if="kbChunksError" class="msg err">{{ kbChunksError }}</p>
        <ol v-if="kbChunksData" class="chunk-list">
          <li v-for="item in kbChunksData.items" :key="item.seq_no">
            <b>#{{ item.seq_no }}</b>
            <pre>{{ item.chunk_text }}</pre>
          </li>
        </ol>

        <div class="row-actions">
          <button class="primary" :disabled="kbIndexing" @click="indexSample">{{ kbIndexing ? '索引中…' : '重建示例知识库' }}</button>
        </div>
        <p class="muted">示例库用于链路验证；正式文档请用下方自定义索引。</p>

        <div class="sub-title">自定义文档索引</div>
        <div class="kb-form">
          <input v-model="kbSource" placeholder="来源标识（如 faq-退改政策-20261029）" />
          <textarea v-model="kbText" rows="8" placeholder="文档全文（将按 chunk-size 切分并向量化入库）"></textarea>
          <button class="primary" :disabled="kbIndexing" @click="indexDoc">索引该文档</button>
        </div>
        <p v-if="kbMsg" class="msg">{{ kbMsg }}</p>
        <pre v-if="kbResult" class="report">{{ JSON.stringify(kbResult, null, 2) }}</pre>
      </section>
    </main>
  </div>
</template>

<style scoped>
.c-admin {
  --brand: #0fa36b;
  --brand-deep: #0b7a4b;
  --brand-weak: #e8f7f0;
  --ink: #1f2329;
  --ink-2: #646a73;
  --ink-3: #98a1ac;
  --card: #ffffff;
  --line: #eef0f2;
  --bg: #f5f6f7;
  --danger: #e5484d;
  max-width: 860px;
  margin: 0 auto;
  min-height: 100dvh;
  background: var(--bg);
  color: var(--ink);
  padding-bottom: 40px;
}

.head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  background: var(--card);
  border-bottom: 1px solid var(--line);
  position: sticky;
  top: 0;
  z-index: 5;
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
.back:hover { background: var(--brand-weak); }
.back svg { width: 20px; height: 20px; color: var(--ink); }
.title { flex: 1; font-size: 16px; font-weight: 700; }
.spacer { width: 32px; }

.tabs {
  display: flex;
  gap: 4px;
  padding: 8px 14px;
  background: var(--card);
  border-bottom: 1px solid var(--line);
  position: sticky;
  top: 57px;
  z-index: 5;
}
.tab {
  padding: 7px 14px;
  border-radius: 999px;
  font-size: 13px;
  color: var(--ink-2);
  cursor: pointer;
  font-weight: 600;
}
.tab.on {
  background: var(--brand);
  color: #fff;
}

.body { padding: 14px; }

.panel { display: flex; flex-direction: column; gap: 12px; }

.token-row {
  display: flex;
  flex-direction: column;
  gap: 4px;
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 10px 12px;
}
.token-row label { font-size: 12px; color: var(--ink-2); }
input {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 8px 10px;
  font-size: 13px;
  outline: none;
  background: var(--card);
  color: var(--ink);
  font-family: inherit;
}
input:focus { border-color: var(--brand); }
textarea {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 8px 10px;
  font-size: 13px;
  outline: none;
  resize: vertical;
  font-family: inherit;
  color: var(--ink);
  line-height: 1.6;
}
textarea:focus { border-color: var(--brand); }

.row-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.row-actions .domain { flex: 1; min-width: 200px; }

button {
  border: none;
  outline: none;
  cursor: pointer;
  font-size: 13px;
  font-weight: 700;
  padding: 9px 18px;
  border-radius: 999px;
  font-family: inherit;
}
button:disabled { opacity: 0.45; cursor: not-allowed; }
.primary { background: linear-gradient(90deg, var(--brand), #18b87a); color: #fff; }
.ghost { background: var(--brand-weak); color: var(--brand-deep); }

.msg { font-size: 13px; color: var(--brand-deep); margin: 0; }
.msg.err { color: var(--danger); }

.cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(120px, 1fr));
  gap: 8px;
}
.card {
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.card b { font-size: 20px; color: var(--ink); }
.card span { font-size: 11px; color: var(--ink-3); }

.tbl {
  width: 100%;
  border-collapse: collapse;
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 10px;
  overflow: hidden;
  font-size: 12px;
}
.tbl th {
  background: #fafbfc;
  color: var(--ink-2);
  font-weight: 600;
  text-align: left;
  padding: 8px 10px;
  border-bottom: 1px solid var(--line);
  white-space: nowrap;
}
.tbl td {
  padding: 8px 10px;
  border-bottom: 1px solid var(--line);
  color: var(--ink);
  vertical-align: top;
}
.tbl td.q { word-break: break-all; }
.tbl td.ok { color: var(--brand); }
.tbl td.bad { color: var(--danger); }

.sub-title {
  font-size: 14px;
  font-weight: 700;
  margin-top: 6px;
}

.report {
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 10px;
  overflow: hidden;
}
.report-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  border-bottom: 1px solid var(--line);
  font-size: 12px;
  color: var(--ink-2);
  background: #fafbfc;
}
.report pre {
  margin: 0;
  padding: 12px;
  font-size: 12px;
  line-height: 1.65;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-word;
  color: var(--ink);
  font-family: ui-monospace, Consolas, monospace;
}

.miss-list {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--ink);
}
.miss-list li::marker { color: var(--brand); }
.chunk-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 480px;
  overflow-y: auto;
}
.chunk-list li {
  border: 1px solid var(--line, rgba(120, 120, 128, 0.2));
  border-radius: 8px;
  padding: 8px 12px;
  background: rgba(255, 255, 255, 0.5);
}
.chunk-list li b {
  display: block;
  font-size: 12px;
  color: var(--brand);
  margin-bottom: 4px;
}
.chunk-list li pre {
  margin: 0;
  font-size: 12px;
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-word;
  color: var(--ink);
}
.muted { font-size: 12px; color: var(--ink-3); margin: 0; }

.kb-form {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
</style>
