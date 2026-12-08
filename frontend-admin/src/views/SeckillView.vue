<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  listSeckills,
  createSeckill,
  updateSeckill,
  deleteSeckill,
  updateSeckillStatus,
  type SeckillItem,
  type SeckillPayload
} from '@/api/admin'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

const list = ref<SeckillItem[]>([])
const loading = ref(false)
const error = ref('')

// 新建 / 编辑弹窗
const modalVisible = ref(false)
const modalSubmitting = ref(false)
const modalError = ref('')
const editingId = ref<number | null>(null)
const form = ref({
  itemId: 0,
  itemName: '',
  categoryName: '',
  originalPrice: 0,
  salePrice: 0,
  tagText: '限时秒杀',
  durationMin: 60,
  imageUrl: '',
  endTime: '',
  sort: 0,
  status: 1
})

const canCreate = app.hasPerm('seckill:create')
const canUpdate = app.hasPerm('seckill:update')
const canDelete = app.hasPerm('seckill:delete')

const fmtPrice = (n?: number) => (n == null ? '—' : `¥${n}`)

const fmtEnd = (t?: string) => {
  if (!t) return '—'
  return t.replace('T', ' ').slice(0, 16)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    list.value = await listSeckills()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  modalError.value = ''
  form.value = {
    itemId: 0,
    itemName: '',
    categoryName: '',
    originalPrice: 0,
    salePrice: 0,
    tagText: '限时秒杀',
    durationMin: 60,
    imageUrl: '',
    endTime: '',
    sort: 0,
    status: 1
  }
  modalVisible.value = true
}

function openEdit(s: SeckillItem) {
  editingId.value = s.id
  modalError.value = ''
  form.value = {
    itemId: s.itemId,
    itemName: s.itemName,
    categoryName: s.categoryName ?? '',
    originalPrice: s.originalPrice ?? 0,
    salePrice: s.salePrice,
    tagText: s.tagText ?? '限时秒杀',
    durationMin: s.durationMin ?? 60,
    imageUrl: s.imageUrl ?? '',
    endTime: s.endTime ?? '',
    sort: s.sort,
    status: s.status
  }
  modalVisible.value = true
}

async function submit() {
  if (!form.value.itemId || !form.value.itemName.trim()) {
    alert('关联服务项目（itemId）与项目名称必填')
    return
  }
  if (!form.value.salePrice || form.value.salePrice <= 0) {
    alert('秒杀价必填且大于 0')
    return
  }
  modalSubmitting.value = true
  modalError.value = ''
  const payload: SeckillPayload = {
    itemId: form.value.itemId,
    itemName: form.value.itemName.trim(),
    categoryName: form.value.categoryName.trim() || undefined,
    originalPrice: form.value.originalPrice || undefined,
    salePrice: form.value.salePrice,
    tagText: form.value.tagText.trim() || '限时秒杀',
    durationMin: form.value.durationMin || undefined,
    imageUrl: form.value.imageUrl.trim() || undefined,
    endTime: form.value.endTime ? new Date(form.value.endTime).toISOString() : undefined,
    sort: form.value.sort,
    status: form.value.status
  }
  try {
    if (editingId.value) {
      await updateSeckill(editingId.value, payload)
    } else {
      await createSeckill(payload)
    }
    modalVisible.value = false
    load()
  } catch (e) {
    modalError.value = (e as Error).message
  } finally {
    modalSubmitting.value = false
  }
}

async function toggleStatus(s: SeckillItem) {
  try {
    await updateSeckillStatus(s.id, s.status === 1 ? 0 : 1)
    load()
  } catch (e) {
    alert((e as Error).message)
  }
}

async function remove(s: SeckillItem) {
  if (!window.confirm(`确认删除秒杀配置「${s.itemName}」？`)) return
  try {
    await deleteSeckill(s.id)
    load()
  } catch (e) {
    alert((e as Error).message)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="toolbar">
      <div>
        <h2 class="page-h2">限时秒杀配置</h2>
        <p class="page-desc">首页「限时特惠」横滑数据源：关联服务项目并设置秒杀价，仅上架且未过期项对 C 端可见</p>
      </div>
      <button v-if="canCreate" class="btn primary" @click="openCreate">新建秒杀</button>
    </div>

    <div v-if="error" class="error">{{ error }}</div>

    <table class="table seckill-table">
      <colgroup>
        <col style="width: 50px" />
        <col style="width: 80px" />
        <col style="width: 150px" />
        <col style="width: 90px" />
        <col style="width: 80px" />
        <col style="width: 80px" />
        <col style="width: 150px" />
        <col style="width: 70px" />
        <col style="width: 160px" />
      </colgroup>
      <thead>
        <tr>
          <th>ID</th>
          <th>项目ID</th>
          <th>项目名称</th>
          <th>分类</th>
          <th>原价</th>
          <th>秒杀价</th>
          <th>截止时间</th>
          <th>状态</th>
          <th class="ops">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="loading">
          <td colspan="9" class="empty">加载中…</td>
        </tr>
        <tr v-else-if="!list.length">
          <td colspan="9" class="empty">暂无秒杀配置，点击右上角新建</td>
        </tr>
        <tr v-for="s in list" :key="s.id">
          <td class="col-id">{{ s.id }}</td>
          <td class="col-id">{{ s.itemId }}</td>
          <td class="col-name" :title="s.itemName">
            {{ s.itemName }}
            <span v-if="s.tagText && s.tagText !== '限时秒杀'" class="tag">{{ s.tagText }}</span>
          </td>
          <td>{{ s.categoryName || '—' }}</td>
          <td class="price-orig">{{ fmtPrice(s.originalPrice) }}</td>
          <td class="price-sale">{{ fmtPrice(s.salePrice) }}</td>
          <td>{{ fmtEnd(s.endTime) }}</td>
          <td>
            <span :class="s.status === 1 ? 'badge ok' : 'badge off'">{{ s.status === 1 ? '上架' : '下架' }}</span>
          </td>
          <td class="ops">
            <button v-if="canUpdate" class="btn link" @click="openEdit(s)">编辑</button>
            <button v-if="canUpdate" class="btn link" @click="toggleStatus(s)">
              {{ s.status === 1 ? '下架' : '上架' }}
            </button>
            <button v-if="canDelete" class="btn link danger" @click="remove(s)">删除</button>
          </td>
        </tr>
      </tbody>
    </table>

    <!-- 新建 / 编辑弹窗 -->
    <div v-if="modalVisible" class="modal-mask" @click.self="modalVisible = false">
      <div class="modal">
        <h3 class="modal-title">{{ editingId ? '编辑秒杀' : '新建秒杀' }}</h3>
        <div class="form-grid">
          <label class="field">
            <span>关联服务项目 ID <i>*</i></span>
            <input v-model.number="form.itemId" type="number" min="1" placeholder="服务项目 ID（服务配置页可查）" />
          </label>
          <label class="field">
            <span>项目名称 <i>*</i></span>
            <input v-model="form.itemName" placeholder="如：泰式古法拉伸" />
          </label>
          <label class="field">
            <span>分类名称</span>
            <input v-model="form.categoryName" placeholder="如：泰式SPA" />
          </label>
          <label class="field">
            <span>服务时长（分钟）</span>
            <input v-model.number="form.durationMin" type="number" min="1" />
          </label>
          <label class="field">
            <span>原价（划线价）</span>
            <input v-model.number="form.originalPrice" type="number" min="0" step="0.01" />
          </label>
          <label class="field">
            <span>秒杀价 <i>*</i></span>
            <input v-model.number="form.salePrice" type="number" min="0.01" step="0.01" />
          </label>
          <label class="field">
            <span>角标文案</span>
            <input v-model="form.tagText" placeholder="限时秒杀 / 今日主推" />
          </label>
          <label class="field">
            <span>展示顺序</span>
            <input v-model.number="form.sort" type="number" min="0" />
          </label>
          <label class="field">
            <span>截止时间</span>
            <input v-model="form.endTime" type="datetime-local" />
          </label>
          <label class="field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="1">上架</option>
              <option :value="0">下架</option>
            </select>
          </label>
          <label class="field full">
            <span>展示图 URL</span>
            <input v-model="form.imageUrl" placeholder="https://…（运营图，建议 750×360）" />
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
.seckill-table {
  table-layout: fixed;
}
.seckill-table .col-id {
  color: var(--text-2);
}
.seckill-table .col-name {
  font-weight: 500;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.seckill-table .tag {
  margin-left: 6px;
  padding: 1px 6px;
  border-radius: 4px;
  font-size: 11px;
  background: #fff1e8;
  color: #e8590c;
}
.price-orig {
  color: var(--text-3, #8a8f99);
  text-decoration: line-through;
  font-size: 12px;
}
.price-sale {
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

/* 弹窗（与 Banner 页同款） */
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
