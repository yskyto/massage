<template>
  <div class="c-page">
    <header class="topbar">
      <button class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 18-6-6 6-6"/></svg>
      </button>
      <span class="title">领券中心</span>
      <span class="placeholder"></span>
    </header>

    <div v-if="loading" class="empty">加载中…</div>
    <p v-else-if="error" class="tip">{{ error }}</p>
    <div v-else-if="!list.length" class="empty">暂时没有可领取的优惠券</div>

    <section v-for="c in list" :key="c.id" class="card ticket" :class="{ got: claimedIds.has(c.id) }">
      <div class="ticket-left">
        <span class="amount">{{ c.couponType === 3 ? `${(c.value * 10).toFixed(1)}折` : `¥${c.value.toFixed(0)}` }}</span>
        <span class="cond">{{ c.threshold > 0 ? `满${c.threshold.toFixed(0)}可用` : '无门槛' }}</span>
      </div>
      <div class="ticket-mid">
        <span class="name">{{ c.name }}</span>
        <span class="meta">{{ COUPON_TYPE_TEXT[c.couponType] }} · 每人限领{{ c.perUserLimit }}张</span>
        <span class="meta">有效期至 {{ fmtD(c.validTo) }}</span>
      </div>
      <div class="ticket-right">
        <button class="btn" :disabled="claiming === c.id || claimedIds.has(c.id)" @click="claim(c)">
          {{ claimedIds.has(c.id) ? '已领取' : claiming === c.id ? '领取中…' : '领取' }}
        </button>
        <span v-if="c.totalCount > 0 && (c.claimedCount ?? 0) >= c.totalCount" class="soldout">已抢光</span>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { fetchClaimableCoupons, claimCoupon, COUPON_TYPE_TEXT, type CouponTemplate } from '@/api/coupons'

const router = useRouter()
const app = useAppStore()
const list = ref<CouponTemplate[]>([])
const claimedIds = ref<Set<number>>(new Set())
const loading = ref(true)
const error = ref('')
const claiming = ref<number | null>(null)

const fmtD = (t?: string) => (t ? t.replace('T', ' ').slice(0, 16) : '—')

async function claim(c: CouponTemplate) {
  if (!app.token) {
    router.push({ path: '/user/login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  claiming.value = c.id
  error.value = ''
  try {
    await claimCoupon(c.id)
    claimedIds.value.add(c.id)
  } catch (e) {
    error.value = (e as Error).message || '领取失败'
  } finally {
    claiming.value = null
  }
}

onMounted(async () => {
  try {
    list.value = await fetchClaimableCoupons()
  } catch (e) {
    error.value = (e as Error).message || '加载失败'
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.c-page { --brand: #0fa36b; max-width: 520px; margin: 0 auto; min-height: 100vh; background: #f5f6f7; padding-bottom: 24px; }
.topbar { position: sticky; top: 0; z-index: 20; display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; background: #fff; border-bottom: 1px solid #eef1ef; }
.back { width: 26px; height: 26px; background: none; border: none; color: #1b2a24; cursor: pointer; }
.title { font-size: 16px; font-weight: 600; }
.placeholder { width: 26px; }
.empty { padding: 60px 0; text-align: center; color: #8a9690; font-size: 13px; }
.tip { text-align: center; color: #ff5a3c; font-size: 13px; margin: 10px 12px; }
.card { background: #fff; margin: 10px 12px; border-radius: 12px; padding: 14px; }
.ticket { display: flex; align-items: center; gap: 12px; }
.ticket-left { flex: 0 0 92px; display: flex; flex-direction: column; align-items: center; gap: 2px; border-right: 1px dashed #e2e7e4; padding-right: 12px; }
.amount { font-size: 20px; font-weight: 700; color: #ff5a3c; }
.cond { font-size: 11px; color: #8a9690; }
.ticket-mid { flex: 1; display: flex; flex-direction: column; gap: 3px; }
.name { font-size: 14px; font-weight: 600; }
.meta { font-size: 11px; color: #8a9690; }
.ticket-right { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.btn { border: none; background: var(--brand); color: #fff; font-size: 13px; font-weight: 600; padding: 8px 18px; border-radius: 20px; cursor: pointer; }
.btn:disabled { opacity: 0.5; cursor: not-allowed; }
.ticket.got { opacity: 0.7; }
.soldout { font-size: 11px; color: #ff5a3c; }
</style>
