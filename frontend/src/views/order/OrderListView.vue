<template>
  <div class="c-page">
    <header class="topbar">
      <button class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 18-6-6 6-6"/></svg>
      </button>
      <span class="title">我的订单</span>
      <span class="placeholder"></span>
    </header>

    <!-- 状态 Tab -->
    <nav class="tabs">
      <div v-for="t in tabs" :key="t.value" class="tab" :class="{ on: tab === t.value }" @click="switchTab(t.value)">
        {{ t.label }}
      </div>
    </nav>

    <div v-if="loading" class="loading">加载中…</div>
    <div v-else-if="!orders.length" class="empty">
      <p>暂无相关订单</p>
      <button class="btn" @click="router.push('/technicians')">去预约</button>
    </div>

    <div v-else class="list">
      <div v-for="row in orders" :key="row.order.id" class="order-card" @click="router.push(`/orders/${row.order.id}`)">
        <div class="row1">
          <span class="svc">{{ row.order.serviceName }}</span>
          <span class="status" :class="statusCls(row.order.orderStatus)">{{ ORDER_STATUS_TEXT[row.order.orderStatus] ?? '未知' }}</span>
        </div>
        <div class="row2">
          <template v-if="row.technician">
            <img :src="row.technician.avatar" class="t-avatar" alt="" />
            <span class="t-name">{{ row.technician.nickname || row.technician.realName }}</span>
          </template>
          <span v-else class="t-name muted">智能派单 · 等待接单</span>
          <span class="book-time">{{ fmtTime(row.order.bookDate, row.order.bookStart) }}</span>
        </div>
        <div class="row3">
          <span class="amount-label">实付</span>
          <span class="amount">¥{{ row.order.payAmount.toFixed(0) }}</span>
        </div>
      </div>
      <p v-if="!hasMore && orders.length >= 10" class="end-tip">没有更多了</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { fetchMyOrders, ORDER_STATUS_TEXT, type MineOrderVO } from '@/api/order'

const router = useRouter()
const app = useAppStore()

const tabs: { label: string; value: number | '' }[] = [
  { label: '全部', value: '' },
  { label: '待支付', value: 0 },
  { label: '进行中', value: 1 },
  { label: '待评价', value: 7 },
  { label: '已完成', value: 8 },
  { label: '已取消', value: 9 }
]

const tab = ref<number | ''>('')
const orders = ref<MineOrderVO[]>([])
const loading = ref(true)
const page = ref(1)
const hasMore = ref(false)

function statusCls(s: number) {
  if (s === 0 || s === 1) return 'warn'
  if (s >= 2 && s <= 5) return 'run'
  if (s === 7) return 'warn'
  if (s === 8) return 'done'
  return 'muted'
}

function fmtTime(date: string, start: string) {
  return `${date.slice(5)} ${start}`
}

async function load(reset = true) {
  if (reset) { page.value = 1; orders.value = [] }
  if (!app.token) {
    router.push({ path: '/user/login', query: { redirect: '/orders' } })
    return
  }
  loading.value = true
  try {
    const res = await fetchMyOrders({
      orderStatus: typeof tab.value === 'number' ? tab.value : undefined,
      page: page.value,
      size: 10
    })
    orders.value = reset ? (res.list ?? []) : [...orders.value, ...(res.list ?? [])]
    hasMore.value = (res.total ?? 0) > page.value * 10
  } catch (e) {
    // 401 由拦截器统一处理
  } finally {
    loading.value = false
  }
}

function switchTab(v: number | '') {
  tab.value = v
  load(true)
}

onMounted(() => load(true))
</script>

<style scoped>
.c-page { --brand: #0fa36b; --bg: #f5f6f7; max-width: 520px; margin: 0 auto; min-height: 100vh; background: var(--bg); color: #1b2a24; }
.topbar { position: sticky; top: 0; z-index: 20; display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; background: #fff; border-bottom: 1px solid #eef1ef; }
.back { width: 26px; height: 26px; background: none; border: none; color: #1b2a24; cursor: pointer; }
.title { font-size: 16px; font-weight: 600; }
.placeholder { width: 26px; }

.tabs { display: flex; gap: 4px; padding: 10px 12px 4px; background: #fff; overflow-x: auto; }
.tab { flex: 0 0 auto; font-size: 13px; padding: 6px 13px; border-radius: 16px; color: #44534c; cursor: pointer; }
.tab.on { background: #e8f7f0; color: var(--brand); font-weight: 600; }

.loading { padding: 60px 0; text-align: center; color: #8a9690; }
.empty { padding: 70px 0; text-align: center; color: #8a9690; font-size: 14px; }
.empty .btn { margin-top: 14px; border: none; background: var(--brand); color: #fff; padding: 10px 34px; border-radius: 22px; font-size: 14px; cursor: pointer; }

.list { padding: 10px 12px; }
.order-card { background: #fff; border-radius: 12px; padding: 13px 14px; margin-bottom: 10px; cursor: pointer; }
.row1 { display: flex; justify-content: space-between; align-items: center; }
.svc { font-size: 15px; font-weight: 600; }
.status { font-size: 12px; font-weight: 500; }
.status.warn { color: #ff7a45; }
.status.run { color: var(--brand); }
.status.done { color: #7aa5c0; }
.status.muted { color: #8a9690; }
.row2 { display: flex; align-items: center; gap: 7px; margin-top: 8px; }
.t-avatar { width: 30px; height: 30px; border-radius: 50%; object-fit: cover; background: #eef1ef; }
.t-name { font-size: 13px; color: #44534c; flex: 1; }
.t-name.muted { color: #8a9690; }
.book-time { font-size: 12px; color: #8a9690; }
.row3 { display: flex; justify-content: flex-end; align-items: baseline; gap: 4px; margin-top: 8px; padding-top: 8px; border-top: 1px solid #f4f6f5; }
.amount-label { font-size: 12px; color: #8a9690; }
.amount { font-size: 17px; font-weight: 700; color: #ff5a3c; }
.end-tip { text-align: center; color: #b5bdb9; font-size: 12px; padding: 8px 0 24px; }
</style>
