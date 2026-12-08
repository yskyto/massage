<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import flatpickr from 'flatpickr'
import 'flatpickr/dist/flatpickr.min.css'
import type { Instance as FlatpickrInstance } from 'flatpickr/dist/types/instance'
import {
  pageTechnicians,
  getTechnicianDetail,
  auditTechnician,
  createTechnician,
  getTechnicianSchedule,
  updateTechnicianSchedule,
  updateTechnicianOnlineStatus,
  bindTechnicianStore,
  updateTechnicianProfile,
  uploadFile,
  listStores,
  getRegionChildren,
  loadCityNameMap,
  cityNameOf,
  type TechnicianItem,
  type QualificationItem,
  type StoreItem,
  type RegionItem
} from '@/api/admin'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

const list = ref<TechnicianItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const statusFilter = ref<number | undefined>(undefined)
const loading = ref(false)
const error = ref('')

// 详情抽屉
const detailVisible = ref(false)
const detail = ref<TechnicianItem | null>(null)
const detailLoading = ref(false)

// 审核弹窗
const auditVisible = ref(false)
const auditTarget = ref<TechnicianItem | null>(null)
const auditAction = ref<'pass' | 'reject'>('pass')
const rejectReason = ref('')
const auditSubmitting = ref(false)

// 添加技师弹窗
const createVisible = ref(false)
const createSubmitting = ref(false)
const createError = ref('')
const createForm = ref({
  phone: '',
  nickname: '',
  realName: '',
  idCard: '',
  cityCode: '',
  skillTags: '',
  introduce: '',
  healthCertUrl: '',
  idCardUrl: '',
  healthCertFileUrl: '',
  avatar: ''
})

// 资料编辑弹窗（个人照片主图 + 相册 + 简介 + 技能标签 + 富文本详情）
const profileVisible = ref(false)
const profileTarget = ref<TechnicianItem | null>(null)
const profileSubmitting = ref(false)
const profileError = ref('')
const profileForm = ref<{
  avatar: string
  introduce: string
  skillTags: string
  album: string[]
  detailRich: string
  province: string
  ethnicity: string
  education: string
  heightCm: string
  weightKg: string
  commissionRatio: string
}>({ avatar: '', introduce: '', skillTags: '', album: [], detailRich: '', province: '', ethnicity: '', education: '', heightCm: '', weightKg: '', commissionRatio: '' })
const avatarFileInput = ref<HTMLInputElement | null>(null)
const albumFileInput = ref<HTMLInputElement | null>(null)
const profileUploading = ref(false)

// 富文本编辑器（contenteditable + 轻量工具栏）
const richEditor = ref<HTMLDivElement | null>(null)
const richImageInput = ref<HTMLInputElement | null>(null)
const richUploading = ref(false)

function execRich(cmd: string, value?: string) {
  richEditor.value?.focus()
  document.execCommand(cmd, false, value)
}
async function uploadRichImage() {
  const input = richImageInput.value
  if (!input?.files?.length) return
  richUploading.value = true
  profileError.value = ''
  try {
    const res = await uploadFile(input.files[0])
    execRich('insertImage', res.url)
  } catch (e) {
    profileError.value = (e as Error).message
  } finally {
    richUploading.value = false
    input.value = ''
  }
}
function clearRich() {
  if (richEditor.value) richEditor.value.innerHTML = ''
}

// 创建表单主图上传
const createAvatarInput = ref<HTMLInputElement | null>(null)
const createAvatarUploading = ref(false)
async function uploadCreateAvatar() {
  const input = createAvatarInput.value
  if (!input?.files?.length) return
  createAvatarUploading.value = true
  createError.value = ''
  try {
    const res = await uploadFile(input.files[0])
    createForm.value.avatar = res.url
  } catch (e) {
    createError.value = (e as Error).message
  } finally {
    createAvatarUploading.value = false
    input.value = ''
  }
}

// ---------- 省市区县字典级联（省 -> 市，cityCode=市编码） ----------
const provinces = ref<RegionItem[]>([])
const cities = ref<RegionItem[]>([])
const selProvince = ref('')
const selCity = ref('')
async function loadProvinces() {
  try {
    provinces.value = await getRegionChildren('')
  } catch {
    provinces.value = []
  }
}
async function onProvinceChange() {
  cities.value = []
  selCity.value = ''
  createForm.value.cityCode = ''
  if (selProvince.value) {
    try {
      cities.value = await getRegionChildren(selProvince.value)
    } catch {
      cities.value = []
    }
  }
}
function onCityChange() {
  createForm.value.cityCode = selCity.value
}

const canDetail = app.hasPerm('technician:detail')
const canAudit = app.hasPerm('technician:audit')
const canCreate = app.hasPerm('technician:create')
const canSchedule = app.hasPerm('technician:schedule')
const canOnline = app.hasPerm('technician:online')
const canBindStore = app.hasPerm('technician:store')
const canProfile = app.hasPerm('technician:profile')

// 排班弹窗（日历排班：按具体日期配置，一天可多段）
const scheduleVisible = ref(false)
const scheduleTarget = ref<TechnicianItem | null>(null)
const scheduleSaving = ref(false)
const scheduleError = ref('')
const scheduleRows = ref<{ date: string; startTime: string; endTime: string }[]>([])
// 日历状态（今天起，不可回翻到过去）
const schedCalYear = ref(new Date().getFullYear())
const schedCalMonth = ref(new Date().getMonth())
const selectedDate = ref('')
function schedCalMove(dir: -1 | 1) {
  let m = schedCalMonth.value + dir
  let y = schedCalYear.value
  if (m < 0) { m = 11; y-- }
  if (m > 11) { m = 0; y++ }
  const now = new Date()
  if (y < now.getFullYear() || (y === now.getFullYear() && m < now.getMonth())) return
  schedCalYear.value = y
  schedCalMonth.value = m
  const cells = schedCalCells.value.filter((c): c is { key: string; day: number; isToday: boolean; slots: { startTime: string; endTime: string }[] } => !!c)
  const first = cells.find((c) => c.slots.length)
  selectedDate.value = first ? first.key : `${y}-${String(m + 1).padStart(2, '0')}-01`
}
const schedCalCells = computed(() => {
  const y = schedCalYear.value
  const m = schedCalMonth.value
  const first = new Date(y, m, 1)
  const lead = (first.getDay() + 6) % 7 // 周一起始
  const days = new Date(y, m + 1, 0).getDate()
  const now = new Date()
  const cells: ({ key: string; day: number; isToday: boolean; slots: { startTime: string; endTime: string }[] } | null)[] = []
  for (let i = 0; i < lead; i++) cells.push(null)
  for (let d = 1; d <= days; d++) {
    const key = `${y}-${String(m + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`
    cells.push({
      key,
      day: d,
      isToday: y === now.getFullYear() && m === now.getMonth() && d === now.getDate(),
      slots: scheduleRows.value.filter((r) => r.date === key)
    })
  }
  while (cells.length % 7 !== 0) cells.push(null)
  return cells
})
const selectedSlots = computed(() => scheduleRows.value.filter((r) => r.date === selectedDate.value))
function selectDate(key: string) {
  selectedDate.value = key
}
function addSlotOnSelected() {
  if (!selectedDate.value) return
  scheduleRows.value.push({ date: selectedDate.value, startTime: '', endTime: '' })
}
function removeSlot(index: number) {
  scheduleRows.value.splice(index, 1)
}
const schedWeekText = ['一', '二', '三', '四', '五', '六', '日']

// 时间选择器指令（flatpickr 24 小时制，仅选时间）
const vTimePick = {
  mounted(el: HTMLInputElement) {
    ;(el as unknown as { _fp?: FlatpickrInstance })._fp = flatpickr(el, {
      enableTime: true,
      noCalendar: true,
      dateFormat: 'H:i',
      time_24hr: true,
      minuteIncrement: 15,
      defaultDate: el.value || undefined,
      onChange: () => {
        el.dispatchEvent(new Event('input', { bubbles: true }))
      }
    })
  },
  unmounted(el: HTMLInputElement) {
    ;(el as unknown as { _fp?: FlatpickrInstance })._fp?.destroy()
  }
}

// 转移门店弹窗
const bindVisible = ref(false)
const bindTarget = ref<TechnicianItem | null>(null)
const bindStoreId = ref(0)
const storeOptions = ref<StoreItem[]>([])
const bindSaving = ref(false)
const bindError = ref('')

const statusText = (s?: number) =>
  s === 0 ? '待审核' : s === 1 ? '已审核' : s === 2 ? '已暂停' : s === 3 ? '封禁' : s === 4 ? '驳回待修改' : '—'

const onlineText = (s?: number) => (s === 0 ? '离线' : s === 1 ? '空闲' : s === 2 ? '服务中' : '—')

const qualTypeText = (t?: number) => (t === 1 ? '身份证' : t === 2 ? '健康证' : t === 3 ? '技能证书' : '—')
const qualStatusText = (s?: number) => (s === 0 ? '待审' : s === 1 ? '通过' : s === 2 ? '驳回' : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await pageTechnicians(page.value, size.value, keyword.value, statusFilter.value)
    list.value = res.records
    total.value = res.total
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function prev() {
  if (page.value > 1) {
    page.value -= 1
    load()
  }
}

function next() {
  if (page.value * size.value < total.value) {
    page.value += 1
    load()
  }
}

async function openDetail(t: TechnicianItem) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await getTechnicianDetail(t.id)
  } catch (e) {
    detail.value = null
    alert((e as Error).message)
  } finally {
    detailLoading.value = false
  }
}

function openAudit(t: TechnicianItem, action: 'pass' | 'reject') {
  auditTarget.value = t
  auditAction.value = action
  rejectReason.value = ''
  auditVisible.value = true
}

async function submitAudit() {
  if (!auditTarget.value) return
  const id = auditTarget.value.id
  if (auditAction.value === 'reject' && !rejectReason.value.trim()) {
    alert('驳回必须填写原因')
    return
  }
  auditSubmitting.value = true
  try {
    const updated = await auditTechnician(id, auditAction.value === 'pass' ? 1 : 4, rejectReason.value.trim())
    auditVisible.value = false
    // 行内更新状态，避免整页刷新
    const row = list.value.find((x) => x.id === id)
    if (row && updated) {
      row.status = updated.status
      row.creditScore = updated.creditScore
    }
    load()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    auditSubmitting.value = false
  }
}

// ---------- 添加技师 ----------
function openCreate() {
  createError.value = ''
  createForm.value = {
    phone: '',
    nickname: '',
    realName: '',
    idCard: '',
    cityCode: '',
    skillTags: '',
    introduce: '',
    healthCertUrl: '',
    idCardUrl: '',
    healthCertFileUrl: '',
    avatar: ''
  }
  selProvince.value = ''
  selCity.value = ''
  cities.value = []
  createVisible.value = true
}

async function submitCreate() {
  const f = createForm.value
  if (!f.phone.trim() || !/^1\d{10}$/.test(f.phone.trim())) {
    createError.value = '手机号必填且需为 11 位大陆手机号'
    return
  }
  if (!f.realName.trim()) {
    createError.value = '真实姓名必填'
    return
  }
  if (!f.cityCode.trim()) {
    createError.value = '城市编码必填（如 411300 南阳）'
    return
  }
  createError.value = ''
  createSubmitting.value = true
  try {
    const qualifications: QualificationItem[] = []
    if (f.idCardUrl.trim()) {
      qualifications.push({ type: 1, fileUrl: f.idCardUrl.trim() })
    }
    if (f.healthCertFileUrl.trim()) {
      qualifications.push({ type: 2, fileUrl: f.healthCertFileUrl.trim() })
    }
    await createTechnician({
      phone: f.phone.trim(),
      nickname: f.nickname.trim() || undefined,
      realName: f.realName.trim(),
      idCard: f.idCard.trim() || undefined,
      cityCode: f.cityCode.trim(),
      skillTags: f.skillTags.split(/[,，]/).map((s) => s.trim()).filter(Boolean) || undefined,
      introduce: f.introduce.trim() || undefined,
      healthCertUrl: f.healthCertUrl.trim() || undefined,
      avatar: f.avatar.trim() || undefined,
      qualifications: qualifications.length ? qualifications : undefined
    })
    createVisible.value = false
    search()
  } catch (e) {
    createError.value = (e as Error).message
  } finally {
    createSubmitting.value = false
  }
}

// ---------- 排班管理（日历排班，一天可多段） ----------
async function openSchedule(t: TechnicianItem) {
  scheduleTarget.value = t
  scheduleError.value = ''
  scheduleVisible.value = true
  scheduleSaving.value = false
  const now = new Date()
  schedCalYear.value = now.getFullYear()
  schedCalMonth.value = now.getMonth()
  try {
    const rows = await getTechnicianSchedule(t.id)
    scheduleRows.value = rows.length
      ? rows.map((r) => ({ date: r.date ?? '', startTime: r.startTime ?? '', endTime: r.endTime ?? '' }))
      : []
    const cells = schedCalCells.value.filter((c): c is { key: string; day: number; isToday: boolean; slots: { startTime: string; endTime: string }[] } => !!c)
    const first = cells.find((c) => c.slots.length)
    selectedDate.value = first ? first.key : `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`
  } catch (e) {
    scheduleError.value = (e as Error).message
    scheduleRows.value = []
    selectedDate.value = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`
  }
}

async function submitSchedule() {
  if (!scheduleTarget.value) return
  const payload = scheduleRows.value
    .filter((r) => r.date && r.startTime?.trim() && r.endTime?.trim())
    .map((r) => ({ date: r.date, startTime: r.startTime!.trim(), endTime: r.endTime!.trim() }))
  if (!payload.length) {
    scheduleError.value = '请至少配置一天的可接时段'
    return
  }
  scheduleSaving.value = true
  try {
    await updateTechnicianSchedule(scheduleTarget.value.id, payload)
    scheduleVisible.value = false
    alert('排班已保存')
  } catch (e) {
    scheduleError.value = (e as Error).message
  } finally {
    scheduleSaving.value = false
  }
}

// ---------- 上下线 ----------
async function toggleOnline(t: TechnicianItem) {
  if (t.status !== 1) {
    alert('技师未通过审核，不能上线')
    return
  }
  const target = t.onlineStatus === 1 ? 0 : 1
  if (!window.confirm(`确认${target === 1 ? '上线（空闲可接单）' : '下线（停止接单）'}技师 ${t.nickname || t.realName || ''}？`)) {
    return
  }
  try {
    await updateTechnicianOnlineStatus(t.id, target)
    t.onlineStatus = target
  } catch (e) {
    alert((e as Error).message)
  }
}

// ---------- 转移门店 ----------
async function openBind(t: TechnicianItem) {
  bindTarget.value = t
  bindStoreId.value = t.storeId || 0
  bindError.value = ''
  if (!storeOptions.value.length) {
    try {
      storeOptions.value = await listStores()
    } catch (e) {
      bindError.value = (e as Error).message
    }
  }
  bindVisible.value = true
}

async function submitBind() {
  if (!bindTarget.value) return
  if (!bindStoreId.value) {
    bindError.value = '请选择目标门店'
    return
  }
  bindSaving.value = true
  try {
    await bindTechnicianStore(bindTarget.value.id, bindStoreId.value)
    bindVisible.value = false
    const updated = await getTechnicianDetail(bindTarget.value.id)
    Object.assign(bindTarget.value, {
      storeId: updated.storeId,
      storeName: updated.storeName
    })
    alert('挂靠门店已更新')
  } catch (e) {
    bindError.value = (e as Error).message
  } finally {
    bindSaving.value = false
  }
}

// ---------- 佣金比例快捷修改 ----------
const commissionVisible = ref(false)
const commissionTarget = ref<TechnicianItem | null>(null)
const commissionForm = ref('')
const commissionSaving = ref(false)
const commissionError = ref('')
function openCommission(t: TechnicianItem) {
  commissionTarget.value = t
  commissionForm.value = t.commissionRatio != null ? String(t.commissionRatio) : ''
  commissionError.value = ''
  commissionVisible.value = true
}
async function submitCommission() {
  if (!commissionTarget.value) return
  const v = Number(commissionForm.value)
  if (!commissionForm.value.trim() || Number.isNaN(v) || v < 0 || v > 100) {
    commissionError.value = '请输入 0-100 的佣金比例'
    return
  }
  commissionSaving.value = true
  try {
    const updated = await updateTechnicianProfile(commissionTarget.value.id, { commissionRatio: v })
    commissionVisible.value = false
    const row = list.value.find((x) => x.id === commissionTarget.value!.id)
    if (row) row.commissionRatio = updated.commissionRatio
    if (detail.value && detail.value.id === commissionTarget.value.id) {
      detail.value = updated
    }
    alert('佣金比例已更新')
  } catch (e) {
    commissionError.value = (e as Error).message
  } finally {
    commissionSaving.value = false
  }
}

// ---------- 资料编辑（个人照片主图 + 相册 + 简介 + 技能标签） ----------
async function openProfile(t: TechnicianItem) {
  profileTarget.value = t
  profileError.value = ''
  // 详情含相册/资质完整数据，优先取详情；失败则回退行数据
  let d: TechnicianItem = t
  try {
    d = await getTechnicianDetail(t.id)
  } catch {
    /* 回退行数据 */
  }
  profileForm.value = {
    avatar: d.avatar || '',
    introduce: d.introduce || '',
    skillTags: (d.skillTags || []).join('、'),
    album: d.album || [],
    detailRich: d.detailRich || '',
    province: d.province || '',
    ethnicity: d.ethnicity || '',
    education: d.education || '',
    heightCm: d.heightCm != null ? String(d.heightCm) : '',
    weightKg: d.weightKg != null ? String(d.weightKg) : '',
    commissionRatio: d.commissionRatio != null ? String(d.commissionRatio) : ''
  }
  profileVisible.value = true
  // 富文本编辑器内容在 nextTick 挂载后填充
  setTimeout(() => {
    if (richEditor.value) richEditor.value.innerHTML = profileForm.value.detailRich
  }, 0)
}

async function submitProfile() {
  if (!profileTarget.value) return
  profileError.value = ''
  profileSubmitting.value = true
  try {
    const updated = await updateTechnicianProfile(profileTarget.value.id, {
      avatar: profileForm.value.avatar.trim() || undefined,
      introduce: profileForm.value.introduce.trim() || undefined,
      skillTags: profileForm.value.skillTags
        .split(/[,，]/)
        .map((s) => s.trim())
        .filter(Boolean) || undefined,
      album: profileForm.value.album.filter((u) => u.trim()),
      detailRich: richEditor.value?.innerHTML.trim() || undefined,
      province: profileForm.value.province.trim() || undefined,
      ethnicity: profileForm.value.ethnicity.trim() || undefined,
      education: profileForm.value.education.trim() || undefined,
      heightCm: profileForm.value.heightCm ? Number(profileForm.value.heightCm) : undefined,
      weightKg: profileForm.value.weightKg ? Number(profileForm.value.weightKg) : undefined,
      commissionRatio: profileForm.value.commissionRatio
        ? Number(profileForm.value.commissionRatio)
        : undefined
    })
    profileVisible.value = false
    // 同步列表行与详情缓存
    const row = list.value.find((x) => x.id === profileTarget.value!.id)
    if (row && updated) {
      row.avatar = updated.avatar
      row.skillTags = updated.skillTags
      row.introduce = updated.introduce
    }
    if (detail.value && detail.value.id === profileTarget.value.id) {
      detail.value = updated
    }
    load()
    alert('技师资料已保存')
  } catch (e) {
    profileError.value = (e as Error).message
  } finally {
    profileSubmitting.value = false
  }
}

async function uploadAvatar() {
  const input = avatarFileInput.value
  if (!input?.files?.length) return
  profileUploading.value = true
  profileError.value = ''
  try {
    const res = await uploadFile(input.files[0])
    profileForm.value.avatar = res.url
  } catch (e) {
    profileError.value = (e as Error).message
  } finally {
    profileUploading.value = false
    input.value = ''
  }
}

async function uploadAlbumImages() {
  const input = albumFileInput.value
  if (!input?.files?.length) return
  profileUploading.value = true
  profileError.value = ''
  try {
    for (const file of Array.from(input.files)) {
      const res = await uploadFile(file)
      profileForm.value.album.push(res.url)
    }
  } catch (e) {
    profileError.value = (e as Error).message
  } finally {
    profileUploading.value = false
    input.value = ''
  }
}

function removeAlbumImage(index: number) {
  profileForm.value.album.splice(index, 1)
}

onMounted(() => {
  load()
  loadProvinces()
  loadCityNameMap().catch(() => {})
})
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <input v-model="keyword" placeholder="昵称 / 手机号 / 姓名" @keyup.enter="search" />
        <select v-model="statusFilter" @change="search">
          <option :value="undefined">全部状态</option>
          <option :value="0">待审核</option>
          <option :value="1">已审核</option>
          <option :value="2">已暂停</option>
          <option :value="3">封禁</option>
          <option :value="4">驳回待修改</option>
        </select>
        <button class="btn primary" :disabled="loading" @click="search">查询</button>
        <button v-if="canCreate" class="btn primary" style="margin-left: 4px" @click="openCreate">添加技师</button>
        <span v-if="app.adminInfo?.dataScope === 1" class="muted">
          数据权限：本组织及子组织（{{ app.adminInfo.orgName || '未绑定组织' }}）
        </span>
        <span v-else-if="app.adminInfo?.dataScope === 2" class="muted">
          数据权限：仅本组织（{{ app.adminInfo.orgName || '未绑定组织' }}）
        </span>
        <span v-else-if="app.adminInfo?.dataScope === 0" class="muted">数据权限：全部</span>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th style="width: 56px">ID</th>
            <th>技师</th>
            <th>手机号</th>
            <th>真实姓名</th>
            <th>擅长项目</th>
            <th>城市</th>
            <th>门店</th>
            <th>状态</th>
            <th>信用分</th>
            <th>在线</th>
            <th>申请时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="t in list" :key="t.id">
            <td>{{ t.id }}</td>
            <td>
              <div class="tech-cell">
                <img v-if="t.avatar" :src="t.avatar" class="avatar-sm" alt="头像" />
                <span v-else class="avatar-ph">{{ (t.nickname || t.realName || '技')[0] }}</span>
                <span class="tech-name">{{ t.nickname || t.realName || '—' }}</span>
              </div>
            </td>
            <td>{{ t.phone }}</td>
            <td>{{ t.realName || '—' }}</td>
            <td>{{ (t.skillTags || []).join('、') || '—' }}</td>
            <td>{{ t.cityCode ? `${cityNameOf(t.cityCode)} (${t.cityCode})` : '—' }}</td>
            <td>{{ t.storeName || '个人技师' }}</td>
            <td>
              <span class="badge" :class="t.status === 1 ? 'badge-ok' : t.status === 0 ? 'badge-pending' : t.status === 4 ? 'badge-warn' : 'badge-off'">
                {{ statusText(t.status) }}
              </span>
            </td>
            <td>{{ t.creditScore ?? '—' }}</td>
            <td>{{ onlineText(t.onlineStatus) }}</td>
            <td>{{ t.createTime || '—' }}</td>
            <td class="ops">
              <button v-if="canDetail" class="btn" @click="openDetail(t)">详情</button>
              <template v-if="canAudit && t.status === 0">
                <button class="btn" @click="openAudit(t, 'pass')">通过</button>
                <button class="btn" @click="openAudit(t, 'reject')">驳回</button>
              </template>
              <span v-else-if="canAudit && t.status === 4" class="muted status-hint">待技师重新提交</span>
              <button v-if="canSchedule" class="btn" @click="openSchedule(t)">排班</button>
              <button v-if="canOnline && t.status === 1" class="btn" @click="toggleOnline(t)">
                {{ t.onlineStatus === 1 ? '下线' : '上线' }}
              </button>
              <button v-if="canBindStore" class="btn" @click="openBind(t)">转移门店</button>
            </td>
          </tr>
          <tr v-if="!loading && list.length === 0">
            <td colspan="12" class="empty">暂无技师（技师端入驻后在此审核）</td>
          </tr>
        </tbody>
      </table>

      <div class="pager">
        <span class="total">共 {{ total }} 条</span>
        <button :disabled="page <= 1" @click="prev">上一页</button>
        <span>第 {{ page }} 页</span>
        <button :disabled="page * size >= total" @click="next">下一页</button>
      </div>
    </section>

    <!-- 添加技师弹窗 -->
    <div v-if="createVisible" class="mask-center" @click.self="createVisible = false">
      <div class="modal create-modal">
        <div class="modal-head">
          <h3>添加技师（直录即通过，可上线接单）</h3>
          <button class="btn" @click="createVisible = false">关闭</button>
        </div>
        <div class="modal-body">
          <p class="muted note-line">管理端直录：创建即审核通过（status=1），填写的资质材料直接认可。城市编码需在你数据权限范围内（如 411300 南阳）。</p>
          <div class="form-grid">
            <label>手机号 *<input v-model="createForm.phone" placeholder="11 位大陆手机号" /></label>
            <label>真实姓名 *<input v-model="createForm.realName" placeholder="技师真实姓名" /></label>
            <label>昵称<input v-model="createForm.nickname" placeholder="展示昵称，默认 技师+尾号" /></label>
            <label>所属省 *<select v-model="selProvince" @change="onProvinceChange"><option value="">请选择省份</option><option v-for="p in provinces" :key="p.code" :value="p.code">{{ p.name }}</option></select></label>
            <label>所属市 *<select v-model="selCity" :disabled="!selProvince" @change="onCityChange"><option value="">请选择城市</option><option v-for="c in cities" :key="c.code" :value="c.code">{{ c.name }}</option></select></label>
            <label>城市编码 *<input v-model="createForm.cityCode" placeholder="选择市后自动填充，如 411300" /></label>
            <label>身份证号<input v-model="createForm.idCard" placeholder="18 位身份证（服务端仅存哈希）" /></label>
            <label>技能标签<input v-model="createForm.skillTags" placeholder="逗号分隔，如 中式推拿,精油SPA" /></label>
            <label>健康证 URL<input v-model="createForm.healthCertUrl" placeholder="https://…" /></label>
            <label>身份证材料 URL<input v-model="createForm.idCardUrl" placeholder="资质：身份证照片 https://…" /></label>
            <label>健康证材料 URL<input v-model="createForm.healthCertFileUrl" placeholder="资质：健康证照片 https://…" /></label>
            <label class="full-label">个人照片（主图）</label>
            <div class="avatar-edit-row full-label">
              <input v-model="createForm.avatar" placeholder="主图 URL，或点击右侧本地上传" />
              <input ref="createAvatarInput" type="file" accept="image/*" class="file-hidden" @change="uploadCreateAvatar" />
              <button class="btn" :disabled="createAvatarUploading" @click="createAvatarInput?.click()">
                {{ createAvatarUploading ? '上传中…' : '本地上传' }}
              </button>
              <img v-if="createForm.avatar" :src="createForm.avatar" class="avatar-sm" alt="主图预览" />
            </div>
          </div>
          <label class="full-label">个人简介</label>
          <textarea v-model="createForm.introduce" rows="2" placeholder="服务介绍、从业经验等（可选）" class="reason"></textarea>
          <p v-if="createError" class="error">{{ createError }}</p>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="createVisible = false">取消</button>
          <button class="btn primary" :disabled="createSubmitting" @click="submitCreate">确认添加</button>
        </div>
      </div>
    </div>

    <!-- 审核弹窗 -->
    <div v-if="auditVisible" class="mask-center" @click.self="auditVisible = false">
      <div class="modal">
        <div class="modal-head">
          <h3>{{ auditAction === 'pass' ? '审核通过' : '驳回' }}技师 {{ auditTarget?.nickname || auditTarget?.realName || '' }}</h3>
          <button class="btn" @click="auditVisible = false">关闭</button>
        </div>
        <div class="modal-body">
          <p v-if="auditAction === 'pass'" class="muted">
            通过后技师可上线接单。请确认资质材料（身份证 / 健康证 / 技能证书）已核验无误。
          </p>
          <template v-else>
            <p class="muted">驳回后技师可重新提交材料，状态回到待审核。请填写驳回原因（将展示给技师端）。</p>
            <textarea v-model="rejectReason" rows="3" placeholder="驳回原因，如：健康证缺失、身份证照片模糊" class="reason"></textarea>
          </template>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="auditVisible = false">取消</button>
          <button class="btn primary" :disabled="auditSubmitting" @click="submitAudit">
            {{ auditAction === 'pass' ? '确认通过' : '确认驳回' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 排班弹窗（日历排班） -->
    <div v-if="scheduleVisible" class="mask-center" @click.self="scheduleVisible = false">
      <div class="modal schedule-modal">
        <div class="modal-head">
          <h3>排班：{{ scheduleTarget?.nickname || scheduleTarget?.realName || '' }}</h3>
          <button class="btn" @click="scheduleVisible = false">关闭</button>
        </div>
        <div class="modal-body">
          <p class="muted note-line">按具体日期排班：点击日期选中，为其添加可接时段（一天可多段，如 上午 09:00-12:00 + 下午 14:00-18:00）。未配置的日期表示当天休息。覆盖式保存。</p>
          <div class="cal-wrap">
            <div class="cal-head">
              <button class="cal-nav" @click="schedCalMove(-1)">‹</button>
              <span class="cal-title">{{ schedCalYear }}年{{ schedCalMonth + 1 }}月</span>
              <button class="cal-nav" @click="schedCalMove(1)">›</button>
            </div>
            <div class="cal-week">
              <span v-for="w in schedWeekText" :key="w">{{ w }}</span>
            </div>
            <div class="cal-grid">
              <div
                v-for="(c, i) in schedCalCells"
                :key="i"
                class="cal-cell"
                :class="{ empty: !c, has: c && c.slots.length, sel: c && c.key === selectedDate, today: c && c.isToday }"
                @click="c && selectDate(c.key)"
              >
                <template v-if="c">
                  <span class="cal-day">{{ c.day }}</span>
                  <span v-if="c.slots.length" class="cal-dot-count">{{ c.slots.length }}段</span>
                </template>
              </div>
            </div>
            <div class="cal-detail">
              <div class="cal-detail-head">
                <span class="cal-date">{{ selectedDate || '请选择日期' }}</span>
                <button class="btn small" :disabled="!selectedDate" @click="addSlotOnSelected">＋ 添加时段</button>
              </div>
              <div v-if="selectedSlots.length" class="slot-list">
                <div v-for="(r, i) in selectedSlots" :key="selectedDate + '-' + i" class="slot-row">
                  <input v-time-pick v-model="r.startTime" placeholder="09:00" />
                  <span class="slot-sep">至</span>
                  <input v-time-pick v-model="r.endTime" placeholder="18:00" />
                  <button class="btn small danger" @click="removeSlot(scheduleRows.indexOf(r))">删除</button>
                </div>
              </div>
              <p v-else class="muted">该日期未排班（当天休息），可点击"添加时段"配置</p>
            </div>
          </div>
          <p v-if="scheduleError" class="error">{{ scheduleError }}</p>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="scheduleVisible = false">取消</button>
          <button class="btn primary" :disabled="scheduleSaving" @click="submitSchedule">保存排班</button>
        </div>
      </div>
    </div>

    <!-- 佣金比例修改弹窗 -->
    <div v-if="commissionVisible && commissionTarget" class="mask-center" @click.self="commissionVisible = false">
      <div class="modal commission-modal">
        <div class="modal-head">
          <h3>修改佣金比例：{{ commissionTarget.nickname || commissionTarget.realName || '' }}</h3>
          <button class="btn" @click="commissionVisible = false">关闭</button>
        </div>
        <div class="modal-body">
          <p class="muted note-line">佣金比例 = 技师到手比例（平台抽成 = 100% − 佣金比例）。当前值：{{ commissionTarget.commissionRatio != null ? commissionTarget.commissionRatio + '%' : '未设置' }}，默认 70%。</p>
          <div class="form-row">
            <label>佣金比例 % *</label>
            <input v-model="commissionForm" type="number" min="0" max="100" placeholder="如 70" />
          </div>
          <p v-if="commissionError" class="error">{{ commissionError }}</p>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="commissionVisible = false">取消</button>
          <button class="btn primary" :disabled="commissionSaving" @click="submitCommission">
            {{ commissionSaving ? '保存中…' : '确认修改' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 转移门店弹窗 -->
    <div v-if="bindVisible && bindTarget" class="mask-center" @click.self="bindVisible = false">
      <div class="modal">
        <div class="modal-head">
          <h3>转移门店：{{ bindTarget.nickname || bindTarget.realName || '' }}</h3>
          <button class="btn" @click="bindVisible = false">关闭</button>
        </div>
        <div class="modal-body">
          <p class="muted note-line">当前挂靠：{{ bindTarget.storeName || '个人技师（未挂门店）' }}。转移后该技师归属目标门店（门店管理员可在技师管理中统一排班/上下线）。</p>
          <div class="form-row">
            <label>目标门店 *</label>
            <select v-model="bindStoreId">
              <option :value="0">请选择门店</option>
              <option v-for="s in storeOptions" :key="s.id" :value="s.id">{{ s.storeName }}</option>
            </select>
          </div>
          <p v-if="bindError" class="error">{{ bindError }}</p>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="bindVisible = false">取消</button>
          <button class="btn primary" :disabled="bindSaving" @click="submitBind">确认转移</button>
        </div>
      </div>
    </div>

    <!-- 详情抽屉 -->
    <div v-if="detailVisible" class="mask" @click.self="detailVisible = false">
      <div class="drawer">
        <div class="drawer-head">
          <h3>技师详情</h3>
          <button class="btn" @click="detailVisible = false">关闭</button>
        </div>
        <div v-if="detailLoading" class="muted drawer-body">加载中…</div>
        <div v-else-if="detail" class="drawer-body">
          <div v-if="detail.avatar" class="detail-avatar">
            <img :src="detail.avatar" alt="个人照片主图" />
          </div>
          <div class="kv">
            <span class="k">ID</span><span>{{ detail.id }}</span>
            <span class="k">手机号</span><span>{{ detail.phone }}</span>
            <span class="k">昵称</span><span>{{ detail.nickname || '—' }}</span>
            <span class="k">真实姓名</span><span>{{ detail.realName || '—' }}</span>
            <span class="k">城市</span><span>{{ detail.cityCode || '—' }}</span>
            <span class="k">门店</span><span>{{ detail.storeName || '个人技师' }}</span>
            <span class="k">状态</span><span>{{ statusText(detail.status) }}</span>
            <span class="k">信用分</span><span>{{ detail.creditScore ?? '—' }}</span>
            <span class="k">平均评分</span><span>{{ detail.avgScore ?? '—' }}</span>
            <span class="k">佣金比例</span>
            <span>
              {{ detail.commissionRatio != null ? detail.commissionRatio + '%' : '—' }}
              <button v-if="canProfile" class="btn link" @click="openCommission(detail)">修改</button>
            </span>
            <span class="k">在线状态</span><span>{{ onlineText(detail.onlineStatus) }}</span>
            <span class="k">擅长项目</span><span>{{ (detail.skillTags || []).join('、') || '—' }}</span>
            <span class="k">籍贯</span><span>{{ detail.province || '—' }}</span>
            <span class="k">民族</span><span>{{ detail.ethnicity || '—' }}</span>
            <span class="k">学历</span><span>{{ detail.education || '—' }}</span>
            <span class="k">身高 / 体重</span><span>{{ detail.heightCm ? detail.heightCm + 'cm' : '—' }} / {{ detail.weightKg ? detail.weightKg + 'kg' : '—' }}</span>
            <span class="k">个人简介</span><span>{{ detail.introduce || '—' }}</span>
          </div>

          <div v-if="detail.detailRich" class="detail-rich">
            <h4 class="sub-title">富文本详情</h4>
            <div class="rich-preview" v-html="detail.detailRich"></div>
          </div>

          <h4 class="sub-title">资质材料（{{ (detail.qualifications || []).length }}）</h4>
          <table v-if="(detail.qualifications || []).length" class="table">
            <thead>
              <tr><th>类型</th><th>文件</th><th>审核状态</th><th>备注</th></tr>
            </thead>
            <tbody>
              <tr v-for="(q, i) in detail.qualifications" :key="q.id || i">
                <td>{{ qualTypeText(q.type) }}</td>
                <td><a :href="q.fileUrl" target="_blank" rel="noopener">查看</a></td>
                <td>
                  <span class="badge" :class="q.status === 1 ? 'badge-ok' : q.status === 2 ? 'badge-off' : 'badge-pending'">
                    {{ qualStatusText(q.status) }}
                  </span>
                </td>
                <td>{{ q.remark || '—' }}</td>
              </tr>
            </tbody>
          </table>
          <p v-else class="muted">暂无资质材料</p>

          <h4 class="sub-title">可接时段（{{ (detail.schedule || []).length }}）</h4>
          <table v-if="(detail.schedule || []).length" class="table">
            <thead>
              <tr><th>日期</th><th>开始</th><th>结束</th></tr>
            </thead>
            <tbody>
              <tr v-for="(s, i) in detail.schedule" :key="i">
                <td>{{ s.date }}</td>
                <td>{{ s.startTime }}</td>
                <td>{{ s.endTime }}</td>
              </tr>
            </tbody>
          </table>
          <p v-else class="muted">未设置可接时段</p>

          <h4 class="sub-title">相册（{{ (detail.album || []).length }}）</h4>
          <div v-if="(detail.album || []).length" class="album">
            <a v-for="(img, i) in detail.album" :key="i" :href="img" target="_blank" rel="noopener">
              <img :src="img" alt="服务相册" />
            </a>
          </div>
          <p v-else class="muted">暂无相册</p>

          <div class="drawer-foot">
            <button v-if="canProfile" class="btn primary" @click="openProfile(detail)">编辑资料（主图 / 相册）</button>
            <button class="btn" @click="detailVisible = false">关闭</button>
          </div>
        </div>
      </div>
    </div>

    <!-- 资料编辑弹窗（分区：主图 / 相册 / 个人档案 / 服务介绍） -->
    <div v-if="profileVisible && profileTarget" class="mask-center" @click.self="profileVisible = false">
      <div class="modal profile-modal">
        <div class="modal-head">
          <div class="head-identity">
            <img v-if="profileTarget.avatar" :src="profileTarget.avatar" class="head-avatar" alt="头像" />
            <div>
              <h3>{{ profileTarget.nickname || profileTarget.realName || '技师' }}</h3>
              <span class="muted head-sub">ID {{ profileTarget.id }} · {{ profileTarget.phone }}</span>
            </div>
          </div>
          <button class="btn" @click="profileVisible = false">关闭</button>
        </div>
        <div class="modal-body">
          <p class="muted note-line">以下内容同步展示在 C 端技师卡片与详情页，图片均存本地文件目录（暂代 OSS）。</p>

          <!-- 分区：主图 -->
          <h4 class="profile-section">个人照片（主图）</h4>
          <div class="avatar-edit-row">
            <img v-if="profileForm.avatar" :src="profileForm.avatar" class="profile-avatar-preview" alt="主图预览" />
            <div v-else class="profile-avatar-empty">未设置</div>
            <div class="avatar-inputs">
              <input v-model="profileForm.avatar" placeholder="主图 URL，或点击本地上传" />
              <div class="avatar-btns">
                <input ref="avatarFileInput" type="file" accept="image/*" class="file-hidden" @change="uploadAvatar" />
                <button class="btn" :disabled="profileUploading" @click="avatarFileInput?.click()">
                  {{ profileUploading ? '上传中…' : '本地上传' }}
                </button>
                <button v-if="profileForm.avatar" class="btn link danger" @click="profileForm.avatar = ''">清除</button>
              </div>
            </div>
          </div>

          <!-- 分区：相册 -->
          <h4 class="profile-section">相册（服务实拍，可多张）</h4>
          <div class="album-edit">
            <div v-for="(img, i) in profileForm.album" :key="i" class="album-item">
              <img :src="img" alt="相册图" />
              <button class="btn link danger" @click="removeAlbumImage(i)">移除</button>
            </div>
            <div class="album-add">
              <input ref="albumFileInput" type="file" accept="image/*" multiple class="file-hidden" @change="uploadAlbumImages" />
              <button class="btn" :disabled="profileUploading" @click="albumFileInput?.click()">
                {{ profileUploading ? '上传中…' : '＋ 添加图片' }}
              </button>
            </div>
          </div>

          <!-- 分区：个人档案 -->
          <h4 class="profile-section">个人档案（C 端详情页「资质档案」展示，留空则不展示）</h4>
          <div class="profile-grid">
            <div class="profile-item">
              <span class="profile-label">籍贯</span>
              <input v-model="profileForm.province" placeholder="如：河南南阳" />
            </div>
            <div class="profile-item">
              <span class="profile-label">民族</span>
              <input v-model="profileForm.ethnicity" placeholder="如：汉" />
            </div>
            <div class="profile-item">
              <span class="profile-label">学历</span>
              <select v-model="profileForm.education">
                <option value="">未设置</option>
                <option>初中</option>
                <option>高中</option>
                <option>中专</option>
                <option>大专</option>
                <option>本科</option>
                <option>硕士及以上</option>
              </select>
            </div>
            <div class="profile-item">
              <span class="profile-label">身高(cm)</span>
              <input v-model="profileForm.heightCm" type="number" min="0" max="250" placeholder="如：165" />
            </div>
            <div class="profile-item">
              <span class="profile-label">体重(kg)</span>
              <input v-model="profileForm.weightKg" type="number" min="0" max="200" placeholder="如：50" />
            </div>
            <div class="profile-item">
              <span class="profile-label">佣金比例%</span>
              <input v-model="profileForm.commissionRatio" type="number" min="0" max="100" placeholder="技师到手比例，如 70" />
            </div>
          </div>

          <!-- 分区：服务介绍 -->
          <h4 class="profile-section">服务介绍</h4>
          <label class="full-label">技能标签（擅长项目，逗号分隔）</label>
          <input v-model="profileForm.skillTags" placeholder="如：中式推拿,精油SPA" />
          <label class="full-label">个人简介</label>
          <textarea v-model="profileForm.introduce" rows="3" placeholder="服务介绍、从业经验等" class="reason"></textarea>
          <label class="full-label">富文本详情（服务内容 / 从业经验，所见即所得）</label>
          <div class="rich-toolbar">
            <button type="button" class="btn small" @click="execRich('bold')"><b>B</b></button>
            <button type="button" class="btn small" @click="execRich('italic')"><i>I</i></button>
            <button type="button" class="btn small" @click="execRich('formatBlock', '<h4>')">标题</button>
            <button type="button" class="btn small" @click="execRich('formatBlock', '<p>')">正文</button>
            <button type="button" class="btn small" @click="execRich('insertUnorderedList')">• 列表</button>
            <button type="button" class="btn small" :disabled="richUploading" @click="richImageInput?.click()">
              {{ richUploading ? '上传中…' : '插入图片' }}
            </button>
            <button type="button" class="btn small danger" @click="clearRich">清空</button>
            <input ref="richImageInput" type="file" accept="image/*" class="file-hidden" @change="uploadRichImage" />
          </div>
          <div ref="richEditor" class="rich-editor" contenteditable="true" data-placeholder="填写技师详细介绍：服务特色、手法专长、从业年限、温馨提示等，可插入图片排版"></div>
          <p v-if="profileError" class="error">{{ profileError }}</p>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="profileVisible = false">取消</button>
          <button class="btn primary" :disabled="profileSubmitting" @click="submitProfile">
            {{ profileSubmitting ? '保存中…' : '保存资料' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.error {
  color: var(--danger);
  font-size: 13px;
  margin-bottom: 10px;
}

.empty {
  text-align: center;
  color: var(--text-3);
  padding: 32px 0;
}

.ops {
  display: flex;
  gap: 8px;
  align-items: center;
}

.status-hint {
  font-size: 12px;
  white-space: nowrap;
}

.badge-pending {
  background: var(--warning-bg, #fef3c7);
  color: var(--warning, #b45309);
}

.badge-warn {
  background: #fde8e8;
  color: #b91c1c;
}

/* 审核弹窗 */
.mask-center {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 110;
}

.modal {
  width: 460px;
  max-width: 92vw;
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.18);
  overflow: hidden;
}

.schedule-modal {
  width: 560px;
}

.commission-modal {
  width: 420px;
}

.commission-modal .form-row input {
  flex: 1;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  box-sizing: border-box;
  outline: none;
}

.schedule-table input {
  width: 100%;
  padding: 7px 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  outline: none;
}

.form-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}

.form-row label {
  width: 90px;
  flex-shrink: 0;
  font-size: 13px;
  color: var(--text-2);
}

.form-row select {
  flex: 1;
  padding: 9px 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 14px;
  outline: none;
}

.modal-head,
.modal-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 20px;
}

.modal-head {
  border-bottom: 1px solid var(--border);
}

.modal-head h3 {
  font-size: 15px;
}

.modal-foot {
  border-top: 1px solid var(--border);
  justify-content: flex-end;
  gap: 10px;
}

.modal-body {
  padding: 20px;
}

.reason {
  width: 100%;
  margin-top: 12px;
  padding: 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  box-sizing: border-box;
  resize: vertical;
  font-family: inherit;
}

/* 添加技师弹窗 */
.create-modal {
  width: 560px;
}

.note-line {
  margin-bottom: 14px;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 14px;
}

.form-grid label {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  color: var(--text-2);
}

.form-grid input {
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  box-sizing: border-box;
}

.form-grid input:focus {
  outline: none;
  border-color: var(--primary);
}

.full-label {
  display: block;
  margin-top: 12px;
  font-size: 13px;
  color: var(--text-2);
}

.profile-grid {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 10px;
  margin-top: 6px;
}

.profile-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.profile-label {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--text-2);
  width: 52px;
}

.profile-item input,
.profile-item select {
  flex: 1;
  min-width: 0;
}

/* 详情抽屉 */
.mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.4);
  display: flex;
  justify-content: flex-end;
  z-index: 100;
}

.drawer {
  width: 520px;
  max-width: 100%;
  height: 100%;
  background: #fff;
  box-shadow: -8px 0 30px rgba(0, 0, 0, 0.12);
  display: flex;
  flex-direction: column;
}

.drawer-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border);
}

.drawer-head h3 {
  font-size: 15px;
}

.drawer-body {
  padding: 20px;
  overflow-y: auto;
  flex: 1;
}

.kv {
  display: grid;
  grid-template-columns: 96px 1fr;
  row-gap: 10px;
  font-size: 14px;
}

.kv .k {
  color: var(--text-2);
}

.sub-title {
  font-size: 14px;
  margin: 18px 0 10px;
  color: var(--text);
}

.album {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}

.album img {
  width: 100%;
  height: 100px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--border);
}

/* 头像（列表/编辑预览） */
.avatar-sm {
  width: 40px;
  height: 40px;
  object-fit: cover;
  border-radius: 50%;
  border: 1px solid var(--border);
  display: block;
}

/* 技师合并列：头像 + 昵称 */
.tech-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.tech-name {
  font-size: 14px;
  color: var(--text);
  white-space: nowrap;
}
.avatar-ph {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: var(--brand-weak, #e8f7f0);
  color: var(--brand, #0fa36b);
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

/* 排班日历 */
.schedule-modal {
  width: 640px;
}
.cal-wrap {
  border: 1px solid var(--border);
  border-radius: 10px;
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
  font-weight: 600;
  font-size: 14px;
  color: var(--text);
}
.cal-nav {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 8px;
  background: #fff;
  color: var(--brand, #0fa36b);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  box-shadow: 0 1px 3px rgba(15, 163, 107, 0.15);
}
.cal-week,
.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
}
.cal-week span {
  text-align: center;
  font-size: 11px;
  color: var(--text-3);
  padding: 8px 0 6px;
}
.cal-grid {
  border-top: 1px solid var(--border);
}
.cal-cell {
  min-height: 46px;
  border-right: 1px solid #f0f4f2;
  border-bottom: 1px solid #f0f4f2;
  padding: 4px 3px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  cursor: pointer;
  box-sizing: border-box;
  border-radius: 0;
}
.cal-cell:nth-child(7n) {
  border-right: none;
}
.cal-cell.empty {
  background: #fafcfb;
  cursor: default;
}
.cal-cell.has {
  background: #eef8f3;
}
.cal-cell.sel {
  outline: 2px solid var(--brand, #0fa36b);
  outline-offset: -2px;
  background: #e2f3ec;
}
.cal-cell.today .cal-day {
  color: #fff;
  background: var(--brand, #0fa36b);
  border-radius: 999px;
  width: 20px;
  height: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
}
.cal-day {
  font-size: 12px;
  color: var(--text);
  font-weight: 600;
}
.cal-dot-count {
  font-size: 10px;
  color: var(--brand, #0fa36b);
  font-weight: 600;
}
.cal-detail {
  border-top: 1px solid var(--border);
  padding: 10px 12px;
  background: #fff;
}
.cal-detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.cal-date {
  font-weight: 600;
  font-size: 13px;
  color: var(--text);
}
.slot-list .slot-row:last-child {
  margin-bottom: 0;
}
.slot-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.slot-row input {
  width: 110px;
  padding: 7px 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  outline: none;
}
.slot-sep {
  color: var(--text-3);
  font-size: 12px;
}
.btn.small {
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
  border-radius: 5px;
  background: var(--bg, #f5f6f7);
  border: 1px solid var(--border, #e5e6eb);
  color: var(--text, #1f2329);
  cursor: pointer;
}
.btn.small:hover {
  background: var(--brand-weak, #e8f7f0);
  border-color: var(--brand, #0fa36b);
}
.btn.small.danger {
  color: var(--danger, #d54941);
}

/* 详情主图 */
.detail-avatar {
  margin-bottom: 14px;
}
.detail-avatar img {
  width: 120px;
  height: 120px;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--border);
  display: block;
}

/* 主图/相册编辑行 */
.avatar-edit-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.avatar-edit-row > input[type='text'],
.avatar-edit-row > input:not(.file-hidden) {
  flex: 1;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  box-sizing: border-box;
}
.file-hidden {
  display: none;
}

.album-edit {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
}
.album-item {
  position: relative;
}
.album-item img {
  width: 110px;
  height: 80px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--border);
  display: block;
}
.album-item .btn {
  margin-top: 4px;
  font-size: 12px;
}
.album-add {
  display: flex;
  align-items: center;
}

.drawer-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
  padding-top: 12px;
  border-top: 1px solid var(--border);
}

.profile-modal {
  width: 720px;
}

/* 弹窗顶部身份栏 */
.head-identity {
  display: flex;
  align-items: center;
  gap: 10px;
}
.head-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid var(--border);
}
.head-identity h3 {
  font-size: 15px;
  line-height: 1.2;
}
.head-sub {
  font-size: 12px;
}

/* 分区标题 */
.profile-section {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  margin: 18px 0 10px;
  padding: 0 0 6px;
  border-bottom: 1px solid var(--border);
}
.profile-section:first-of-type {
  margin-top: 4px;
}

/* 主图预览（加大） */
.profile-avatar-preview {
  width: 72px;
  height: 72px;
  object-fit: cover;
  border-radius: 10px;
  border: 1px solid var(--border);
  flex-shrink: 0;
}
.profile-avatar-empty {
  width: 72px;
  height: 72px;
  border-radius: 10px;
  border: 1px dashed var(--border);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-3);
  font-size: 12px;
  flex-shrink: 0;
  background: var(--bg, #f5f6f7);
}
.avatar-inputs {
  flex: 1;
  min-width: 0;
}
.avatar-inputs input {
  width: 100%;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  box-sizing: border-box;
  margin-bottom: 8px;
}
.avatar-btns {
  display: flex;
  gap: 8px;
  align-items: center;
}

/* 富文本编辑器 */
.rich-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}
.rich-toolbar .btn.small {
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
  border-radius: 5px;
  background: var(--bg, #f5f6f7);
  border: 1px solid var(--border, #e5e6eb);
  color: var(--text, #1f2329);
  cursor: pointer;
}
.rich-toolbar .btn.small:hover {
  background: var(--brand-weak, #e8f7f0);
  border-color: var(--brand, #0fa36b);
}
.rich-toolbar .btn.small.danger {
  color: var(--danger, #d54941);
}
.rich-editor {
  min-height: 160px;
  max-height: 260px;
  overflow-y: auto;
  border: 1px solid var(--border, #e5e6eb);
  border-radius: 6px;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.7;
  outline: none;
  margin-bottom: 12px;
  background: #fff;
}
.rich-editor:empty::before {
  content: attr(data-placeholder);
  color: var(--text-3, #98a1ac);
  pointer-events: none;
}
.rich-editor img {
  max-width: 100%;
  border-radius: 6px;
  margin: 6px 0;
  display: block;
}
.rich-editor ul,
.rich-editor ol {
  padding-left: 20px;
}
.rich-editor h4 {
  margin: 8px 0 4px;
}
.detail-rich {
  margin-top: 10px;
}
.rich-preview {
  border: 1px solid var(--border, #e5e6eb);
  border-radius: 6px;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.7;
  background: var(--bg, #f5f6f7);
  word-break: break-word;
}
.rich-preview img {
  max-width: 100%;
  border-radius: 6px;
  margin: 6px 0;
  display: block;
}
.rich-preview ul,
.rich-preview ol {
  padding-left: 20px;
}
</style>
