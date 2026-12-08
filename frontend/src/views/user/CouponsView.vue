<template>
  <div class="c-page">
    <header class="topbar">
      <button class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 18-6-6 6-6"/></svg>
      </button>
      <span class="title">我的优惠券</span>
      <span class="placeholder"></span>
    </header>

    <nav class="tabs">
      <button v-for="t in tabs" :key="t.key" class="tab" :class="{ on: status === t.key }" @click="status = t.key; load()">
        {{ t.label }}
      </button>
    </nav>

    <div v-if="loading" class="empty">加载中…</div>
    <p v-else-if="error" class="tip">{{ error }}</p>
    <div v-else-if="!list.length" class="empty">{{ status == null ? '还没有优惠券，去领券中心逛逛吧' : '该分类暂无优惠券' }}</div>

    <section v-for="c in list" :key="c.id" class="card ticket">
      <div class="ticket-left">
        <span class="amount">{{ c.couponType === 3 ? `${(c.value * 10).toFixed(1)}折` : `¥${c.value.toFixed(0)}` }}</span>
        <span class="cond">{{ c.threshold > 0 ? `满${c.threshold.toFixed(0)}可用` : '无门槛' }}</span>
      </div>
      <div class="ticket-mid">
        <span class="name">{{ c.name }}</span>
        <span class="meta">{{ COUPON_TYPE_TEXT[c.couponType] }}</span>
        <span class="meta" :class="{ expired: c.status === 2 }">
          {{ c.status === 1 ? `已于 ${fmtD(c.usedTime)} 使用` : c.status === 2 ? '已过期' : `有效期至 ${fmtD(c.validTo)}` }}
        </span>
      </div>
      <div class="ticket-right">
        <span class="badge" :class="'s' + c.status">{{ USER_COUPON_STATUS_TEXT[c.status] }}</span>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { fetchMyCoupons, COUPON_TYPE_TEXT, USER_COUPON_STATUS_TEXT, type UserCoupon } from '@/api/coupons'

const router = useRouter()
const app = useAppStore()
const status = ref<number | undefined>(undefined)
const list = ref<UserCoupon[]>([])
const loading = ref(true)
const error = ref('')
const tabs = [
  { key: undefined as number | undefined, label: '全部' },
  { key: 0, label: '未使用' },
  { key: 1, label: '已使用' },
  { key: 2, label: '已过期' }
]

const fmtD = (t?: string) => (t ? t.replace('T', ' ').slice(0, 16) : '—')

async function load() {
  if (!app.token) {
    router.push({ path: '/user/login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  loading.value = true
  error.value = ''
  try {
    list.value = await fetchMyCoupons(status.value)
  } catch (e) {
    error.value = (e as Error).message || '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.c-page { --brand: #0fa36b; max-width: 520px; margin: 0 auto; min-height: 100vh; background: #f5f6f7; padding-bottom: 24px; }
.topbar { position: sticky; top: 0; z-index: 20; display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; background: #fff; border-bottom: 1px solid #eef1ef; }
.back { width: 26px; height: 26px; background: none; border: none; color: #1b2a24; cursor: pointer; }
.title { font-size: 16px; font-weight: 600; }
.placeholder { width: 26px; }
.tabs { display: flex; background: #fff; border-bottom: 1px solid #eef1ef; padding: 0 12px; }
.tab { flex: 1; padding: 12px 0; border: none; background: none; font-size: 14px; color: #8a9690; border-bottom: 2px solid transparent; cursor: pointer; }
.tab.on { color: var(--brand); font-weight: 600; border-bottom-color: var(--brand); }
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
.meta.expired { color: #b5bdb9; }
.ticket-right { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.badge { font-size: 11px; padding: 3px 8px; border-radius: 20px; background: #f0f0f0; color: #8a9690; }
.badge.s0 { background: #e8f7f0; color: var(--brand); }
.badge.s1 { background: #eef1ef; color: #8a9690; }
.badge.s2 { background: #f5f0f0; color: #b5bdb9; }
</style>
