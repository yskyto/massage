<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useAppStore } from '@/stores/app'
import {
  listStores,
  createStore,
  updateStore,
  updateStoreStatus,
  deleteStore,
  getRegionChildren,
  getRegionByCode,
  loadCityNameMap,
  cityNameOf,
  type StoreItem,
  type StorePayload,
  type RegionItem
} from '@/api/admin'

const app = useAppStore()
const canCreate = app.hasPerm('store:create')
const canUpdate = app.hasPerm('store:update')
const canDelete = app.hasPerm('store:delete')

const list = ref<StoreItem[]>([])
const loading = ref(false)
const error = ref('')
const cityFilter = ref('')
const statusFilter = ref<number | undefined>(undefined)

async function load() {
  loading.value = true
  error.value = ''
  try {
    list.value = await listStores({
      cityCode: cityFilter.value || undefined,
      status: statusFilter.value
    })
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

// ---------- 新建 / 编辑弹窗 ----------
const modalVisible = ref(false)
const modalSubmitting = ref(false)
const modalError = ref('')
const editingId = ref<number | null>(null)
const form = reactive<StorePayload>({
  storeName: '',
  cityCode: '',
  orgId: undefined,
  address: '',
  contactName: '',
  contactPhone: '',
  status: 1
})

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
  form.cityCode = ''
  if (selProvince.value) {
    try {
      cities.value = await getRegionChildren(selProvince.value)
    } catch {
      cities.value = []
    }
  }
}
function onCityChange() {
  form.cityCode = selCity.value
}
/** 编辑回显：code -> 市 -> 省，逐级选中 */
async function echoCity(cityCode: string) {
  if (!cityCode) return
  try {
    const city = await getRegionByCode(cityCode)
    if (!city || city.level !== 2) return
    selCity.value = city.code
    form.cityCode = city.code
    selProvince.value = city.parentCode || ''
    if (selProvince.value) {
      cities.value = await getRegionChildren(selProvince.value)
    }
  } catch {
    /* 字典缺失时保持手输值 */
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    storeName: '',
    cityCode: '',
    orgId: undefined,
    address: '',
    contactName: '',
    contactPhone: '',
    status: 1
  })
  selProvince.value = ''
  selCity.value = ''
  cities.value = []
  modalError.value = ''
  modalVisible.value = true
}

function openEdit(s: StoreItem) {
  editingId.value = s.id
  Object.assign(form, {
    storeName: s.storeName,
    cityCode: s.cityCode,
    orgId: s.orgId,
    address: s.address ?? '',
    contactName: s.contactName ?? '',
    contactPhone: s.contactPhone ?? '',
    status: s.status
  })
  selProvince.value = ''
  selCity.value = ''
  cities.value = []
  modalError.value = ''
  modalVisible.value = true
  echoCity(s.cityCode)
}

async function submit() {
  if (!form.storeName.trim()) {
    modalError.value = '门店名称必填'
    return
  }
  if (!form.cityCode.trim()) {
    modalError.value = '所属城市必填'
    return
  }
  modalSubmitting.value = true
  modalError.value = ''
  try {
    if (editingId.value) {
      await updateStore(editingId.value, { ...form })
    } else {
      await createStore({ ...form })
    }
    modalVisible.value = false
    await load()
  } catch (e) {
    modalError.value = (e as Error).message
  } finally {
    modalSubmitting.value = false
  }
}

async function toggleStatus(s: StoreItem) {
  if (!canUpdate) return
  try {
    await updateStoreStatus(s.id, s.status === 1 ? 0 : 1)
    await load()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function remove(s: StoreItem) {
  if (!canDelete) return
  if (!window.confirm(`确认删除门店「${s.storeName}」？已挂靠技师的门店不可删除。`)) return
  try {
    await deleteStore(s.id)
    await load()
  } catch (e) {
    error.value = (e as Error).message
  }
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
        <input v-model="cityFilter" placeholder="城市编码，如 411300" @keyup.enter="load" />
        <select v-model="statusFilter" @change="load">
          <option :value="undefined">全部状态</option>
          <option :value="1">启用</option>
          <option :value="0">停用</option>
        </select>
        <button class="btn primary" :disabled="loading" @click="load">查询</button>
        <button v-if="canCreate" class="btn primary" style="margin-left: 4px" @click="openCreate">新建门店</button>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table store-table">
        <colgroup>
          <col style="width: 60px" />
          <col style="width: 170px" />
          <col style="width: 110px" />
          <col style="width: 100px" />
          <col style="width: 100px" />
          <col style="width: 100px" />
          <col style="width: 110px" />
          <col style="width: 80px" />
          <col style="width: 160px" />
        </colgroup>
        <thead>
          <tr>
            <th>ID</th>
            <th>门店名称</th>
            <th>城市</th>
            <th>评分</th>
            <th>90日单量</th>
            <th>认证技师</th>
            <th>负责人</th>
            <th>状态</th>
            <th class="ops">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading">
            <td colspan="9" class="empty">加载中…</td>
          </tr>
          <tr v-else-if="!list.length">
            <td colspan="9" class="empty">暂无门店，点击右上角新建</td>
          </tr>
          <tr v-for="s in list" :key="s.id">
            <td class="col-id">{{ s.id }}</td>
            <td class="col-name">
              {{ s.storeName }}
              <span v-if="s.address" class="muted">{{ s.address }}</span>
            </td>
            <td>{{ s.cityCode ? `${cityNameOf(s.cityCode)} (${s.cityCode})` : '—' }}</td>
            <td><span class="rating">{{ s.rating ?? '—' }}</span></td>
            <td>{{ s.orderCount ?? '—' }}</td>
            <td>{{ s.technicianCount ?? '—' }} 名</td>
            <td>{{ s.contactName || '—' }}</td>
            <td>
              <span :class="s.status === 1 ? 'badge ok' : 'badge off'">{{ s.status === 1 ? '启用' : '停用' }}</span>
            </td>
            <td class="ops">
              <button v-if="canUpdate" class="btn link" @click="openEdit(s)">编辑</button>
              <button v-if="canUpdate" class="btn link" @click="toggleStatus(s)">
                {{ s.status === 1 ? '停用' : '启用' }}
              </button>
              <button v-if="canDelete" class="btn link danger" @click="remove(s)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- 新建 / 编辑弹窗 -->
    <div v-if="modalVisible" class="modal-mask" @click.self="modalVisible = false">
      <div class="modal">
        <h3 class="modal-title">{{ editingId ? '编辑门店' : '新建门店' }}</h3>
        <div class="form-grid">
          <label class="field">
            <span>门店名称 <i>*</i></span>
            <input v-model="form.storeName" placeholder="如：南阳卧龙旗舰店" />
          </label>
          <label class="field">
            <span>所属省 <i>*</i></span>
            <select v-model="selProvince" @change="onProvinceChange">
              <option value="">请选择省份</option>
              <option v-for="p in provinces" :key="p.code" :value="p.code">{{ p.name }}</option>
            </select>
          </label>
          <label class="field">
            <span>所属市 <i>*</i></span>
            <select v-model="selCity" :disabled="!selProvince" @change="onCityChange">
              <option value="">请选择城市</option>
              <option v-for="c in cities" :key="c.code" :value="c.code">{{ c.name }}</option>
            </select>
          </label>
          <label class="field">
            <span>城市编码 <i>*</i></span>
            <input v-model="form.cityCode" placeholder="选择市后自动填充，如 411300" />
          </label>
          <label class="field">
            <span>组织节点 ID</span>
            <input v-model.number="form.orgId" type="number" placeholder="组织树门店节点（可空）" />
          </label>
          <label class="field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="1">启用</option>
              <option :value="0">停用</option>
            </select>
          </label>
          <label class="field full">
            <span>门店地址</span>
            <input v-model="form.address" placeholder="门店详细地址（可空）" />
          </label>
          <label class="field">
            <span>负责人姓名</span>
            <input v-model="form.contactName" placeholder="负责人姓名（可空）" />
          </label>
          <label class="field">
            <span>负责人手机号</span>
            <input v-model="form.contactPhone" placeholder="负责人手机号（可空）" />
          </label>
        </div>
        <div v-if="modalError" class="error">{{ modalError }}</div>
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
.store-table {
  table-layout: fixed;
}
.store-table .col-id {
  color: var(--text-2);
}
.store-table .col-name {
  font-weight: 500;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.store-table .col-name .muted {
  display: block;
  font-size: 12px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.rating {
  color: #e8590c;
  font-weight: 600;
}
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.field.full {
  grid-column: 1 / -1;
}

/* 弹窗（fixed 居中遮罩 + 卡片 + 表单字段） */
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 110;
}
.modal {
  width: 560px;
  max-width: 92vw;
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.18);
  padding: 20px;
  box-sizing: border-box;
}
.modal-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 14px;
}
.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  color: var(--text-2);
}
.field input,
.field select {
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 13px;
  box-sizing: border-box;
  background: #fff;
  color: var(--text);
}
.field input:focus,
.field select:focus {
  outline: none;
  border-color: var(--primary);
}
.field i {
  font-style: normal;
  color: #d54941;
}
.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 16px;
}
</style>
