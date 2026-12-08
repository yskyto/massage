<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import {
  addQualifications,
  getCredit,
  getQualifications,
  getSchedule,
  getTechnicianMe,
  updateOnlineStatus,
  updateSchedule,
  updateTechnicianProfile,
  extendTechOrder,
  fetchTechnicianOrders,
  acceptOrder,
  rejectOrder,
  fulfillOrder,
  reportLocation,
  getSettleSummary,
  type Qualification,
  type Schedule,
  type TechnicianCredit,
  type TechnicianInfo,
  type TechOrder
} from '@/api/technician'

const router = useRouter()
const app = useAppStore()

const loading = ref(true)
const tech = ref<TechnicianInfo | null>(null)
const credit = ref<TechnicianCredit | null>(null)
const settle = ref<number | null>(null)
const quals = ref<Qualification[]>([])
const schedule = ref<Schedule[]>([])
const message = ref('')
const error = ref('')

// ---------- 订单工作台（C8） ----------
const orderTab = ref<'pending' | 'processing' | 'history'>('pending')
const pendingOrders = ref<TechOrder[]>([])
const processingOrders = ref<TechOrder[]>([])
const historyOrders = ref<TechOrder[]>([])
const orderLoading = ref(false)

const ORDER_STATUS_TEXT: Record<number, string> = {
  0: '待支付', 1: '待接单', 2: '已接单', 3: '出发中', 4: '已到达',
  5: '服务中', 7: '待评价', 8: '已完成', 9: '已取消'
}

const NEXT_EVENT: Record<number, { label: string; event: 'depart' | 'arrive' | 'start_service' | 'finish_service' }> = {
  2: { label: '出发', event: 'depart' },
  3: { label: '到达', event: 'arrive' },
  4: { label: '开始服务', event: 'start_service' },
  5: { label: '结束服务', event: 'finish_service' }
}

async function loadOrders() {
  orderLoading.value = true
  try {
    const target = orderTab.value === 'pending' ? pendingOrders
      : orderTab.value === 'processing' ? processingOrders : historyOrders
    const page = await fetchTechnicianOrders(orderTab.value, 1, 20)
    target.value = page.list || []
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    orderLoading.value = false
  }
}

function switchOrderTab(tab: 'pending' | 'processing' | 'history') {
  orderTab.value = tab
  loadOrders()
}

async function doAccept(order: TechOrder) {
  error.value = ''
  try {
    await acceptOrder(order.id)
    message.value = '已接单，请按预约时间出发'
    await Promise.all([loadOrders(), loadAll()])
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function doReject(order: TechOrder) {
  error.value = ''
  try {
    await rejectOrder(order.id)
    message.value = '已拒单'
    await loadOrders()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function doFulfill(order: TechOrder) {
  error.value = ''
  const next = NEXT_EVENT[order.orderStatus ?? -1]
  if (!next) return
  try {
    await fulfillOrder(order.id, next.event)
    message.value = next.label + '状态已上报'
    // 结束后尝试上报当前位置
    reportGps(order, true)
    await Promise.all([loadOrders(), loadAll()])
  } catch (e) {
    error.value = (e as Error).message
  }
}

// ---------- 加钟（服务中订单追加时长；技师端发起并自动支付 mock） ----------
const extendTarget = ref<TechOrder | null>(null)
const extendMinutes = ref(30)
const extendSaving = ref(false)

function openExtend(order: TechOrder) {
  extendTarget.value = order
  extendMinutes.value = 30
}

function closeExtend() {
  extendTarget.value = null
  extendMinutes.value = 0
}

async function doExtend() {
  const target = extendTarget.value
  if (!target) return
  if (!extendMinutes.value || extendMinutes.value < 15 || extendMinutes.value > 180) {
    error.value = '加钟时长需在 15~180 分钟之间'
    return
  }
  error.value = ''
  extendSaving.value = true
  try {
    const child = await extendTechOrder(target.id, extendMinutes.value)
    message.value = `加钟成功：追加 ${extendMinutes.value} 分钟，支付 ¥${child.payAmount ?? child.totalAmount ?? '—'}`
    closeExtend()
    await Promise.all([loadOrders(), loadAll()])
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    extendSaving.value = false
  }
}

/** GPS 上报：优先浏览器定位，失败用南阳周边模拟坐标（开发期） */
function reportGps(order: TechOrder, silent = false) {
  const fallback = () => {
    const lat = 32.98 + (Math.random() - 0.5) * 0.02
    const lng = 112.53 + (Math.random() - 0.5) * 0.02
    return reportLocation(order.id, lat, lng).then(() => {
      if (!silent) message.value = '位置已上报'
    })
  }
  if (!navigator.geolocation) return fallback()
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      reportLocation(order.id, pos.coords.latitude, pos.coords.longitude).then(() => {
        if (!silent) message.value = '位置已上报'
      })
    },
    () => fallback(),
    { enableHighAccuracy: false, timeout: 3000 }
  )
}

// ---------- 资料维护表单 ----------
const profileForm = ref({
  introduce: '',
  skillTags: '',
  album: '',
  avatar: ''
})

// ---------- 时段表单（按具体日期排班，一天可多段） ----------
const scheduleRows = ref<Schedule[]>([])
const scheduleDirty = ref(false)

const statusText = computed(() => {
  if (!tech.value) return ''
  const s = tech.value.status
  if (s === 0) return '待审核'
  if (s === 1) return '已通过'
  if (s === 4) return '已驳回'
  return '未知'
})

const statusClass = computed(() => {
  const s = tech.value?.status
  if (s === 1) return 'ok'
  if (s === 4) return 'bad'
  return 'pending'
})

const onlineText = computed(() => {
  const s = tech.value?.onlineStatus
  if (s === 0) return '离线'
  if (s === 1) return '空闲'
  if (s === 2) return '服务中'
  return '未知'
})

function toast(msg: string, isError = false) {
  message.value = isError ? '' : msg
  error.value = isError ? msg : ''
}

async function loadAll() {
  loading.value = true
  error.value = ''
  try {
    const me = await getTechnicianMe()
    tech.value = me
    if (me) {
      profileForm.value = {
        introduce: me.introduce || '',
        skillTags: (me.skillTags || []).join(','),
        album: (me.album || []).join(','),
        avatar: me.avatar || ''
      }
      const [q, s] = await Promise.all([getQualifications(), getSchedule()])
      quals.value = q || []
      schedule.value = s || []
      scheduleRows.value = (s || []).map((x) => ({ date: x.date, startTime: x.startTime, endTime: x.endTime }))
      scheduleDirty.value = false
      try {
        credit.value = await getCredit()
      } catch {
        credit.value = null
      }
      if (me.status === 1) {
        try {
          settle.value = await getSettleSummary()
        } catch {
          settle.value = null
        }
        loadOrders()
      }
    }
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  app.restoreTech()
  loadAll()
})

// ---------- 退出登录 ----------
function logout() {
  app.clearTechToken()
  router.replace('/technician/login')
}

// ---------- 资料维护 ----------
async function saveProfile() {
  error.value = ''
  loading.value = true
  try {
    const result = await updateTechnicianProfile({
      introduce: profileForm.value.introduce,
      skillTags: profileForm.value.skillTags.split(/[,，]/).map((s) => s.trim()).filter(Boolean),
      album: profileForm.value.album.split(/[,，]/).map((s) => s.trim()).filter(Boolean),
      avatar: profileForm.value.avatar || undefined
    })
    tech.value = result
    message.value = '资料已保存'
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

// ---------- 资质补交 ----------
async function submitQuals() {
  const items = quals.value
    .filter((q) => q.fileUrl && q.status !== 1)
    .map((q) => ({ type: q.type, fileUrl: q.fileUrl }))
  if (!items.length) {
    toast('没有待补交的资质（仅未通过的可重交）', true)
    return
  }
  error.value = ''
  loading.value = true
  try {
    const result = await addQualifications(items)
    quals.value = result || []
    message.value = '资质已重新提交'
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

// ---------- 时段 ----------
function addSlot() {
  const today = new Date()
  const key = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`
  scheduleRows.value.push({ date: key, startTime: '09:00', endTime: '18:00' })
  scheduleDirty.value = true
}
function removeSlot(index: number) {
  scheduleRows.value.splice(index, 1)
  scheduleDirty.value = true
}

async function saveSchedule() {
  error.value = ''
  loading.value = true
  try {
    const list = scheduleRows.value.filter((r) => r.date && r.startTime && r.endTime)
    await updateSchedule(list)
    schedule.value = list
    scheduleDirty.value = false
    message.value = '时段已保存'
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

// ---------- 在线状态 ----------
async function switchOnline(status: number) {
  error.value = ''
  try {
    await updateOnlineStatus(status)
    if (tech.value) {
      tech.value.onlineStatus = status
    }
    message.value = status === 0 ? '已下线' : status === 1 ? '已设为空闲接单' : '已设为服务中'
  } catch (e) {
    error.value = (e as Error).message
  }
}
</script>

<template>
  <div class="wrap">
    <div class="card head">
      <h2>技师工作台</h2>
      <p class="muted">技师独立登录体系：手机号 + 验证码 → 技师 JWT（待审核 / 已通过 / 已驳回均可登录）</p>
    </div>

    <p v-if="error" class="error card">{{ error }}</p>
    <p v-if="message" class="okmsg card">{{ message }}</p>

    <div v-if="loading && !tech" class="card loading">加载中…</div>

    <!-- 已入驻：工作台（登录即已入驻；0 待审核 / 1 通过 / 4 驳回） -->
    <template v-if="tech">
      <div class="card">
        <div class="tech-head">
          <div>
            <h3>{{ tech.nickname || tech.realName }}</h3>
            <p class="muted">
              {{ tech.realName }} · 城市 {{ tech.cityCode }} · 手机号 {{ tech.phone }}
            </p>
            <p class="muted">技能：{{ (tech.skillTags || []).join(' / ') || '未设置' }}</p>
          </div>
          <div class="head-right">
            <span class="status-tag" :class="statusClass">{{ statusText }}</span>
            <button class="btn small logout" @click="logout">退出登录</button>
          </div>
        </div>

        <div class="stats">
          <div class="stat">
            <div class="stat-num">{{ credit?.creditScore ?? tech.creditScore ?? '—' }}</div>
            <div class="stat-label">信用分</div>
          </div>
          <div class="stat">
            <div class="stat-num">{{ tech.avgScore ?? '—' }}</div>
            <div class="stat-label">均分</div>
          </div>
          <div class="stat">
            <div class="stat-num">{{ onlineText }}</div>
            <div class="stat-label">在线状态</div>
          </div>
          <div class="stat">
            <div class="stat-num">{{ settle === null ? '—' : '¥' + settle.toFixed(2) }}</div>
            <div class="stat-label">结算余额</div>
          </div>
        </div>

        <div v-if="tech.status === 1" class="online-row">
          <span class="muted">接单状态：</span>
          <button class="btn" :class="{ active: tech.onlineStatus === 0 }" @click="switchOnline(0)">离线</button>
          <button class="btn" :class="{ active: tech.onlineStatus === 1 }" @click="switchOnline(1)">空闲接单</button>
          <button class="btn" :class="{ active: tech.onlineStatus === 2 }" @click="switchOnline(2)">服务中</button>
        </div>
        <p v-else-if="tech.status === 4" class="muted">入驻被驳回，可补交资质后重新提交。</p>
        <p v-else class="muted">等待平台审核，审核通过后可上线接单。</p>
      </div>

      <!-- 订单工作台（C8）：待接单 / 进行中 / 历史 -->
      <div v-if="tech.status === 1" class="card">
        <div class="order-tabs">
          <button class="tab-btn" :class="{ active: orderTab === 'pending' }" @click="switchOrderTab('pending')">
            待接单 <span class="tab-badge">{{ pendingOrders.length }}</span>
          </button>
          <button class="tab-btn" :class="{ active: orderTab === 'processing' }" @click="switchOrderTab('processing')">
            进行中 <span class="tab-badge">{{ processingOrders.length }}</span>
          </button>
          <button class="tab-btn" :class="{ active: orderTab === 'history' }" @click="switchOrderTab('history')">
            历史 <span class="tab-badge">{{ historyOrders.length }}</span>
          </button>
          <button class="btn small refresh" :disabled="orderLoading" @click="loadOrders">刷新</button>
        </div>

        <div v-if="orderLoading" class="muted pad">加载中…</div>
        <div v-else-if="orderTab === 'pending'">
          <div v-if="!pendingOrders.length" class="muted pad">暂无待接单订单，保持空闲接单状态等待系统派单</div>
          <div v-for="o in pendingOrders" :key="o.id" class="order-card">
            <div class="order-head">
              <div class="order-title">
                <strong>{{ o.serviceName || '上门服务' }}</strong>
                <span class="order-dur">{{ o.serviceDuration || '—' }} 分钟</span>
                <span class="order-type" :class="o.technicianId ? 'self' : 'dispatch'">
                  {{ o.technicianId ? '用户自选' : '系统派单' }}
                </span>
              </div>
              <div class="order-amount">¥{{ o.payAmount ?? o.totalAmount ?? '—' }}</div>
            </div>
            <div class="order-info">
              <div>预约：{{ o.bookDate }} {{ o.bookStart }}–{{ o.bookEnd }}</div>
              <div>上门：{{ o.addressSnapshot }}</div>
              <div>联系人：{{ o.contactName }} {{ o.contactPhone }}</div>
              <div v-if="o.remark" class="muted">备注：{{ o.remark }}</div>
            </div>
            <div class="order-actions">
              <button class="btn primary small" :disabled="orderLoading" @click="doAccept(o)">接单</button>
              <button class="btn danger small" :disabled="orderLoading" @click="doReject(o)">拒单</button>
            </div>
          </div>
        </div>

        <div v-else-if="orderTab === 'processing'">
          <div v-if="!processingOrders.length" class="muted pad">暂无进行中订单</div>
          <div v-for="o in processingOrders" :key="o.id" class="order-card">
            <div class="order-head">
              <div class="order-title">
                <strong>{{ o.serviceName || '上门服务' }}</strong>
                <span class="order-status">{{ ORDER_STATUS_TEXT[o.orderStatus ?? -1] }}</span>
              </div>
              <div class="order-amount">¥{{ o.payAmount ?? o.totalAmount ?? '—' }}</div>
            </div>
            <div class="order-info">
              <div>预约：{{ o.bookDate }} {{ o.bookStart }}–{{ o.bookEnd }}</div>
              <div>上门：{{ o.addressSnapshot }}</div>
              <div>联系人：{{ o.contactName }} {{ o.contactPhone }}</div>
            </div>
            <div class="order-actions">
              <button v-if="NEXT_EVENT[o.orderStatus ?? -1]" class="btn primary small" :disabled="orderLoading"
                @click="doFulfill(o)">
                {{ NEXT_EVENT[o.orderStatus ?? -1].label }}并上报
              </button>
              <button v-if="o.orderStatus === 5" class="btn small" :disabled="orderLoading" @click="openExtend(o)">加钟</button>
              <button class="btn small" :disabled="orderLoading" @click="reportGps(o)">上报位置</button>
              <span v-if="o.orderStatus === 7" class="muted">服务已完成，等待用户评价</span>
            </div>
          </div>
        </div>

        <div v-else>
          <div v-if="!historyOrders.length" class="muted pad">暂无历史订单</div>
          <div v-for="o in historyOrders" :key="o.id" class="order-card">
            <div class="order-head">
              <div class="order-title">
                <strong>{{ o.serviceName || '上门服务' }}</strong>
                <span class="order-status">{{ ORDER_STATUS_TEXT[o.orderStatus ?? -1] }}</span>
              </div>
              <div class="order-amount">¥{{ o.payAmount ?? o.totalAmount ?? '—' }}</div>
            </div>
            <div class="order-info">
              <div>预约：{{ o.bookDate }} {{ o.bookStart }}–{{ o.bookEnd }}</div>
              <div>完成时间：{{ o.completeTime || '—' }}</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 加钟弹窗 -->
      <div v-if="extendTarget" class="modal-mask" @click.self="closeExtend">
        <div class="modal">
          <h3>加钟（{{ extendTarget.serviceName }}）</h3>
          <p class="muted">服务中追加时长，金额按订单单价计算并自动支付（mock）</p>
          <div class="field">
            <label>追加时长（分钟，15~180）</label>
            <input v-model.number="extendMinutes" type="number" min="15" max="180" step="15" />
          </div>
          <div class="modal-actions">
            <button class="btn" @click="closeExtend">取消</button>
            <button class="btn primary" :disabled="extendSaving" @click="doExtend">
              {{ extendSaving ? '提交中…' : '确认加钟并支付' }}
            </button>
          </div>
        </div>
      </div>

      <!-- 资料维护 -->
      <div class="card">
        <h3>资料维护</h3>
        <div class="field">
          <label>个人简介</label>
          <textarea v-model="profileForm.introduce" rows="3" />
        </div>
        <div class="field">
          <label>技能标签（逗号分隔）</label>
          <input v-model="profileForm.skillTags" />
        </div>
        <div class="field">
          <label>服务相册（URL，逗号分隔）</label>
          <input v-model="profileForm.album" />
        </div>
        <div class="field">
          <label>头像 URL</label>
          <input v-model="profileForm.avatar" />
        </div>
        <button class="btn primary" :disabled="loading" @click="saveProfile">保存资料</button>
      </div>

      <!-- 资质 -->
      <div class="card">
        <h3>资质材料</h3>
        <div v-if="!quals.length" class="muted">暂无资质材料</div>
        <div v-for="q in quals" :key="q.id" class="qual-row">
          <span class="muted">
            {{ q.type === 1 ? '身份证' : q.type === 2 ? '健康证' : '技能证书' }}
            <span v-if="q.status === 1" class="ok">已通过</span>
            <span v-else-if="q.status === 4" class="bad">已驳回 {{ q.remark }}</span>
            <span v-else class="pending">审核中</span>
          </span>
          <input v-model="q.fileUrl" :placeholder="q.fileUrl" />
        </div>
        <button v-if="quals.some((q) => q.status !== 1)" class="btn" :disabled="loading" @click="submitQuals">
          重交资质
        </button>
      </div>

      <!-- 时段 -->
      <div class="card">
        <h3>可接时段（按日期排班，全量覆盖）</h3>
        <div v-for="(row, i) in scheduleRows" :key="i" class="schedule-row">
          <input v-model="row.date" type="date" class="date-input" />
          <input v-model="row.startTime" type="time" @change="scheduleDirty = true" />
          <span class="muted">—</span>
          <input v-model="row.endTime" type="time" @change="scheduleDirty = true" />
          <button class="btn danger" @click="removeSlot(i)">删</button>
        </div>
        <div class="schedule-actions">
          <button class="btn" @click="addSlot">＋ 添加一天</button>
          <button class="btn primary" :disabled="loading" @click="saveSchedule">保存时段</button>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.wrap {
  max-width: 640px;
  margin: 0 auto;
  padding: 16px;
}

.card {
  background: var(--card);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  padding: 18px;
  margin-bottom: 14px;
}

h2 {
  font-size: 19px;
  margin-bottom: 4px;
}

h3 {
  font-size: 16px;
  margin-bottom: 12px;
}

.muted {
  color: var(--text-2);
  font-size: 13px;
}

.field {
  margin-bottom: 12px;
}

/* 加钟弹窗 */
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}

.modal {
  width: 360px;
  max-width: 92vw;
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 8px 30px rgba(0, 0, 0, 0.18);
}

.modal h3 {
  margin-bottom: 6px;
}

.modal .muted {
  margin-bottom: 14px;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 6px;
}

.field label {
  display: block;
  font-size: 13px;
  color: var(--text-2);
  margin-bottom: 5px;
}

input,
textarea {
  width: 100%;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 14px;
  outline: none;
  box-sizing: border-box;
  font-family: inherit;
  background: var(--bg);
  color: var(--text);
}

input:focus,
textarea:focus {
  border-color: var(--primary);
}

.btn {
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 6px;
  padding: 8px 14px;
  font-size: 14px;
  cursor: pointer;
}

.btn.primary {
  background: var(--primary);
  border-color: var(--primary);
  color: #fff;
}

.btn.block {
  width: 100%;
  padding: 10px;
}

.btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.btn.active {
  border-color: var(--primary);
  color: var(--primary);
  background: var(--primary-weak);
}

.error {
  color: var(--danger);
  font-size: 13px;
}

.okmsg {
  color: var(--ok);
  font-size: 13px;
}

.loading {
  text-align: center;
  color: var(--text-3);
  padding: 40px;
}

.tech-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.head-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.logout {
  color: var(--danger);
  border-color: var(--danger);
}

.status-tag {
  font-size: 13px;
  padding: 4px 10px;
  border-radius: 999px;
  white-space: nowrap;
}

.status-tag.ok {
  color: var(--ok);
  border: 1px solid var(--ok);
}

.status-tag.bad {
  color: var(--danger);
  border: 1px solid var(--danger);
}

.status-tag.pending {
  color: var(--warning);
  border: 1px solid var(--warning);
}

.stats {
  display: flex;
  gap: 12px;
  margin: 14px 0;
}

.stat {
  flex: 1;
  text-align: center;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 10px 0;
}

.stat-num {
  font-size: 20px;
  font-weight: 600;
}

.stat-label {
  font-size: 12px;
  color: var(--text-3);
  margin-top: 2px;
}

.online-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  flex-wrap: wrap;
}

.qual-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.qual-row input {
  flex: 1;
  min-width: 200px;
}

.ok {
  color: var(--ok);
}

.bad {
  color: var(--danger);
}

.pending {
  color: var(--warning);
}

.schedule-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.date-input {
  width: 150px;
}

.schedule-row input[type='time'] {
  width: 130px;
}

.schedule-actions {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

.btn.danger {
  background: #fdecec;
  border: 1px solid #f3c2c2;
  color: #d4380d;
}

/* ---------- 订单工作台 ---------- */
.order-tabs {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.tab-btn {
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 999px;
  padding: 6px 14px;
  font-size: 14px;
  cursor: pointer;
}

.tab-btn.active {
  border-color: var(--primary);
  color: var(--primary);
  background: var(--primary-weak);
}

.tab-badge {
  font-size: 12px;
  background: var(--primary);
  color: #fff;
  border-radius: 999px;
  padding: 1px 7px;
  margin-left: 4px;
}

.btn.small {
  padding: 5px 12px;
  font-size: 13px;
}

.btn.refresh {
  margin-left: auto;
}

.pad {
  padding: 12px 0;
}

.order-card {
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 10px;
}

.order-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
}

.order-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.order-dur {
  font-size: 12px;
  color: var(--text-2);
}

.order-type {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 999px;
}

.order-type.self {
  color: var(--primary);
  border: 1px solid var(--primary);
}

.order-type.dispatch {
  color: var(--warning);
  border: 1px solid var(--warning);
}

.order-amount {
  font-size: 17px;
  font-weight: 600;
  color: var(--primary);
  white-space: nowrap;
}

.order-status {
  font-size: 12px;
  color: var(--ok);
  border: 1px solid var(--ok);
  border-radius: 999px;
  padding: 2px 8px;
}

.order-info {
  margin: 8px 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--text);
}

.order-info .muted {
  font-size: 12px;
}

.order-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
