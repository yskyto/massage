<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchCities, fetchTechnicianDetail, type ServiceItem, type TechnicianBrief } from '@/api/client'

const route = useRoute()
const router = useRouter()

const detail = ref<TechnicianBrief | null>(null)
const cityName = ref('')
const loading = ref(true)
const error = ref('')

const statusText = (s?: number) =>
  s === 1 ? '空闲可约' : s === 2 ? '服务中' : s === 0 ? '离线' : '—'

/* ================= 身份 ================= */
const identity = computed(() =>
  detail.value?.storeId != null && detail.value?.storeName
    ? { type: 'store' as const, label: '门店', store: detail.value.storeName }
    : { type: 'indie' as const, label: '个人', store: '个人技师' }
)

/* 商家行：门店技师显示 商家+地址；个人技师显示 同城上门 */
const merchantLine = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (identity.value.type === 'store') {
    return `商家：${identity.value.store}${d.storeAddress ? '  地址：' + d.storeAddress : ''}`
  }
  return `个人技师 · ${cityName.value ? cityName.value + '全城' : '同城'}上门`
})

/* ================= 数据行 ================= */
const fmtNum = (n?: number) => {
  if (n == null) return '—'
  if (n >= 1000) return `${(n / 1000).toFixed(1).replace(/\.0$/, '')}k`
  return String(n)
}

/* ================= 最早可约（来自排班，按具体日期） ================= */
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
function fmtDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/* ================= 可预约时段（后端已按日期升序返回） ================= */
const sortedSchedule = computed(() => {
  const sched = detail.value?.schedule ?? []
  return [...sched].sort((a, b) => ((a.date ?? '') < (b.date ?? '') ? -1 : (a.date ?? '') > (b.date ?? '') ? 1 : (a.startTime ?? '') < (b.startTime ?? '') ? -1 : 1))
})

/* ================= 可约日历（周一起始月视图） ================= */
const now = new Date()
const cal = reactive({ year: now.getFullYear(), month: now.getMonth() })

function calMonth(dir: 1 | -1) {
  let m = cal.month + dir
  let y = cal.year
  if (m < 0) { m = 11; y-- }
  if (m > 11) { m = 0; y++ }
  if (y < now.getFullYear() || (y === now.getFullYear() && m < now.getMonth())) return
  cal.year = y
  cal.month = m
}

const calGrid = computed(() => {
  const sched = detail.value?.schedule ?? []
  const first = new Date(cal.year, cal.month, 1)
  const lead = (first.getDay() + 6) % 7 // 周一前空出的格子
  const days = new Date(cal.year, cal.month + 1, 0).getDate()
  const todayKey = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  const cells: ({ day: number; isToday: boolean; past: boolean; slots: { date?: string; startTime?: string; endTime?: string }[] } | null)[] = []
  for (let i = 0; i < lead; i++) cells.push(null)
  for (let d = 1; d <= days; d++) {
    const key = `${cal.year}-${String(cal.month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`
    const slots = sched.filter((s) => s.date === key)
    cells.push({
      day: d,
      isToday: key === todayKey,
      past: key < todayKey,
      slots,
    })
  }
  while (cells.length % 7 !== 0) cells.push(null)
  return cells
})

/* ================= 服务项目按分类分组 ================= */
const serviceGroups = computed(() => {
  const items = detail.value?.serviceItems ?? []
  const map = new Map<number, { categoryId: number; categoryName: string; items: ServiceItem[] }>()
  for (const it of items) {
    let g = map.get(it.categoryId)
    if (!g) {
      g = { categoryId: it.categoryId, categoryName: it.categoryName || '服务项目', items: [] }
      map.set(it.categoryId, g)
    }
    g.items.push(it)
  }
  return [...map.values()]
})

/* ================= 资质档案（有值才展示） ================= */
const profileItems = computed(() => {
  const d = detail.value
  if (!d) return []
  const list: { label: string; value: string }[] = []
  if (d.createTime) {
    const months = Math.max(1, Math.floor((Date.now() - new Date(d.createTime).getTime()) / (1000 * 60 * 60 * 24 * 30)))
    list.push({ label: '入驻', value: months >= 12 ? `${Math.floor(months / 12)}年以上` : `${months}个月` })
  }
  if (d.creditScore != null) list.push({ label: '信用分', value: String(d.creditScore) })
  if (d.province) list.push({ label: '籍贯', value: d.province })
  if (d.ethnicity) list.push({ label: '民族', value: d.ethnicity })
  if (d.education) list.push({ label: '学历', value: d.education })
  if (d.heightCm) list.push({ label: '身高', value: `${d.heightCm}cm` })
  if (d.weightKg) list.push({ label: '体重', value: `${d.weightKg}kg` })
  return list
})

/* ================= 服务保障（真实可落地三项） ================= */
const guarantees = [
  { icon: '<path d="M12 2 4 5v6c0 5 3.4 9.4 8 11 4.6-1.6 8-6 8-11V5z"/><path d="m9 12 2 2 4-4"/>', title: '实名认证', desc: '技师实名审核上岗' },
  { icon: '<path d="M7 3h10v14l-5-3-5 3z"/><path d="M9 8h6"/>', title: '资质证书', desc: '健康证/技能证审核' },
  { icon: '<path d="M12 3a9 9 0 0 0-9 9h4l2.5-3L12 15l3-5 3 5h3a9 9 0 0 0-9-9z"/><path d="M3 12a9 9 0 0 0 9 9"/>', title: '担保支付', desc: '服务完成才结算' }
]

/** 跳转下单页（带技师与可选服务项目） */
function goBook(itemId?: number) {
  const techId = detail.value?.id
  if (!techId) return
  router.push({ path: '/order/create', query: { technicianId: String(techId), itemId: itemId ? String(itemId) : undefined } })
}

onMounted(async () => {
  const id = Number(route.params.id)
  try {
    detail.value = await fetchTechnicianDetail(id)
    // 城市名（服务区域展示），失败不阻塞详情
    try {
      const cities = await fetchCities()
      const c = cities.find((x) => x.cityCode === detail.value?.cityCode)
      if (c) cityName.value = c.cityName
    } catch { /* ignore */ }
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="c-page">
    <header class="topbar">
      <div class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M15 18l-6-6 6-6"/></svg>
      </div>
      <span class="title">技师详情</span>
      <div class="placeholder"></div>
    </header>

    <div class="body">
      <div v-if="error" class="err">{{ error }}</div>
      <div v-if="loading" class="tip">加载中…</div>

      <template v-if="detail">
        <!-- ① 全宽主图 -->
        <section class="hero">
          <img v-if="detail.avatar" :src="detail.avatar" :alt="detail.nickname || '技师'" class="hero-img" />
          <div v-else class="hero-img placeholder-img">{{ (detail.nickname || detail.realName || '师').slice(0, 1) }}</div>
          <div class="hero-mask">
            <div class="hero-main">
              <div class="nm-row">
                <div class="nm">{{ detail.nickname || detail.realName || '技师' }}</div>
                <span :class="['id-pill', identity.type]">{{ identity.label }}</span>
                <span :class="['state-pill', detail.onlineStatus === 1 ? 'free' : detail.onlineStatus === 2 ? 'busy' : '']">
                  <i class="dot"></i>{{ statusText(detail.onlineStatus) }}
                </span>
              </div>
              <div class="hero-meta">
                <span class="score">
                  <svg viewBox="0 0 24 24" fill="currentColor"><path d="m12 2 3 6.5 7 .8-5.2 4.8 1.4 6.9-6.2-3.6-6.2 3.6 1.4-6.9L2 9.3l7-.8z"/></svg>
                  {{ detail.avgScore ?? '—' }}
                </span>
                <span class="hero-since">入驻于 {{ (detail.createTime || '').slice(0, 10) }}</span>
              </div>
            </div>
          </div>
        </section>

        <!-- ② 商家行 + 数据行 -->
        <section class="card merchant">
          <div class="merchant-line">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1z"/></svg>
            <span>{{ merchantLine }}</span>
          </div>
          <div class="data-row">
            <div class="data-item"><b>{{ fmtNum(detail.orderCount) }}</b><span>90日单量</span></div>
            <div class="data-item"><b>{{ fmtNum(detail.likeCount) }}</b><span>人气</span></div>
            <div class="data-item"><b>{{ fmtNum(detail.reviewCount) }}</b><span>评价</span></div>
            <div class="earliest">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>
              {{ earliestAvail(detail) }}
            </div>
          </div>
        </section>

        <!-- ③ 资质档案 -->
        <section v-if="profileItems.length" class="card block">
          <h3 class="sec-title">资质档案</h3>
          <div class="profile-grid">
            <div v-for="p in profileItems" :key="p.label" class="profile-cell">
              <span class="pk">{{ p.label }}</span>
              <span class="pv">{{ p.value }}</span>
            </div>
          </div>
        </section>

        <!-- ④ 个人介绍 -->
        <section class="card block">
          <h3 class="sec-title">个人介绍</h3>
          <div v-if="detail.detailRich" class="rich-content" v-html="detail.detailRich"></div>
          <p v-else class="intro">{{ detail.introduce || '这位技师很专业，服务细致，期待为您服务。' }}</p>
        </section>

        <!-- ⑤ 服务保障（横条） -->
        <section class="card block">
          <h3 class="sec-title">服务保障</h3>
          <div class="guarantee">
            <div v-for="g in guarantees" :key="g.title" class="guarantee-item">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" v-html="g.icon"></svg>
              <div><b>{{ g.title }}</b><span>{{ g.desc }}</span></div>
            </div>
          </div>
        </section>

        <!-- ⑥ 服务项目（参考卡片样式） -->
        <section v-if="serviceGroups.length" class="card block">
          <h3 class="sec-title">服务项目</h3>
          <div v-for="g in serviceGroups" :key="g.categoryId" class="svc-group">
            <div class="svc-cat">{{ g.categoryName }}</div>
            <div v-for="it in g.items" :key="it.id" class="svc-row" @click="goBook(it.id)">
              <div class="svc-info">
                <div class="svc-nm">{{ it.name }}</div>
                <div class="svc-meta">
                  <em>{{ g.categoryName }}</em>
                  <span>{{ it.durationMin }} 分钟</span>
                  <span v-if="it.introduce">{{ it.introduce }}</span>
                </div>
              </div>
              <div class="svc-right">
                <div class="svc-price"><b><small>¥</small>{{ it.price }}</b></div>
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" class="svc-arrow"><path d="m9 6 6 6-6 6"/></svg>
              </div>
            </div>
          </div>
        </section>

        <!-- ⑦ 相册 -->
        <section v-if="detail.album && detail.album.length" class="card block">
          <h3 class="sec-title">服务相册</h3>
          <div class="album-row">
            <img v-for="(img, i) in detail.album" :key="i" :src="img" alt="相册" class="album-img" />
          </div>
        </section>

        <!-- ⑧ 可预约时段（日历） -->
        <section class="card block">
          <h3 class="sec-title">可预约时段</h3>
          <div v-if="sortedSchedule.length" class="cal">
            <div class="cal-head">
              <button class="cal-nav" @click="calMonth(-1)">‹</button>
              <span class="cal-title">{{ cal.year }}年{{ cal.month + 1 }}月</span>
              <button class="cal-nav" @click="calMonth(1)">›</button>
            </div>
            <div class="cal-week">
              <span v-for="w in ['一', '二', '三', '四', '五', '六', '日']" :key="w">{{ w }}</span>
            </div>
            <div class="cal-grid">
              <div
                v-for="(c, i) in calGrid"
                :key="i"
                class="cal-cell"
                :class="{ empty: !c, today: c && c.isToday, has: c && c.slots.length, past: c && c.past }"
              >
                <template v-if="c">
                  <span class="cal-day">{{ c.day }}</span>
                  <div class="cal-slots">
                    <span v-for="(s, j) in c.slots" :key="j" class="cal-slot">{{ s.startTime }}–{{ s.endTime }}</span>
                    <span v-if="!c.slots.length" class="cal-off">{{ c.past ? '—' : '休' }}</span>
                  </div>
                </template>
              </div>
            </div>
          </div>
          <p v-else class="muted">暂无设置可接时段，可联系平台咨询</p>
        </section>
      </template>
    </div>

    <!-- 底部操作（平台不提供主动联系，下单支付后技师会联系客户） -->
    <div v-if="detail" class="actions">
      <button
        class="btn primary"
        :disabled="detail.onlineStatus !== 1"
        @click="goBook()"
      >{{ detail.onlineStatus === 1 ? '立即预约' : '暂不可预约' }}</button>
    </div>
  </div>
</template>

<style scoped>
.c-page {
  --brand: #0fa36b;
  --bg: #f5f6f7;
  max-width: 520px;
  margin: 0 auto;
  min-height: 100vh;
  background: var(--bg);
  color: #1b2a24;
  padding-bottom: 76px;
}
.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  background: #fff;
  border-bottom: 1px solid #eef1ef;
  color: #1b2a24;
}
.back {
  width: 24px;
  height: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.back svg {
  width: 20px;
  height: 20px;
}
.title {
  font-size: 15px;
  font-weight: 600;
}
.placeholder {
  width: 24px;
}
.body {
  padding: 12px;
}
.card {
  background: #fff;
  border-radius: 12px;
  padding: 14px;
}
.block {
  margin-top: 12px;
}
.sec-title {
  font-size: 14px;
  font-weight: 700;
  margin-bottom: 10px;
  color: #1b2a24;
}
/* ===== ① 全宽主图 ===== */
.hero {
  position: relative;
  border-radius: 12px;
  overflow: hidden;
}
.hero-img {
  width: 100%;
  height: 340px;
  object-fit: cover;
  display: block;
  background: linear-gradient(135deg, #cdeeda, #a9e0c6);
}
.placeholder-img {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 72px;
  font-weight: 700;
  color: #fff;
}
.hero-mask {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(0, 0, 0, 0) 40%, rgba(0, 0, 0, 0.55) 100%);
  display: flex;
  align-items: flex-end;
}
.hero-main {
  width: 100%;
  padding: 16px 16px 12px;
  color: #fff;
}
.nm-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.nm {
  font-size: 20px;
  font-weight: 700;
}
.id-pill {
  font-size: 10px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 8px;
}
.id-pill.store {
  background: rgba(255, 255, 255, 0.25);
  color: #fff;
}
.id-pill.indie {
  background: rgba(255, 255, 255, 0.25);
  color: #fff;
}
.state-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  font-weight: 600;
  color: #fff;
  background: rgba(255, 255, 255, 0.25);
  padding: 3px 9px;
  border-radius: 10px;
}
.state-pill .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #cfe0d9;
}
.state-pill.free {
  background: rgba(15, 163, 107, 0.85);
}
.state-pill.free .dot {
  background: #b9f7dd;
}
.state-pill.busy {
  background: rgba(232, 162, 61, 0.85);
}
.state-pill.busy .dot {
  background: #ffe1b3;
}
.hero-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 6px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.9);
}
.score {
  display: flex;
  align-items: center;
  gap: 3px;
  color: #ffd88a;
  font-weight: 700;
}
.score svg {
  width: 13px;
  height: 13px;
}
.hero-since {
  opacity: 0.85;
}
/* ===== ② 商家行 + 数据行 ===== */
.merchant {
  margin-top: 12px;
}
.merchant-line {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #6b7f77;
  padding-bottom: 10px;
  border-bottom: 1px dashed #e8efeb;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.merchant-line svg {
  width: 14px;
  height: 14px;
  color: var(--brand);
  flex-shrink: 0;
}
.data-row {
  display: flex;
  align-items: center;
  gap: 22px;
  padding-top: 12px;
}
.data-item {
  display: flex;
  align-items: baseline;
  gap: 5px;
}
.data-item b {
  font-size: 18px;
  font-weight: 700;
  color: #1b2a24;
}
.data-item span {
  font-size: 11px;
  color: #8aa09a;
}
.earliest {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  font-weight: 600;
  color: #0e7a4f;
  background: #e9f9f1;
  border-radius: 14px;
  padding: 6px 12px;
  white-space: nowrap;
}
.earliest svg {
  width: 14px;
  height: 14px;
}
/* ===== ③ 资质档案 ===== */
.profile-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  background: #eef1ef;
  border-radius: 10px;
  overflow: hidden;
}
.profile-cell {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  background: #fff;
  padding: 10px 14px;
}
.pk {
  font-size: 12px;
  color: #8aa09a;
}
.pv {
  font-size: 13px;
  font-weight: 600;
  color: #1b2a24;
}
/* ===== ④ 介绍 ===== */
.rich-content {
  font-size: 13px;
  line-height: 1.8;
  color: #44584f;
  word-break: break-word;
}
.rich-content :deep(p) {
  margin: 6px 0;
}
.rich-content :deep(img) {
  max-width: 100%;
  border-radius: 8px;
  margin: 8px 0;
  display: block;
}
.rich-content :deep(ul),
.rich-content :deep(ol) {
  padding-left: 20px;
  margin: 6px 0;
}
.rich-content :deep(h4) {
  margin: 10px 0 4px;
  font-size: 14px;
  color: #1b2a24;
}
.intro {
  font-size: 13px;
  line-height: 1.7;
  color: #44584f;
}
/* ===== ⑤ 服务保障横条 ===== */
.guarantee {
  display: flex;
  gap: 8px;
}
.guarantee-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  background: #f7faf9;
  border-radius: 10px;
  padding: 12px 6px;
  text-align: center;
}
.guarantee-item svg {
  width: 20px;
  height: 20px;
  color: var(--brand);
}
.guarantee-item b {
  display: block;
  font-size: 12px;
  color: #1b2a24;
}
.guarantee-item span {
  display: block;
  margin-top: 2px;
  font-size: 10px;
  color: #8aa09a;
  line-height: 1.4;
}
/* ===== ⑥ 服务项目 ===== */
.svc-group {
  margin-bottom: 12px;
}
.svc-group:last-child {
  margin-bottom: 0;
}
.svc-cat {
  font-size: 12px;
  font-weight: 600;
  color: #8aa09a;
  margin-bottom: 6px;
}
.svc-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  background: #f7faf9;
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 8px;
  cursor: pointer;
}
.svc-row:active {
  background: #eef6f2;
}
.svc-info {
  min-width: 0;
}
.svc-nm {
  font-size: 14px;
  font-weight: 600;
  color: #1b2a24;
}
.svc-meta {
  margin-top: 4px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11px;
  color: #8aa09a;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.svc-meta em {
  font-style: normal;
  color: var(--brand);
  background: #e9f9f1;
  padding: 1px 7px;
  border-radius: 6px;
  font-weight: 600;
}
.svc-right {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}
.svc-price b {
  color: #e85b3d;
  font-size: 17px;
  font-weight: 700;
}
.svc-price b small {
  font-size: 10px;
  font-weight: 600;
}
.svc-arrow {
  width: 15px;
  height: 15px;
  color: #b6c6bf;
}
/* ===== ⑦ 相册 ===== */
.album-row {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  scrollbar-width: none;
}
.album-row::-webkit-scrollbar {
  display: none;
}
.album-img {
  width: 112px;
  height: 84px;
  object-fit: cover;
  border-radius: 8px;
  flex-shrink: 0;
}
/* ===== ⑧ 时段（日历） ===== */
.cal {
  border: 1px solid #e6eeea;
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
}
.cal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  background: #f4f9f6;
}
.cal-title {
  font-weight: 700;
  font-size: 14px;
  color: #23372f;
}
.cal-nav {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 8px;
  background: #fff;
  color: var(--brand);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  box-shadow: 0 1px 3px rgba(15, 163, 107, 0.15);
}
.cal-nav:active {
  transform: scale(0.94);
}
.cal-week,
.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
}
.cal-week span {
  text-align: center;
  font-size: 11px;
  color: #8aa09a;
  padding: 8px 0 6px;
}
.cal-grid {
  border-top: 1px solid #eef3f0;
}
.cal-cell {
  min-height: 52px;
  border-right: 1px solid #f0f4f2;
  border-bottom: 1px solid #f0f4f2;
  padding: 4px 3px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  box-sizing: border-box;
}
.cal-cell:nth-child(7n) {
  border-right: none;
}
.cal-cell.empty {
  background: #fafcfb;
}
.cal-day {
  font-size: 12px;
  color: #33443d;
  font-weight: 600;
}
.cal-cell.today .cal-day {
  color: #fff;
  background: var(--brand);
  border-radius: 999px;
  width: 20px;
  height: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
}
.cal-slots {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.cal-slot {
  font-size: 9px;
  color: var(--brand);
  background: #e9f7f1;
  border-radius: 4px;
  padding: 1px 2px;
  text-align: center;
  white-space: nowrap;
}
.cal-off {
  font-size: 10px;
  color: #c3cfca;
  text-align: center;
}
.cal-cell.past .cal-day {
  color: #c3cfca;
}
.cal-cell.past .cal-off {
  color: #e3eae7;
}
.cal-cell.past.has .cal-slot {
  opacity: 0.45;
}
.muted {
  color: #8aa09a;
  font-size: 12px;
}
.tip {
  text-align: center;
  color: #8aa09a;
  font-size: 13px;
  padding: 40px 0;
}
.err {
  color: #e85b3d;
  font-size: 13px;
  background: #fff;
  border-radius: 10px;
  padding: 12px;
}
.actions {
  position: fixed;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 520px;
  display: flex;
  gap: 10px;
  background: #fff;
  border-top: 1px solid #e8efeb;
  padding: 10px 14px calc(10px + env(safe-area-inset-bottom));
  z-index: 30;
}
.btn {
  flex: 1;
  border: none;
  border-radius: 22px;
  height: 44px;
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
}
.btn svg {
  width: 17px;
  height: 17px;
}
.contact {
  background: #eef6f2;
  color: var(--brand);
}
.primary {
  background: linear-gradient(90deg, #0fa36b, #12b877);
  color: #fff;
}
</style>
