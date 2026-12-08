<template>
  <div class="c-page">
    <header class="topbar">
      <button class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 18-6-6 6-6"/></svg>
      </button>
      <span class="title">订单详情</span>
      <span class="placeholder"></span>
    </header>

    <div v-if="loading" class="loading">加载中…</div>
    <div v-else-if="!order" class="loading">订单不存在或已删除</div>

    <template v-else>
      <!-- 状态头 -->
      <section class="status-head" :class="'s' + order.orderStatus">
        <div class="big">{{ statusText }}</div>
        <div class="desc">{{ statusDesc }}</div>
      </section>

      <!-- 状态时间线 -->
      <section class="card">
        <div class="timeline">
          <div class="node" :class="{ on: true }"><i></i><span>已下单</span><em>{{ fmtDT(order.createTime) }}</em></div>
          <div class="node" :class="{ on: order.payStatus === 1 }"><i></i><span>已支付</span><em>{{ order.payTime ? fmtDT(order.payTime) : '' }}</em></div>
          <div class="node" :class="{ on: order.orderStatus >= 2 }"><i></i><span>技师接单</span><em></em></div>
          <div class="node" :class="{ on: !!order.completeTime }"><i></i><span>服务完成</span><em>{{ order.completeTime ? fmtDT(order.completeTime) : '' }}</em></div>
          <div class="node" :class="{ on: order.evaluateStatus === 1 }"><i></i><span>评价</span><em></em></div>
        </div>
      </section>

      <!-- 服务信息 -->
      <section class="card">
        <h3 class="sec-title">服务信息</h3>
        <div class="kv"><span>服务项目</span><b>{{ order.serviceName }}（{{ order.durationMin }}分钟）</b></div>
        <div v-if="tech" class="tech-row">
          <img :src="tech.avatar" class="t-avatar" alt="" />
          <div class="t-info">
            <b>{{ tech.nickname || tech.realName }}</b>
            <span v-if="tech.avgScore">★ {{ tech.avgScore.toFixed(1) }} · {{ tech.orderCount ?? 0 }}单</span>
          </div>
        </div>
        <div class="kv"><span>预约时间</span><b>{{ fmtDT(order.bookDate) }} {{ order.bookStart }}–{{ order.bookEnd }}</b></div>
        <div class="kv"><span>上门地址</span><b>{{ order.addressSnapshot }}</b></div>
        <div class="kv"><span>联系人</span><b>{{ order.contactName }} {{ order.contactPhone }}</b></div>
        <div class="kv"><span>订单编号</span><b class="mono">{{ order.orderNo }}</b></div>
      </section>

      <!-- 金额明细 -->
      <section class="card">
        <h3 class="sec-title">金额明细</h3>
        <div class="kv"><span>服务原价</span><b>¥{{ order.totalAmount.toFixed(2) }}</b></div>
        <div class="kv"><span>优惠券</span><b class="minus">-¥{{ order.couponAmount.toFixed(2) }}</b></div>
        <div class="kv"><span>实付金额</span><b class="pay">¥{{ order.payAmount.toFixed(2) }}</b></div>
        <div v-if="order.cancelFee > 0" class="kv"><span>违约金</span><b class="warn">-¥{{ order.cancelFee.toFixed(2) }}</b></div>
        <div v-if="order.refundAmount > 0" class="kv"><span>已退款</span><b class="refund">¥{{ order.refundAmount.toFixed(2) }}</b></div>
      </section>

      <!-- 资金明细（担保流水） -->
      <section v-if="fundFlows.length" class="card">
        <h3 class="sec-title">资金明细</h3>
        <div v-for="f in fundFlows" :key="f.id" class="kv flow-row">
          <span>{{ FUND_FLOW_TYPE_TEXT[f.flowType] }}<em class="flow-time">{{ fmtDT(f.createTime) }}</em></span>
          <b :class="f.flowType === 1 || f.flowType === 2 ? 'pay' : 'refund'">
            {{ f.flowType === 1 ? '+' : '-' }}¥{{ f.amount.toFixed(2) }}
          </b>
        </div>
      </section>

      <!-- 我的评价 -->
      <section v-if="review" class="card">
        <h3 class="sec-title">我的评价</h3>
        <div class="my-review">
          <span class="stars">{{ '★'.repeat(review.score) }}<i>{{ '☆'.repeat(5 - review.score) }}</i></span>
          <p>{{ review.content || '（无文字评价）' }}</p>
          <div v-if="review.imgUrls?.length" class="imgs">
            <img v-for="(u, i) in review.imgUrls" :key="i" :src="u" alt="" />
          </div>
          <span class="rv-time">{{ fmtDT(review.createTime) }}</span>
        </div>
      </section>

      <!-- 退款单状态 -->
      <section v-if="refundApp" class="card">
        <h3 class="sec-title">退款申请</h3>
        <div class="kv"><span>申请金额</span><b>¥{{ refundApp.amount.toFixed(2) }}</b></div>
        <div class="kv"><span>退款状态</span>
          <b :class="refundApp.status === 0 ? 'warn' : refundApp.status === 1 ? 'refund' : 'muted'">
            {{ REFUND_STATUS_TEXT[refundApp.status] ?? '未知' }}
          </b>
        </div>
        <div v-if="refundApp.reason" class="kv"><span>退款理由</span><b class="reason-txt">{{ refundApp.reason }}</b></div>
        <div v-if="refundApp.status === 2 && refundApp.auditRemark" class="kv"><span>驳回原因</span><b class="reason-txt">{{ refundApp.auditRemark }}</b></div>
        <div v-if="refundApp.status !== 0 && refundApp.auditTime" class="kv"><span>处理时间</span><b>{{ fmtDT(refundApp.auditTime) }}</b></div>
      </section>

      <!-- 操作 -->
      <section class="ops">
        <template v-if="order.orderStatus === 0">
          <button class="btn ghost" @click="doCancel">取消订单</button>
          <button class="btn primary" @click="doPay">去支付</button>
        </template>
        <template v-else-if="order.orderStatus === 5">
          <button class="btn primary" @click="openExtend">加钟（追加时长）</button>
        </template>
        <template v-else-if="order.orderStatus === 7">
          <button class="btn primary" @click="openReview">评价技师</button>
          <button v-if="!refundApp || refundApp.status === 2" class="btn ghost" @click="openRefund">申请退款</button>
        </template>
        <template v-else-if="order.orderStatus === 8">
          <button v-if="!refundApp || refundApp.status === 2" class="btn ghost" @click="openRefund">申请退款</button>
        </template>
        <template v-else-if="order.orderStatus === 9">
          <p class="cancel-note">取消原因：{{ order.cancelReason || '用户取消' }}</p>
        </template>
        <template v-else-if="order.orderStatus === 11">
          <p class="cancel-note">该订单已退款</p>
        </template>
      </section>
    </template>

    <!-- 加钟弹窗 -->
    <div v-if="showExtend" class="mask" @click.self="closeExtend">
      <div class="sheet">
        <h3>加钟（{{ order?.serviceName }}）</h3>
        <p class="refund-tip">服务中追加时长，金额按订单单价计算，追加支付。</p>
        <input v-model.number="extendMinutes" type="number" min="15" max="180" step="15" class="review-text"
          placeholder="追加分钟数（15~180）" />
        <div class="sheet-ops">
          <button class="btn ghost" @click="closeExtend">取消</button>
          <button class="btn primary" :disabled="extendSubmitting" @click="doExtend">
            {{ extendSubmitting ? '提交中…' : '加钟并支付' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 退款申请弹窗 -->
    <div v-if="showRefund" class="mask" @click.self="showRefund = false">
      <div class="sheet">
        <h3>申请退款</h3>
        <p class="refund-tip">服务已完成，如对服务不满意可申请退款，平台将在审核通过后退还实付金额 ¥{{ order?.payAmount.toFixed(2) }}。</p>
        <textarea v-model="refundReason" class="review-text" placeholder="请填写退款理由（必填）" maxlength="500" rows="3"></textarea>
        <div class="sheet-ops">
          <button class="btn ghost" @click="showRefund = false">取消</button>
          <button class="btn primary" :disabled="refundSubmitting || !refundReason.trim()" @click="doRefund">
            {{ refundSubmitting ? '提交中…' : '提交申请' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 评价弹窗 -->
    <div v-if="showReview" class="mask" @click.self="showReview = false">
      <div class="sheet">
        <h3>评价技师</h3>
        <div class="star-row">
          <span v-for="i in 5" :key="i" class="star" :class="{ on: i <= reviewScore }" @click="reviewScore = i">{{ i <= reviewScore ? '★' : '☆' }}</span>
          <span class="score-label">{{ scoreLabel }}</span>
        </div>
        <textarea v-model="reviewContent" class="review-text" placeholder="分享您的服务体验，帮助更多用户选择（选填）" maxlength="500" rows="3"></textarea>
        <div class="upload-row">
          <label v-for="(u, i) in reviewImgs" :key="i" class="up-item">
            <img :src="u" alt="" />
            <i class="del" @click.prevent="reviewImgs.splice(i, 1)">×</i>
          </label>
          <label v-if="reviewImgs.length < 9" class="up-add">
            <input type="file" accept="image/*" multiple hidden @change="onPickImgs" />
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 5v14M5 12h14"/></svg>
          </label>
        </div>
        <label class="anon"><input type="checkbox" v-model="reviewAnon" /> 匿名评价（技师不显示您的昵称）</label>
        <div class="sheet-ops">
          <button class="btn ghost" @click="showReview = false">取消</button>
          <button class="btn primary" :disabled="reviewSubmitting" @click="doReview">{{ reviewSubmitting ? '提交中…' : '提交评价' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchClientOrder } from '@/api/client'
import { payAck, cancelOrder, extendOrder, submitReview, fetchOrderReview, uploadImage, fetchFundFlows, applyRefund, fetchRefundApplication, FUND_FLOW_TYPE_TEXT, REFUND_STATUS_TEXT, ORDER_STATUS_TEXT, type OrderDTO, type ReviewItem, type FundFlow, type RefundApplication } from '@/api/order'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)

const loading = ref(true)
const order = ref<OrderDTO | null>(null)
const tech = ref<{ avatar?: string; nickname?: string; realName?: string; avgScore?: number; orderCount?: number } | null>(null)
const review = ref<ReviewItem | null>(null)
const fundFlows = ref<FundFlow[]>([])
const refundApp = ref<RefundApplication | null>(null)

const showReview = ref(false)
const reviewScore = ref(5)
const reviewContent = ref('')
const reviewImgs = ref<string[]>([])
const reviewAnon = ref(false)
const reviewSubmitting = ref(false)

const showRefund = ref(false)
const refundReason = ref('')
const refundSubmitting = ref(false)

const statusText = computed(() => ORDER_STATUS_TEXT[order.value?.orderStatus ?? -1] ?? '未知状态')
const statusDesc = computed(() => {
  const s = order.value?.orderStatus
  if (s === 0) return '请尽快完成支付，超时未支付将自动取消'
  if (s === 1) return '平台正在为您匹配附近的空闲技师'
  if (s === 2) return '技师已接单，将按预约时间上门'
  if (s === 3) return '技师已出发，请注意接听电话'
  if (s === 4) return '技师已到达，请准备服务'
  if (s === 5) return '技师正在为您服务中'
  if (s === 7) return '服务已完成，期待您的评价'
  if (s === 8) return '感谢您的评价，欢迎再次预约'
  if (s === 9) return '订单已取消'
  return ''
})
const scoreLabel = computed(() => ['很差', '较差', '一般', '满意', '非常满意'][reviewScore.value - 1])

function fmtDT(v?: string) {
  if (!v) return ''
  return v.replace('T', ' ').slice(0, 16)
}

async function refresh() {
  loading.value = true
  try {
    const d = await fetchClientOrder(id)
    order.value = d.order
    tech.value = d.technician
    try {
      review.value = await fetchOrderReview(id)
    } catch { /* 未评价返回 null 或异常均可忽略 */ }
    try {
      fundFlows.value = await fetchFundFlows(id)
    } catch { /* 资金流水加载失败不阻塞详情 */ }
    try {
      refundApp.value = await fetchRefundApplication(id)
    } catch { /* 退款单加载失败不阻塞详情 */ }
  } catch (e) {
    // 401/403 由拦截器处理
  } finally {
    loading.value = false
  }
}

async function doPay() {
  if (!confirm('模拟微信支付：确认支付 ¥' + order.value!.payAmount.toFixed(2) + ' 吗？')) return
  try {
    await payAck(id)
    await refresh()
  } catch (e) {
    alert((e as Error).message || '支付失败')
  }
}

async function doCancel() {
  const reason = prompt('请输入取消原因（选填）', '')
  if (reason === null) return
  try {
    await cancelOrder(id, reason || '用户取消')
    await refresh()
  } catch (e) {
    alert((e as Error).message || '取消失败')
  }
}

// ---------- 加钟：服务中追加时长（C 端发起：生成子单 → 模拟支付） ----------
const showExtend = ref(false)
const extendMinutes = ref(30)
const extendSubmitting = ref(false)

function openExtend() {
  extendMinutes.value = 30
  showExtend.value = true
}

function closeExtend() {
  showExtend.value = false
}

async function doExtend() {
  if (!extendMinutes.value || extendMinutes.value < 15 || extendMinutes.value > 180) {
    alert('加钟时长需在 15~180 分钟之间')
    return
  }
  if (!confirm('模拟微信支付：确认加钟 ' + extendMinutes.value + ' 分钟吗？')) return
  extendSubmitting.value = true
  try {
    const child = await extendOrder(id, extendMinutes.value)
    // 生成加钟子订单后模拟支付
    await payAck(child.id)
    closeExtend()
    await refresh()
  } catch (e) {
    alert((e as Error).message || '加钟失败')
  } finally {
    extendSubmitting.value = false
  }
}

function openReview() {
  reviewScore.value = 5
  reviewContent.value = ''
  reviewImgs.value = []
  reviewAnon.value = false
  showReview.value = true
}

async function onPickImgs(e: Event) {
  const files = (e.target as HTMLInputElement).files
  if (!files) return
  for (const f of Array.from(files).slice(0, 9 - reviewImgs.value.length)) {
    try {
      const res = await uploadImage(f)
      reviewImgs.value.push(res.url)
    } catch (err) {
      alert((err as Error).message || '图片上传失败')
      break
    }
  }
  ;(e.target as HTMLInputElement).value = ''
}

async function doReview() {
  reviewSubmitting.value = true
  try {
    await submitReview(id, {
      score: reviewScore.value,
      content: reviewContent.value.trim() || undefined,
      imgUrls: reviewImgs.value,
      isAnonymous: reviewAnon.value ? 1 : 0
    })
    showReview.value = false
    await refresh()
  } catch (e) {
    alert((e as Error).message || '评价提交失败')
  } finally {
    reviewSubmitting.value = false
  }
}

function openRefund() {
  refundReason.value = ''
  showRefund.value = true
}

async function doRefund() {
  refundSubmitting.value = true
  try {
    await applyRefund(id, { reason: refundReason.value.trim() })
    showRefund.value = false
    await refresh()
  } catch (e) {
    alert((e as Error).message || '退款申请提交失败')
  } finally {
    refundSubmitting.value = false
  }
}

onMounted(refresh)
</script>

<style scoped>
.c-page { --brand: #0fa36b; --bg: #f5f6f7; max-width: 520px; margin: 0 auto; min-height: 100vh; background: var(--bg); color: #1b2a24; padding-bottom: 96px; }
.topbar { position: sticky; top: 0; z-index: 20; display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; background: #fff; border-bottom: 1px solid #eef1ef; }
.back { width: 26px; height: 26px; background: none; border: none; color: #1b2a24; cursor: pointer; }
.title { font-size: 16px; font-weight: 600; }
.placeholder { width: 26px; }
.loading { padding: 60px 0; text-align: center; color: #8a9690; }

/* 状态头 */
.status-head { padding: 22px 18px 18px; color: #fff; }
.status-head .big { font-size: 21px; font-weight: 700; }
.status-head .desc { font-size: 13px; opacity: 0.85; margin-top: 5px; }
.status-head.s0, .status-head.s1 { background: linear-gradient(135deg, #ff9a56, #ff7a45); }
.status-head.s2, .status-head.s3, .status-head.s4, .status-head.s5 { background: linear-gradient(135deg, #0fa36b, #0b7a4b); }
.status-head.s7 { background: linear-gradient(135deg, #4aa3df, #2d8ec7); }
.status-head.s8 { background: linear-gradient(135deg, #67a56b, #4d8a52); }
.status-head.s9 { background: linear-gradient(135deg, #9aa5a0, #7d8a85); }
.status-head.s11 { background: linear-gradient(135deg, #b08fd9, #8d6cc4); }

/* 时间线 */
.card { background: #fff; margin: 10px 12px; border-radius: 12px; padding: 14px; }
.sec-title { font-size: 14px; font-weight: 600; margin: 0 0 12px; }
.timeline { display: flex; justify-content: space-between; padding: 4px 0; }
.node { flex: 1; text-align: center; position: relative; }
.node::before { content: ''; position: absolute; top: 6px; left: 0; right: 50%; height: 2px; background: #e4e9e6; }
.node:first-child::before { display: none; }
.node.on::before { background: var(--brand); }
.node i { display: inline-block; width: 12px; height: 12px; border-radius: 50%; background: #e4e9e6; position: relative; z-index: 1; }
.node.on i { background: var(--brand); }
.node span { display: block; font-size: 11px; color: #8a9690; margin-top: 4px; }
.node.on span { color: #1b2a24; font-weight: 600; }
.node em { display: block; font-size: 10px; color: #b5bdb9; font-style: normal; margin-top: 2px; }

/* 信息 */
.kv { display: flex; justify-content: space-between; gap: 12px; padding: 8px 0; border-bottom: 1px solid #f4f6f5; }
.kv:last-child { border-bottom: none; }
.kv span { font-size: 13px; color: #8a9690; flex: 0 0 auto; }
.kv b { font-size: 13px; font-weight: 500; text-align: right; word-break: break-all; }
.kv b.pay { color: #ff5a3c; font-size: 15px; font-weight: 700; }
.kv b.minus { color: #ff7a45; }
.kv b.warn { color: #ff7a45; }
.kv b.refund { color: var(--brand); }
.kv.flow-row { display: flex; justify-content: space-between; align-items: center; padding: 8px 0; }
.flow-time { color: #a8b3ad; font-size: 12px; font-style: normal; margin-left: 8px; }
.mono { font-family: Consolas, monospace; font-size: 12px !important; }
.tech-row { display: flex; align-items: center; gap: 10px; padding: 10px 0; border-bottom: 1px solid #f4f6f5; }
.t-avatar { width: 42px; height: 42px; border-radius: 50%; object-fit: cover; background: #eef1ef; }
.t-info { display: flex; flex-direction: column; gap: 2px; }
.t-info b { font-size: 14px; }
.t-info span { font-size: 12px; color: #8a9690; }

/* 评价展示 */
.my-review .stars { font-size: 18px; color: #ff8f1f; }
.my-review .stars i { color: #d8ddda; font-style: normal; }
.my-review p { font-size: 14px; color: #44534c; margin: 8px 0; line-height: 1.6; }
.imgs { display: flex; gap: 8px; flex-wrap: wrap; }
.imgs img { width: 72px; height: 72px; border-radius: 8px; object-fit: cover; }
.rv-time { font-size: 11px; color: #b5bdb9; margin-top: 8px; display: block; }

/* 操作 */
.ops { display: flex; gap: 12px; justify-content: center; padding: 14px 16px; }
.cancel-note { font-size: 13px; color: #8a9690; }
.refund-tip { font-size: 13px; color: #8a9690; line-height: 1.6; margin: 0 0 4px; }
.kv b.muted { color: #8a9690; }
.reason-txt { font-weight: 400; text-align: left; }
.kv b.warn { color: #ff7a45; }
.btn { border: none; border-radius: 22px; padding: 11px 40px; font-size: 14px; cursor: pointer; }
.btn.primary { background: var(--brand); color: #fff; font-weight: 600; }
.btn.ghost { background: #fff; color: #44534c; border: 1px solid #d5dcd8; }
.btn.primary:disabled { opacity: 0.6; cursor: not-allowed; }

/* 评价弹窗 */
.mask { position: fixed; inset: 0; background: rgba(15, 25, 20, 0.45); display: flex; align-items: flex-end; justify-content: center; z-index: 50; }
.sheet { width: 100%; max-width: 520px; background: #fff; border-radius: 16px 16px 0 0; padding: 18px 18px calc(18px + env(safe-area-inset-bottom)); }
.sheet h3 { font-size: 16px; text-align: center; margin: 0 0 14px; }
.star-row { display: flex; justify-content: center; gap: 10px; align-items: center; }
.star { font-size: 32px; color: #d8ddda; cursor: pointer; line-height: 1; }
.star.on { color: #ff8f1f; }
.score-label { font-size: 13px; color: #8a9690; margin-left: 8px; }
.review-text { width: 100%; border: 1px solid #e6eae8; border-radius: 10px; padding: 10px; font-size: 14px; margin-top: 14px; resize: none; outline: none; box-sizing: border-box; }
.upload-row { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }
.up-item { position: relative; width: 72px; height: 72px; }
.up-item img { width: 100%; height: 100%; border-radius: 8px; object-fit: cover; }
.up-item .del { position: absolute; top: -6px; right: -6px; width: 18px; height: 18px; border-radius: 50%; background: rgba(0, 0, 0, 0.55); color: #fff; font-style: normal; font-size: 13px; line-height: 18px; text-align: center; cursor: pointer; }
.up-add { width: 72px; height: 72px; border: 1.5px dashed #d5dcd8; border-radius: 8px; display: flex; align-items: center; justify-content: center; color: #b5bdb9; cursor: pointer; }
.up-add svg { width: 26px; height: 26px; }
.anon { display: flex; align-items: center; gap: 6px; font-size: 13px; color: #8a9690; margin-top: 12px; }
.anon input { accent-color: var(--brand); }
.sheet-ops { display: flex; gap: 12px; margin-top: 16px; }
.sheet-ops .btn { flex: 1; padding: 12px 0; }
</style>
