<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  fetchCities,
  fetchHome,
  type CityItem,
  type HomeData,
  type SeckillItem,
  type StoreItem,
  type TechnicianBrief
} from '@/api/client'

const router = useRouter()
const home = ref<HomeData | null>(null)
const cities = ref<CityItem[]>([])
const cityCode = ref<string | undefined>(undefined)
const loading = ref(true)
const error = ref('')
const keyword = ref('')

/* ================= 数据加载 ================= */

async function loadHome() {
  loading.value = true
  error.value = ''
  try {
    home.value = await fetchHome(cityCode.value)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

async function loadCities() {
  try {
    cities.value = await fetchCities()
    const saved = localStorage.getItem('c_city_code')
    if (saved && cities.value.some((c) => c.cityCode === saved)) {
      cityCode.value = saved
    }
  } catch {
    /* 城市加载失败不阻塞首页 */
  }
}

const currentCityName = computed(() => {
  const c = cities.value.find((x) => x.cityCode === cityCode.value)
  return c?.cityName ?? (cities.value[0]?.cityName ?? '南阳市')
})

const seckills = computed<SeckillItem[]>(() => home.value?.seckills ?? [])
const recommended = computed<TechnicianBrief[]>(() => (home.value?.recommended ?? []).slice(0, 3))
const express = computed<TechnicianBrief[]>(() => (home.value?.express ?? []).slice(0, 4))
const stores = computed<StoreItem[]>(() => home.value?.stores ?? [])

function search() {
  const kw = keyword.value.trim()
  router.push({ path: '/technicians', query: kw ? { keyword: kw } : {} })
}

function goDetail(t: TechnicianBrief) {
  router.push(`/technicians/${t.id}`)
}

function goStores() {
  toast('优选门店（门店列表待开发）')
}

function toast(msg: string) {
  const el = document.createElement('div')
  el.className = 'c-toast'
  el.textContent = msg
  document.body.appendChild(el)
  setTimeout(() => el.remove(), 1600)
}

/* ================= 秒杀倒计时 ================= */

const now = ref(Date.now())
let timer: ReturnType<typeof setInterval> | null = null
function tick() {
  now.value = Date.now()
}
function countdown(endTime?: string): string {
  if (!endTime) return '进行中'
  const remain = new Date(endTime).getTime() - now.value
  if (remain <= 0) return '已结束'
  const d = Math.floor(remain / 86400000)
  const h = Math.floor((remain % 86400000) / 3600000)
  const m = Math.floor((remain % 3600000) / 60000)
  const s = Math.floor((remain % 60000) / 1000)
  const pad = (n: number) => String(n).padStart(2, '0')
  return d > 0 ? `${d}天 ${pad(h)}:${pad(m)}:${pad(s)}` : `${pad(h)}:${pad(m)}:${pad(s)}`
}

/* ================= 最早可约（来自排班，按具体日期） ================= */

function fmtDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function earliestAvail(t: TechnicianBrief): string {
  const sched = t.schedule ?? []
  if (!sched.length) return '今日可约'
  const todayKey = fmtDate(new Date())
  const todaySlots = sched
    .filter((s) => s.date === todayKey && s.startTime)
    .sort((a, b) => (a.startTime! < b.startTime! ? -1 : 1))
  if (todaySlots.length) return `最早可约 ${todaySlots[0].startTime}`
  return '今日可约'
}

/* ================= 技师卡信息 ================= */

const fmtNum = (n?: number) => {
  if (n == null) return '—'
  if (n >= 1000) return `${(n / 1000).toFixed(1).replace(/\.0$/, '')}k`
  return String(n)
}

const identityOf = (t: TechnicianBrief) =>
  t.storeId != null && t.storeName ? { type: 'store' as const, label: '门店', store: t.storeName } : { type: 'indie' as const, label: '个人', store: '个人技师' }

const subText = (t: TechnicianBrief) => {
  const id = identityOf(t)
  const credit = t.creditScore != null ? `信用分 ${t.creditScore}` : ''
  return `${id.type === 'store' ? id.store : '个人技师'}${credit ? ' · ' + credit : ''}`
}

const hotSearch = ['中式推拿', '泰式SPA', '足疗', '艾灸养生']

/* ================= 横向滚动：鼠标拖拽 ================= */

const scrollRow = ref<HTMLElement | null>(null)
const dragState = { down: false, moved: false, startX: 0, startLeft: 0 }

function onPointerDown(e: PointerEvent) {
  if (e.pointerType !== 'mouse') return
  const el = scrollRow.value
  if (!el) return
  dragState.down = true
  dragState.moved = false
  dragState.startX = e.clientX
  dragState.startLeft = el.scrollLeft
  el.classList.add('dragging')
  el.setPointerCapture(e.pointerId)
}
function onPointerMove(e: PointerEvent) {
  if (!dragState.down) return
  const el = scrollRow.value
  if (!el) return
  const dx = e.clientX - dragState.startX
  if (Math.abs(dx) > 4) dragState.moved = true
  el.scrollLeft = dragState.startLeft - dx
}
function onPointerUp(e: PointerEvent) {
  if (!dragState.down) return
  dragState.down = false
  scrollRow.value?.classList.remove('dragging')
  scrollRow.value?.releasePointerCapture?.(e.pointerId)
}
function onRowClickCapture(e: MouseEvent) {
  if (dragState.moved) {
    e.stopPropagation()
    e.preventDefault()
    dragState.moved = false
  }
}

onMounted(() => {
  timer = setInterval(tick, 1000)
  loadCities().then(loadHome)
})
onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div class="c-page">
    <!-- ===== 品牌头区：logo + 城市 + 搜索 ===== -->
    <header class="topbar">
      <div class="brand">
        <span class="logo">上门优服</span>
        <span class="slogan">上门服务</span>
      </div>
      <div class="city" @click="toast('城市选择（点击切换）')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 21s7-5.6 7-11a7 7 0 1 0-14 0c0 5.4 7 11 7 11z"/><circle cx="12" cy="10" r="2.6"/></svg>
        <span>{{ currentCityName }}</span>
      </div>
      <div class="search" @click.self="search">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
        <input v-model="keyword" placeholder="搜项目/搜技师/搜门店" @keyup.enter="search" />
      </div>
    </header>
    <!-- 热词 -->
    <div class="hotrow">
      <span v-for="w in hotSearch" :key="w" class="hot" @click="router.push({ path: '/technicians', query: { skillTag: w } })">{{ w }}</span>
    </div>

    <!-- ===== 加入上门优服：顶部紧凑条 ===== -->
    <div class="join">
      <div class="join-txt">
        <b>加入上门优服</b>
        <span>门店/个人技师均可入驻接单</span>
      </div>
      <span class="join-btn g1" @click="toast('门店入驻（待开发）')">门店入驻</span>
      <span class="join-btn g2" @click="router.push('/technician')">个人入驻</span>
    </div>

    <div class="body">
      <div v-if="error" class="err">{{ error }}</div>

      <!-- ===== 限时特惠：倒计时 + 秒杀卡横滑 ===== -->
      <section v-if="seckills.length" class="seckill">
        <div class="sk-head">
          <div class="sk-title">
            <b>限时特惠</b>
            <span class="sk-tag">限时秒杀</span>
          </div>
          <div class="sk-count">
            <span class="lb">距结束</span>
            <span class="cd">{{ countdown(seckills[0].endTime) }}</span>
          </div>
        </div>
        <div
          ref="scrollRow"
          class="sk-row"
          @pointerdown="onPointerDown"
          @pointermove="onPointerMove"
          @pointerup="onPointerUp"
          @pointercancel="onPointerUp"
          @click.capture="onRowClickCapture"
        >
          <div v-for="s in seckills" :key="s.id" class="sk-card" @click="toast(`「${s.itemName}」下单（待开发）`)">
            <div class="sk-img">
              <img v-if="s.imageUrl" :src="s.imageUrl" :alt="s.itemName" />
              <div v-else class="sk-ph">{{ s.itemName.slice(0, 1) }}</div>
              <span class="sk-stamp">{{ s.tagText || '限时秒杀' }}</span>
            </div>
            <div class="sk-body">
              <div class="sk-nm">{{ s.itemName }}</div>
              <div class="sk-meta">{{ s.durationMin }}分钟 · {{ s.categoryName || '上门服务' }}</div>
              <div class="sk-price">
                <b><small>¥</small>{{ s.salePrice }}</b>
                <s v-if="s.originalPrice">¥{{ s.originalPrice }}</s>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- ===== 双运营金刚卡 ===== -->
      <section class="ops">
        <div class="ops-card new" @click="toast('新人专享券（待开发）')">
          <div class="ops-txt">
            <b>新人专享</b>
            <span>首单立减¥30</span>
          </div>
          <span class="ops-btn">领券</span>
        </div>
        <div class="ops-card inv" @click="toast('邀请有礼（待开发）')">
          <div class="ops-txt">
            <b>邀请有礼</b>
            <span>好友下单得¥20</span>
          </div>
          <span class="ops-btn">去邀请</span>
        </div>
      </section>

      <!-- ===== 为你推荐：单列大卡 ===== -->
      <section v-if="recommended.length" class="sec">
        <div class="sec-head">
          <h2>为你推荐</h2>
          <div class="more" @click="router.push('/technicians')">查看全部技师<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m9 6 6 6-6 6"/></svg></div>
        </div>
        <div v-for="t in recommended" :key="t.id" class="tech-card" @click="goDetail(t)">
          <div class="tech-photo">
            <img v-if="t.avatar" :src="t.avatar" :alt="t.nickname || t.realName || '技师'" />
            <div v-else class="tech-ph">{{ (t.nickname || t.realName || '师').slice(0, 1) }}</div>
            <span class="real" title="实名认证">实名</span>
          </div>
          <div class="tech-info">
            <div class="who">
              <span class="nm">{{ t.nickname || t.realName || '技师' }}</span>
              <span :class="['who-badge', identityOf(t).type]">{{ identityOf(t).label }}</span>
              <span class="score">
                <svg viewBox="0 0 24 24" fill="currentColor"><path d="m12 2 3 6.5 7 .8-5.2 4.8 1.4 6.9-6.2-3.6-6.2 3.6 1.4-6.9L2 9.3l7-.8z"/></svg>
                {{ t.avgScore ?? '—' }}
              </span>
            </div>
            <div class="sub">{{ subText(t) }} · <b class="avail">{{ earliestAvail(t) }}</b></div>
            <div class="tags">
              <em v-for="tag in (t.skillTags || []).slice(0, 2)" :key="tag">{{ tag }}</em>
              <em v-if="!(t.skillTags || []).length">上门服务</em>
            </div>
            <div class="meta">
              <span class="lk"><svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 21s-7-5.4-7-11a5 5 0 0 1 10-3 5 5 0 0 1 10 3c0 5.6-7 11-7 11z"/></svg>{{ fmtNum(t.likeCount) }}</span>
              <span class="cm"><svg viewBox="0 0 24 24" fill="currentColor"><path d="M4 5h16v10H9l-5 4z"/></svg>{{ fmtNum(t.reviewCount) }}</span>
              <span class="od"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M6 3h12v18H6zM9 8h6M9 12h6M9 16h4"/></svg>90日{{ t.orderCount ?? 0 }}单</span>
            </div>
            <div class="foot">
              <span class="book" @click.stop="goDetail(t)">去预约</span>
            </div>
          </div>
        </div>
      </section>

      <!-- ===== 极速达：空闲技师 ===== -->
      <section v-if="express.length" class="sec">
        <div class="sec-head">
          <h2>极速达</h2>
          <div class="more">现在就能约</div>
        </div>
        <div class="express-row">
          <div v-for="t in express" :key="t.id" class="exp-item" @click="goDetail(t)">
            <div class="exp-photo">
              <img v-if="t.avatar" :src="t.avatar" :alt="t.nickname" />
              <div v-else class="exp-ph">{{ (t.nickname || '师').slice(0, 1) }}</div>
              <i class="online-dot"></i>
            </div>
            <div class="exp-nm">{{ t.nickname || '技师' }}</div>
            <div class="exp-cta">现在预约</div>
          </div>
        </div>
      </section>

      <!-- ===== 优选门店 ===== -->
      <section v-if="stores.length" class="sec">
        <div class="sec-head">
          <h2>优选门店</h2>
          <div class="more" @click="goStores">更多<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m9 6 6 6-6 6"/></svg></div>
        </div>
        <div v-for="s in stores" :key="s.id" class="store-card" @click="goStores">
          <div class="store-main">
            <div class="store-name">
              <b>{{ s.storeName }}</b>
              <span class="new-badge" v-if="s.id">新店</span>
            </div>
            <div class="store-line">评分{{ s.rating ?? '—' }} · 90日{{ s.orderCount ?? 0 }}单</div>
            <div class="store-line">{{ s.technicianCount ?? 0 }}名认证技师 · 可上门服务</div>
            <div class="store-line addr">{{ s.address || '同城可上门' }}</div>
          </div>
          <div class="store-side">
            <span class="enter" @click.stop="goStores">去进店</span>
            <span class="enter-sub" @click.stop="toast('门店入驻（待开发）')">门店入驻</span>
          </div>
        </div>
      </section>

      <p v-if="!loading && !error && !recommended.length && !seckills.length" class="empty-tip">该城市暂无服务，换个城市看看吧</p>
    </div>

    <!-- ===== 智能客服悬浮入口 ===== -->
    <div class="chat-fab" @click="router.push('/chat')">
      <svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 3a5 5 0 0 0-5 5v1H6a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-6a2 2 0 0 0-2-2h-1V8a5 5 0 0 0-5-5z"/><path d="M9.5 14.5a1 1 0 1 1-2 0 1 1 0 0 1 2 0zM16.5 14.5a1 1 0 1 1-2 0 1 1 0 0 1 2 0z"/></svg>
      <span>客服</span>
    </div>

    <!-- ===== TabBar ===== -->
    <nav class="tabbar">
      <div class="tab on">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1z"/></svg>
        首页
      </div>
      <div class="tab" @click="router.push('/technicians')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M8 21c1-5 2-8 4-8s3 3 4 8"/><circle cx="12" cy="7" r="3"/><path d="M5 21h14"/></svg>
        技师
      </div>
      <div class="tab" @click="router.push('/orders')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M6 2h12l2 20H4z"/><path d="M9 8h6M9 12h6"/></svg>
        订单
      </div>
      <div class="tab" @click="router.push('/user/account')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="12" cy="8" r="4"/><path d="M4 21c1-5 4-8 8-8s7 3 8 8"/></svg>
        我的
      </div>
    </nav>
  </div>
</template>

<style scoped>
.c-page {
  --brand: #0fa36b;
  --brand-deep: #0b7a4b;
  --brand-weak: #e8f7f0;
  --orange: #ff7a45;
  --pink: #f26a8d;
  --ink: #1f2329;
  --ink-2: #646a73;
  --ink-3: #98a1ac;
  --card: #ffffff;
  --line: #eef0f2;
  --bg: #f5f6f7;
  max-width: 520px;
  margin: 0 auto;
  min-height: 100vh;
  background: var(--bg);
  color: var(--ink);
  padding-bottom: 70px;
}

/* ===== 品牌头区 ===== */
.topbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px 4px;
  background: var(--card);
}
.brand {
  display: flex;
  flex-direction: column;
  line-height: 1.05;
  flex-shrink: 0;
}
.logo {
  font-size: 17px;
  font-weight: 800;
  color: var(--brand-deep);
  letter-spacing: 0.5px;
}
.slogan {
  font-size: 9px;
  color: var(--ink-3);
  margin-top: 2px;
}
.city {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
  cursor: pointer;
  padding: 5px 8px;
  border-radius: 999px;
  background: var(--brand-weak);
  flex-shrink: 0;
}
.city svg {
  width: 13px;
  height: 13px;
  color: var(--brand-deep);
}
.search {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 6px;
  background: var(--bg);
  border-radius: 999px;
  padding: 8px 12px;
  min-width: 0;
}
.search svg {
  width: 14px;
  height: 14px;
  color: var(--ink-3);
  flex-shrink: 0;
}
.search input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 12px;
  color: var(--ink);
}
.search input::placeholder {
  color: var(--ink-3);
}

/* ===== 热词 ===== */
.hotrow {
  display: flex;
  gap: 14px;
  padding: 7px 16px 10px;
  background: var(--card);
}
.hot {
  font-size: 11px;
  color: var(--ink-2);
  cursor: pointer;
}
.hot:first-child {
  color: var(--brand-deep);
  font-weight: 600;
}

/* ===== 入驻条 ===== */
.join {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 14px;
  padding: 8px 10px;
  border-radius: 10px;
  background: linear-gradient(90deg, #f0faf5, #fdf3ee);
}
.join-txt {
  flex: 1;
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}
.join-txt b {
  font-size: 12px;
  color: var(--ink);
}
.join-txt span {
  font-size: 10px;
  color: var(--ink-3);
}
.join-btn {
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  color: #fff;
}
.join-btn.g1 {
  background: linear-gradient(90deg, #0fa36b, #18b87a);
}
.join-btn.g2 {
  background: linear-gradient(90deg, #ff9a3c, #ff7a45);
}

.body {
  padding: 0;
}

.err {
  color: #d54941;
  font-size: 13px;
  background: var(--card);
  border-radius: 10px;
  padding: 12px;
  margin: 12px 14px 0;
}

/* ===== 限时特惠 ===== */
.seckill {
  margin: 12px 14px 0;
  background: var(--card);
  border-radius: 14px;
  padding: 12px 0 12px 12px;
  overflow: hidden;
}
.sk-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-right: 12px;
  margin-bottom: 10px;
}
.sk-title {
  display: flex;
  align-items: center;
  gap: 6px;
}
.sk-title b {
  font-size: 15px;
  font-weight: 800;
}
.sk-tag {
  font-size: 10px;
  color: #fff;
  background: linear-gradient(90deg, #ff7a45, #ff9a3c);
  padding: 2px 7px;
  border-radius: 4px;
  font-weight: 600;
}
.sk-count {
  display: flex;
  align-items: center;
  gap: 6px;
}
.sk-count .lb {
  font-size: 10px;
  color: var(--ink-3);
}
.sk-count .cd {
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: var(--ink);
  padding: 3px 7px;
  border-radius: 4px;
  font-variant-numeric: tabular-nums;
}
.sk-row {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding: 2px 12px 4px 0;
  scrollbar-width: none;
  cursor: grab;
  user-select: none;
  touch-action: pan-x;
}
.sk-row.dragging {
  cursor: grabbing;
}
.sk-row::-webkit-scrollbar {
  display: none;
}
.sk-card {
  min-width: 148px;
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 12px;
  overflow: hidden;
  cursor: pointer;
}
.sk-img {
  position: relative;
  height: 82px;
  background: linear-gradient(135deg, var(--brand-weak), #f3fbf7);
}
.sk-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.sk-ph {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--brand-deep);
  font-size: 24px;
  font-weight: 700;
}
.sk-stamp {
  position: absolute;
  left: 6px;
  top: 6px;
  font-size: 9px;
  color: #fff;
  background: rgba(255, 122, 69, 0.92);
  padding: 2px 6px;
  border-radius: 4px;
  font-weight: 600;
}
.sk-body {
  padding: 8px 10px 10px;
}
.sk-nm {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.sk-meta {
  margin-top: 3px;
  font-size: 10px;
  color: var(--ink-3);
}
.sk-price {
  margin-top: 5px;
  display: flex;
  align-items: baseline;
  gap: 6px;
}
.sk-price b {
  color: #ff5b2e;
  font-size: 16px;
  font-weight: 800;
}
.sk-price b small {
  font-size: 11px;
  font-weight: 600;
}
.sk-price s {
  font-size: 11px;
  color: var(--ink-3);
}

/* ===== 运营金刚卡 ===== */
.ops {
  display: flex;
  gap: 10px;
  margin: 12px 14px 0;
}
.ops-card {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px;
  border-radius: 14px;
  cursor: pointer;
}
.ops-card.new {
  background: linear-gradient(120deg, #ffe9d6, #ffd9bd);
}
.ops-card.inv {
  background: linear-gradient(120deg, #ddf6ea, #c8efdd);
}
.ops-txt {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}
.ops-txt b {
  font-size: 14px;
  font-weight: 800;
  color: var(--ink);
}
.ops-txt span {
  font-size: 10px;
  color: var(--ink-2);
}
.ops-btn {
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: var(--ink);
  padding: 5px 12px;
  border-radius: 999px;
}

/* ===== 区块通用 ===== */
.sec {
  margin: 14px 14px 0;
}
.sec-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.sec-head h2 {
  font-size: 16px;
  font-weight: 800;
  color: var(--ink);
}
.sec-head .more {
  display: flex;
  align-items: center;
  gap: 2px;
  font-size: 11px;
  color: var(--ink-3);
  cursor: pointer;
}
.sec-head .more svg {
  width: 12px;
  height: 12px;
}

/* ===== 技师大卡 ===== */
.tech-card {
  display: flex;
  gap: 12px;
  background: var(--card);
  border-radius: 14px;
  padding: 10px;
  margin-bottom: 10px;
  cursor: pointer;
}
.tech-photo {
  position: relative;
  width: 104px;
  height: 120px;
  border-radius: 10px;
  overflow: hidden;
  background: var(--brand-weak);
  flex-shrink: 0;
}
.tech-photo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.tech-ph {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(160deg, var(--brand), #2bc48b);
  color: #fff;
  font-size: 34px;
  font-weight: 700;
}
.real {
  position: absolute;
  left: 6px;
  top: 6px;
  font-size: 9px;
  color: #fff;
  background: linear-gradient(90deg, #0fa36b, #2bc48b);
  padding: 2px 6px;
  border-radius: 4px;
  font-weight: 600;
}
.tech-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.who {
  display: flex;
  align-items: center;
  gap: 6px;
}
.who .nm {
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.who-badge {
  font-size: 9px;
  padding: 1px 6px;
  border-radius: 4px;
  font-weight: 600;
  flex-shrink: 0;
}
.who-badge.store {
  color: var(--brand-deep);
  background: var(--brand-weak);
}
.who-badge.indie {
  color: var(--ink-2);
  background: #f0f1f3;
}
.score {
  display: flex;
  align-items: center;
  gap: 3px;
  margin-left: auto;
  font-size: 12px;
  font-weight: 700;
  color: #f5a623;
  flex-shrink: 0;
}
.score svg {
  width: 12px;
  height: 12px;
}
.sub {
  margin-top: 3px;
  font-size: 11px;
  color: var(--ink-2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.sub .avail {
  color: var(--brand-deep);
  font-weight: 600;
}
.tags {
  margin-top: 5px;
  display: flex;
  gap: 5px;
  flex-wrap: wrap;
}
.tags em {
  font-style: normal;
  font-size: 10px;
  color: var(--brand-deep);
  background: var(--brand-weak);
  padding: 2px 8px;
  border-radius: 4px;
}
.meta {
  margin-top: 5px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--ink-3);
  font-size: 10px;
}
.meta span {
  display: flex;
  align-items: center;
  gap: 3px;
  white-space: nowrap;
}
.meta svg {
  width: 11px;
  height: 11px;
}
.meta .lk {
  color: var(--pink);
}
.meta .cm {
  color: var(--brand);
}
.meta .od {
  color: var(--orange);
}
.foot {
  display: flex;
  justify-content: flex-end;
  margin-top: auto;
  padding-top: 6px;
}
.book {
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(90deg, var(--brand), #18b87a);
  padding: 5px 16px;
  border-radius: 999px;
}

/* ===== 极速达 ===== */
.express-row {
  display: flex;
  gap: 12px;
  background: var(--card);
  border-radius: 14px;
  padding: 14px 12px;
}
.exp-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  cursor: pointer;
}
.exp-photo {
  position: relative;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  overflow: hidden;
  background: var(--brand-weak);
}
.exp-photo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.exp-ph {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(160deg, var(--brand), #2bc48b);
  color: #fff;
  font-size: 20px;
  font-weight: 700;
}
.online-dot {
  position: absolute;
  right: 1px;
  bottom: 1px;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #2fce7f;
  border: 2px solid var(--card);
}
.exp-nm {
  font-size: 11px;
  color: var(--ink);
  font-weight: 600;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  max-width: 100%;
}
.exp-cta {
  font-size: 10px;
  color: var(--brand-deep);
  font-weight: 600;
}

/* ===== 优选门店 ===== */
.store-card {
  display: flex;
  gap: 10px;
  background: var(--card);
  border-radius: 14px;
  padding: 14px;
  margin-bottom: 10px;
  cursor: pointer;
}
.store-main {
  flex: 1;
  min-width: 0;
}
.store-name {
  display: flex;
  align-items: center;
  gap: 6px;
}
.store-name b {
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.new-badge {
  font-size: 9px;
  color: #fff;
  background: linear-gradient(90deg, #ff7a45, #ff9a3c);
  padding: 1px 6px;
  border-radius: 4px;
  font-weight: 600;
  flex-shrink: 0;
}
.store-line {
  margin-top: 5px;
  font-size: 11px;
  color: var(--ink-2);
}
.store-line.addr {
  color: var(--ink-3);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.store-side {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  align-items: flex-end;
  flex-shrink: 0;
}
.enter {
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(90deg, var(--brand), #18b87a);
  padding: 6px 16px;
  border-radius: 999px;
}
.enter-sub {
  font-size: 10px;
  color: var(--ink-3);
  text-decoration: underline;
}

.empty-tip {
  text-align: center;
  color: var(--ink-3);
  font-size: 13px;
  padding: 30px 16px;
}

/* ===== 智能客服悬浮入口 ===== */
.chat-fab {
  position: fixed;
  right: 16px;
  bottom: 84px;
  z-index: 50;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  width: 54px;
  height: 54px;
  border-radius: 50%;
  background: linear-gradient(140deg, var(--brand), #18b87a);
  color: #fff;
  box-shadow: 0 6px 18px rgba(15, 163, 107, 0.35);
  cursor: pointer;
  font-size: 10px;
  font-weight: 700;
}
.chat-fab svg {
  width: 24px;
  height: 24px;
}
.chat-fab:active {
  transform: scale(0.94);
}

/* ===== TabBar ===== */
.tabbar {
  position: fixed;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 520px;
  display: flex;
  background: var(--card);
  border-top: 1px solid var(--line);
  padding: 8px 8px calc(8px + env(safe-area-inset-bottom));
  z-index: 40;
}
.tab {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  color: var(--ink-3);
  cursor: pointer;
  padding: 4px 0;
  border-radius: 8px;
}
.tab svg {
  width: 22px;
  height: 22px;
}
.tab.on {
  color: var(--brand);
}
.tab:hover {
  background: var(--brand-weak);
}
</style>

<style>
/* 全局轻提示（脱离 scoped，挂 body） */
.c-toast {
  position: fixed;
  bottom: 90px;
  left: 50%;
  transform: translateX(-50%);
  background: rgba(31, 35, 41, 0.92);
  color: #fff;
  font-size: 13px;
  padding: 9px 18px;
  border-radius: 999px;
  z-index: 999;
  white-space: nowrap;
}
</style>
