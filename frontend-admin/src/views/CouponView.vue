<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  fetchCoupons, createCoupon, updateCoupon, deleteCoupon, updateCouponStatus,
  type CouponTemplate, type CouponPayload
} from '@/api/admin'
import { useAppStore } from '@/stores/app'

const app = useAppStore()
const list = ref<CouponTemplate[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const statusFilter = ref<number | undefined>(undefined)
const loading = ref(false)
const error = ref('')

const modalVisible = ref(false)
const modalSubmitting = ref(false)
const modalError = ref('')
const editingId = ref<number | null>(null)
const form = ref({
  name: '',
  couponType: 1,
  value: 0,
  threshold: 0,
  totalCount: 0,
  perUserLimit: 1,
  validFrom: '',
  validTo: '',
  status: 0,
  remark: ''
})

const canCreate = app.hasPerm('coupon:create')
const canUpdate = app.hasPerm('coupon:update')
const canDelete = app.hasPerm('coupon:delete')

const TYPE_TEXT: Record<number, string> = { 1: '新人券', 2: '满减券', 3: '折扣券' }
const fmtD = (t?: string) => (t ? t.replace('T', ' ').slice(0, 16) : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await fetchCoupons({ status: statusFilter.value, page: page.value, size: size.value })
    list.value = res.list
    total.value = res.total
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  modalError.value = ''
  const now = new Date()
  const start = new Date(now.getTime() + 3600e3)
  const end = new Date(now.getTime() + 30 * 86400e3)
  const pad = (n: number) => String(n).padStart(2, '0')
  form.value = {
    name: '', couponType: 1, value: 0, threshold: 0, totalCount: 0,
    perUserLimit: 1,
    validFrom: `${start.getFullYear()}-${pad(start.getMonth() + 1)}-${pad(start.getDate())}T${pad(start.getHours())}:${pad(start.getMinutes())}`,
    validTo: `${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}T${pad(end.getHours())}:${pad(end.getMinutes())}`,
    status: 0, remark: ''
  }
  modalVisible.value = true
}

function openEdit(t: CouponTemplate) {
  editingId.value = t.id
  modalError.value = ''
  form.value = {
    name: t.name, couponType: t.couponType, value: t.value, threshold: t.threshold,
    totalCount: t.totalCount, perUserLimit: t.perUserLimit,
    validFrom: t.validFrom.replace(' ', 'T').slice(0, 16),
    validTo: t.validTo.replace(' ', 'T').slice(0, 16),
    status: t.status, remark: t.remark ?? ''
  }
  modalVisible.value = true
}

async function submit() {
  modalSubmitting.value = true
  modalError.value = ''
  try {
    const payload: CouponPayload = {
      ...form.value,
      value: Number(form.value.value),
      threshold: Number(form.value.threshold),
      totalCount: Number(form.value.totalCount),
      perUserLimit: Number(form.value.perUserLimit),
      couponType: Number(form.value.couponType)
    }
    if (editingId.value == null) {
      await createCoupon(payload)
    } else {
      await updateCoupon(editingId.value, payload)
    }
    modalVisible.value = false
    await load()
  } catch (e) {
    modalError.value = (e as Error).message
  } finally {
    modalSubmitting.value = false
  }
}

async function toggle(t: CouponTemplate) {
  try {
    await updateCouponStatus(t.id, t.status === 1 ? 0 : 1)
    await load()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function remove(t: CouponTemplate) {
  if (!confirm(`确认删除「${t.name}」？删除后用户已领取的券不受影响。`)) return
  try {
    await deleteCoupon(t.id)
    await load()
  } catch (e) {
    error.value = (e as Error).message
  }
}

onMounted(load)
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <h3 class="title">优惠券管理</h3>
        <select v-model="statusFilter" class="input" style="width: 130px" @change="page = 1; load()">
          <option :value="undefined">全部状态</option>
          <option :value="1">启用中</option>
          <option :value="0">已停用</option>
        </select>
        <button v-if="canCreate" class="btn primary" @click="openCreate">新建优惠券</button>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>ID</th><th>名称</th><th>类型</th><th>面额/折扣</th><th>门槛</th>
            <th>发放/已领</th><th>每人限领</th><th>有效期</th><th>状态</th><th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="t in list" :key="t.id">
            <td>{{ t.id }}</td>
            <td>{{ t.name }}</td>
            <td>{{ TYPE_TEXT[t.couponType] }}</td>
            <td>{{ t.couponType === 3 ? `${(t.value * 10).toFixed(1)}折` : `¥${t.value.toFixed(2)}` }}</td>
            <td>{{ t.threshold > 0 ? `满${t.threshold.toFixed(0)}元` : '无门槛' }}</td>
            <td>{{ t.totalCount === 0 ? '不限' : t.totalCount }} / {{ t.claimedCount ?? 0 }}</td>
            <td>{{ t.perUserLimit }}</td>
            <td class="muted">{{ fmtD(t.validFrom) }} ~ {{ fmtD(t.validTo) }}</td>
            <td><span class="badge" :class="t.status === 1 ? 'badge-ok' : 'badge-off'">{{ t.status === 1 ? '启用' : '停用' }}</span></td>
            <td>
              <button v-if="canUpdate" class="link" @click="toggle(t)">{{ t.status === 1 ? '停用' : '启用' }}</button>
              <button v-if="canUpdate" class="link" @click="openEdit(t)">编辑</button>
              <button v-if="canDelete" class="link danger" @click="remove(t)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-if="total > size" class="pager">
        <button class="btn" :disabled="page <= 1" @click="page--; load()">上一页</button>
        <span class="muted">{{ page }} / {{ Math.ceil(total / size) }}</span>
        <button class="btn" :disabled="page >= Math.ceil(total / size)" @click="page++; load()">下一页</button>
      </div>
    </section>

    <!-- 新建 / 编辑弹窗 -->
    <div v-if="modalVisible" class="mask" @click.self="modalVisible = false">
      <div class="modal">
        <h3>{{ editingId == null ? '新建优惠券' : '编辑优惠券' }}</h3>
        <p v-if="modalError" class="error">{{ modalError }}</p>
        <div class="form">
          <label>券名称<input v-model="form.name" class="input" placeholder="如：新人立减20元" /></label>
          <label>券类型
            <select v-model.number="form.couponType" class="input">
              <option :value="1">新人券</option>
              <option :value="2">满减券</option>
              <option :value="3">折扣券</option>
            </select>
          </label>
          <label v-if="form.couponType === 3">
            折扣（0.5~0.95）
            <input v-model.number="form.value" class="input" type="number" step="0.05" min="0.05" max="0.95" />
          </label>
          <label v-else>
            面额（元）<input v-model.number="form.value" class="input" type="number" step="1" min="1" />
          </label>
          <label>
            满减门槛（0=无门槛）<input v-model.number="form.threshold" class="input" type="number" step="1" min="0" />
          </label>
          <label>
            发放总量（0=不限）<input v-model.number="form.totalCount" class="input" type="number" step="1" min="0" />
          </label>
          <label>
            每人限领<input v-model.number="form.perUserLimit" class="input" type="number" step="1" min="1" />
          </label>
          <label>
            有效期开始<input v-model="form.validFrom" class="input" type="datetime-local" />
          </label>
          <label>
            有效期结束<input v-model="form.validTo" class="input" type="datetime-local" />
          </label>
          <label>备注<input v-model="form.remark" class="input" placeholder="选填" /></label>
          <label>
            状态
            <select v-model.number="form.status" class="input">
              <option :value="0">停用</option>
              <option :value="1">启用</option>
            </select>
          </label>
        </div>
        <div class="modal-actions">
          <button class="btn" @click="modalVisible = false">取消</button>
          <button class="btn primary" :disabled="modalSubmitting" @click="submit">
            {{ modalSubmitting ? '提交中…' : '保存' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.title { font-size: 15px; margin: 0; }
.error { color: var(--danger); font-size: 13px; margin-bottom: 10px; }
.pager { display: flex; align-items: center; gap: 12px; margin-top: 12px; }
.mask { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #fff; border-radius: 12px; padding: 20px 24px; width: 460px; max-height: 90vh; overflow: auto; }
.modal h3 { margin: 0 0 12px; font-size: 16px; }
.form { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.form label { display: flex; flex-direction: column; gap: 4px; font-size: 12px; color: var(--text-2); }
.form label:first-child { grid-column: 1 / -1; }
.modal-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 16px; }
</style>
