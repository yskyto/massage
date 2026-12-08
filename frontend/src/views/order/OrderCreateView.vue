<template>
  <div class="c-page">
    <header class="topbar">
      <button class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="m15 18-6-6 6-6"/></svg>
      </button>
      <span class="title">确认预约</span>
      <span class="placeholder"></span>
    </header>

    <div v-if="loading" class="loading">加载中…</div>
    <div v-else-if="error" class="loading">{{ error }}</div>

    <template v-else-if="detail">
      <!-- 技师卡 -->
      <section class="card tech-card">
        <img :src="detail.avatar" class="avatar" alt="" />
        <div class="info">
          <div class="name">{{ detail.nickname || detail.realName }}</div>
          <div class="meta">
            <span class="score">★ {{ (detail.avgScore ?? 0).toFixed(1) }}</span>
            <span class="dot"></span>
            <span>{{ detail.orderCount ?? 0 }}单</span>
          </div>
        </div>
        <span class="tag" :class="detail.onlineStatus === 1 ? 'on' : ''">{{ detail.onlineStatus === 1 ? '可预约' : '休息中' }}</span>
      </section>

      <!-- 服务项目 -->
      <section class="card">
        <h3 class="sec-title">选择服务项目</h3>
        <div class="item-list">
          <label v-for="it in items" :key="it.id" class="item-row" :class="{ picked: itemId === it.id }">
            <input type="radio" :value="it.id" v-model="itemId" class="radio" />
            <div class="item-main">
              <span class="item-name">{{ it.name }}</span>
              <span class="item-dur">{{ it.durationMin }}分钟</span>
            </div>
            <span class="item-price">¥{{ it.price.toFixed(0) }}</span>
          </label>
        </div>
      </section>

      <!-- 优惠券 -->
      <section class="card">
        <h3 class="sec-title">优惠券</h3>
        <p v-if="!app.token" class="muted coupon-tip">登录后可使用优惠券</p>
        <template v-else-if="usableCoupons.length">
          <label v-for="c in usableCoupons" :key="c.id" class="item-row" :class="{ picked: couponId === c.id }">
            <input type="radio" :value="c.id" v-model="couponId" class="radio" />
            <div class="item-main">
              <span class="item-name">{{ c.name }}</span>
              <span class="item-dur">{{ c.couponType === 3 ? `${(c.value * 10).toFixed(1)}折` : `减 ¥${c.value.toFixed(0)}` }}{{ c.threshold > 0 ? `（满${c.threshold.toFixed(0)}可用）` : '' }}</span>
            </div>
            <span class="item-price">-¥{{ couponDiscountOf(c).toFixed(0) }}</span>
          </label>
          <label class="item-row" :class="{ picked: couponId == null }">
            <input type="radio" :value="null" v-model="couponId" class="radio" />
            <div class="item-main"><span class="item-name">不使用优惠券</span></div>
            <span class="item-price muted">—</span>
          </label>
        </template>
        <p v-else class="muted coupon-tip">当前服务暂无可用优惠券</p>
      </section>

      <!-- 预约日期 -->
      <section class="card">
        <h3 class="sec-title">选择预约日期</h3>
        <div class="date-row">
          <div
            v-for="d in dateOptions"
            :key="d.date"
            class="date-cell"
            :class="{ picked: bookDate === d.date, off: !d.workable }"
            @click="pickDate(d)"
          >
            <span class="week">{{ d.week }}</span>
            <span class="day">{{ d.day }}</span>
            <span class="state">{{ d.workable ? '可约' : '休' }}</span>
          </div>
        </div>
      </section>

      <!-- 预约时段 -->
      <section class="card">
        <h3 class="sec-title">选择预约时段</h3>
        <div v-if="slotList.length" class="slot-grid">
          <button
            v-for="(s, i) in slotList"
            :key="i"
            class="slot"
            :class="{ picked: bookStart === s.startTime }"
            @click="bookStart = s.startTime"
          >{{ s.startTime }}</button>
        </div>
        <p v-else class="muted">该日期暂无排班时段</p>
      </section>

      <!-- 上门信息 -->
      <section class="card">
        <h3 class="sec-title">上门服务信息</h3>
        <div class="form">
          <label class="field"><span>联系人</span><input v-model="contactName" placeholder="怎么称呼您" maxlength="20" /></label>
          <label class="field"><span>手机号</span><input v-model="contactPhone" placeholder="接收技师联系" maxlength="11" type="tel" /></label>
          <label class="field"><span>上门地址</span><textarea v-model="addressSnapshot" placeholder="小区/楼栋/门牌号，方便技师上门" rows="2" maxlength="120"></textarea></label>
        </div>
      </section>

      <p v-if="tip" class="tip">{{ tip }}</p>

      <!-- 底部结算 -->
      <footer class="settle">
        <div class="amount">
          <span class="label">应付</span>
          <span class="price">¥{{ payAmount.toFixed(2) }}</span>
          <span v-if="couponAmount > 0" class="coupon-off">已优惠 ¥{{ couponAmount.toFixed(2) }}</span>
        </div>
        <button class="btn submit" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '提交预约' }}</button>
      </footer>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { fetchTechnicianDetail, type TechnicianBrief } from '@/api/client'
import { createOrder, previewPrice } from '@/api/order'
import { fetchUsableCoupons, couponDiscount, type UserCoupon } from '@/api/coupons'

const route = useRoute()
const router = useRouter()
const app = useAppStore()

const loading = ref(true)
const error = ref('')
const detail = ref<TechnicianBrief | null>(null)
const itemId = ref<number | null>(null)
const bookDate = ref('')
const bookStart = ref('')
const contactName = ref('')
const contactPhone = ref('')
const addressSnapshot = ref('')
const submitting = ref(false)
const tip = ref('')
const couponId = ref<number | null>(null)
const usableCoupons = ref<UserCoupon[]>([])
const couponAmount = computed(() =>
  couponId.value == null || !currentItem.value ? 0 : couponDiscount(usableCoupons.value.find((c) => c.id === couponId.value)!, currentItem.value.price)
)
const payAmount = computed(() => ((currentItem.value?.price ?? 0) - couponAmount.value))

const technicianId = Number(route.query.technicianId || 0)
const preselectItemId = route.query.itemId ? Number(route.query.itemId) : null

const items = computed(() => detail.value?.serviceItems?.filter((i) => i.status === 1) ?? [])
const currentItem = computed(() => items.value.find((i) => i.id === itemId.value) ?? null)

/** 未来 7 天（明天起） */
const dateOptions = computed(() => {
  const out: { date: string; week: string; day: string; workable: boolean }[] = []
  const weekMap = ['日', '一', '二', '三', '四', '五', '六']
  const schedule = detail.value?.schedule ?? []
  const workableDates = new Set(schedule.map((s) => s.date).filter(Boolean))
  for (let i = 1; i <= 7; i++) {
    const d = new Date()
    d.setDate(d.getDate() + i)
    const date = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    out.push({ date, week: '周' + weekMap[d.getDay()], day: String(d.getDate()), workable: workableDates.has(date) })
  }
  return out
})

/** 选中日期对应排班时段 */
const slotList = computed(() =>
  (detail.value?.schedule ?? [])
    .filter((s) => s.date === bookDate.value && s.startTime)
    .map((s) => ({ startTime: s.startTime!, endTime: s.endTime }))
)

function pickDate(d: { date: string; workable: boolean }) {
  if (!d.workable) return
  bookDate.value = d.date
  bookStart.value = slotList.value[0]?.startTime ?? ''
}

function couponDiscountOf(c: UserCoupon) {
  return currentItem.value ? couponDiscount(c, currentItem.value.price) : 0
}

/** 服务项目切换后刷新可用券 */
watch(itemId, async (id) => {
  couponId.value = null
  if (!id || !app.token) { usableCoupons.value = []; return }
  try {
    usableCoupons.value = await fetchUsableCoupons(currentItem.value!.price)
  } catch {
    usableCoupons.value = []
  }
}, { immediate: true })

async function submit() {
  if (!app.token) {
    router.push({ path: '/user/login', query: { redirect: route.fullPath } })
    return
  }
  if (!currentItem.value) { tip.value = '请选择服务项目'; return }
  if (!bookDate.value || !bookStart.value) { tip.value = '请选择预约日期和时段'; return }
  if (!contactName.value.trim()) { tip.value = '请填写联系人'; return }
  if (!/^1\d{10}$/.test(contactPhone.value)) { tip.value = '请填写正确的手机号'; return }
  if (addressSnapshot.value.trim().length < 5) { tip.value = '请填写详细上门地址'; return }
  tip.value = ''
  submitting.value = true
  try {
    // 价格试算（确认订单：原价/优惠券/实付）
    const p = await previewPrice(currentItem.value.id, couponId.value ?? undefined)
    const ok = confirm(`确认预约「${currentItem.value.name}」\n服务时长 ${currentItem.value.durationMin} 分钟\n应付金额：¥${p.payAmount.toFixed(2)}`)
    if (!ok) return
    const order = await createOrder({
      serviceItemId: currentItem.value.id,
      technicianId: technicianId || undefined,
      bookDate: bookDate.value,
      bookStart: bookStart.value,
      cityCode: '411300',
      addressSnapshot: addressSnapshot.value.trim(),
      contactName: contactName.value.trim(),
      contactPhone: contactPhone.value,
      couponId: couponId.value ?? undefined
    })
    router.replace(`/orders/${order.id}`)
  } catch (e) {
    tip.value = (e as Error).message || '下单失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  if (!technicianId) {
    error.value = '缺少技师信息'
    loading.value = false
    return
  }
  try {
    detail.value = await fetchTechnicianDetail(technicianId)
    const list = items.value
    if (!list.length) {
      error.value = '该技师暂无可预约服务'
      return
    }
    itemId.value = preselectItemId && list.some((i) => i.id === preselectItemId) ? preselectItemId : list[0].id
    const firstWorkable = dateOptions.value.find((d) => d.workable)
    if (firstWorkable) pickDate(firstWorkable)
  } catch (e) {
    error.value = (e as Error).message || '加载失败'
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.c-page {
  --brand: #0fa36b;
  --bg: #f5f6f7;
  max-width: 520px;
  margin: 0 auto;
  min-height: 100vh;
  background: var(--bg);
  color: #1b2a24;
  padding-bottom: 96px;
}
.topbar { position: sticky; top: 0; z-index: 20; display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; background: #fff; border-bottom: 1px solid #eef1ef; }
.back { width: 26px; height: 26px; background: none; border: none; color: #1b2a24; cursor: pointer; }
.title { font-size: 16px; font-weight: 600; }
.placeholder { width: 26px; }
.loading { padding: 60px 0; text-align: center; color: #8a9690; }
.card { background: #fff; margin: 10px 12px; border-radius: 12px; padding: 14px; }
.sec-title { font-size: 14px; font-weight: 600; margin: 0 0 12px; }

/* 技师卡 */
.tech-card { display: flex; align-items: center; gap: 12px; }
.avatar { width: 52px; height: 52px; border-radius: 50%; object-fit: cover; background: #eef1ef; }
.name { font-size: 16px; font-weight: 600; }
.meta { display: flex; align-items: center; gap: 6px; margin-top: 4px; color: #8a9690; font-size: 12px; }
.score { color: #ff8f1f; font-weight: 600; }
.dot { width: 3px; height: 3px; border-radius: 50%; background: #c5ccc8; }
.tag { margin-left: auto; font-size: 12px; padding: 3px 8px; border-radius: 20px; background: #f0f0f0; color: #8a9690; }
.tag.on { background: #e8f7f0; color: var(--brand); }

/* 服务项目 */
.item-row { display: flex; align-items: center; gap: 10px; padding: 11px 0; border-bottom: 1px solid #f2f4f3; cursor: pointer; }
.item-row:last-child { border-bottom: none; }
.item-row.picked { background: #f7fbf9; border-radius: 8px; padding-left: 8px; }
.radio { accent-color: var(--brand); width: 17px; height: 17px; }
.item-main { display: flex; flex-direction: column; gap: 2px; flex: 1; }
.item-name { font-size: 14px; font-weight: 500; }
.item-dur { font-size: 12px; color: #8a9690; }
.item-price { font-size: 15px; font-weight: 700; color: #ff5a3c; }

/* 日期 */
.date-row { display: flex; gap: 8px; overflow-x: auto; padding-bottom: 4px; }
.date-cell { flex: 0 0 auto; width: 52px; padding: 8px 0; border-radius: 10px; text-align: center; border: 1px solid #e6eae8; background: #fff; cursor: pointer; }
.date-cell .week { display: block; font-size: 11px; color: #8a9690; }
.date-cell .day { display: block; font-size: 17px; font-weight: 600; margin: 2px 0; }
.date-cell .state { display: block; font-size: 10px; color: var(--brand); }
.date-cell.off { opacity: 0.45; cursor: not-allowed; }
.date-cell.off .state { color: #b5bdb9; }
.date-cell.picked { border-color: var(--brand); background: #e8f7f0; }

/* 时段 */
.slot-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; }
.slot { padding: 9px 0; border-radius: 8px; border: 1px solid #e6eae8; background: #fff; font-size: 13px; color: #44534c; cursor: pointer; }
.slot.picked { border-color: var(--brand); background: #e8f7f0; color: var(--brand); font-weight: 600; }
.muted { font-size: 12px; color: #8a9690; }

/* 表单 */
.field { display: flex; align-items: flex-start; gap: 12px; padding: 10px 0; border-bottom: 1px solid #f2f4f3; }
.field:last-child { border-bottom: none; }
.field span { flex: 0 0 64px; font-size: 14px; color: #44534c; padding-top: 4px; }
.field input, .field textarea { flex: 1; border: none; outline: none; font-size: 14px; background: none; resize: none; color: #1b2a24; }
.field input::placeholder, .field textarea::placeholder { color: #b5bdb9; }

.tip { text-align: center; color: #ff5a3c; font-size: 13px; margin: 6px 0; }
.coupon-tip { font-size: 12px; color: #8a9690; }
.coupon-off { font-size: 12px; color: var(--brand); font-weight: 600; }

/* 底部结算 */
.settle { position: fixed; bottom: 0; left: 50%; transform: translateX(-50%); width: 100%; max-width: 520px; display: flex; align-items: center; justify-content: space-between; padding: 10px 16px calc(10px + env(safe-area-inset-bottom)); background: #fff; border-top: 1px solid #eef1ef; }
.amount { display: flex; align-items: baseline; gap: 4px; }
.label { font-size: 13px; color: #8a9690; }
.price { font-size: 22px; font-weight: 700; color: #ff5a3c; }
.btn.submit { border: none; background: var(--brand); color: #fff; font-size: 15px; font-weight: 600; padding: 12px 42px; border-radius: 24px; cursor: pointer; }
.btn.submit:disabled { opacity: 0.6; cursor: not-allowed; }
</style>
