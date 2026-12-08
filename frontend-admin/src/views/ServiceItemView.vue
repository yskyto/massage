<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  listServiceCategories,
  createServiceCategory,
  updateServiceCategory,
  listServiceItems,
  createServiceItem,
  updateServiceItem,
  updateServiceItemStatus,
  type ServiceCategoryItem,
  type ServiceItemRow,
  type ServiceItemPayload
} from '@/api/admin'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

const canCreateCategory = app.hasPerm('service:category:create')
const canUpdateCategory = app.hasPerm('service:category:update')
const canCreateItem = app.hasPerm('service:item:create')
const canUpdateItem = app.hasPerm('service:item:update')
const canToggleItem = app.hasPerm('service:item:status')

const categories = ref<ServiceCategoryItem[]>([])
const items = ref<ServiceItemRow[]>([])
const loadingCats = ref(false)
const loadingItems = ref(false)
const error = ref('')
const activeCategory = ref<number | undefined>(undefined)
const statusFilter = ref<number | undefined>(undefined)

// 分类弹窗
const catModalVisible = ref(false)
const catEditing = ref<ServiceCategoryItem | null>(null)
const catForm = ref({ name: '', sort: 0 })
const catSubmitting = ref(false)

// 项目弹窗
const itemModalVisible = ref(false)
const itemEditing = ref<ServiceItemRow | null>(null)
const itemForm = ref({
  categoryId: 0,
  name: '',
  durationMin: 60,
  price: 0,
  introduce: ''
})
const itemSubmitting = ref(false)

async function loadCategories() {
  loadingCats.value = true
  try {
    categories.value = await listServiceCategories()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loadingCats.value = false
  }
}

async function loadItems() {
  loadingItems.value = true
  try {
    items.value = await listServiceItems(activeCategory.value, statusFilter.value)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loadingItems.value = false
  }
}

function selectCategory(id?: number) {
  activeCategory.value = id
  loadItems()
}

function setStatusFilter(s?: number) {
  statusFilter.value = s
  loadItems()
}

// ---------- 分类 ----------
function openCatCreate() {
  catEditing.value = null
  catForm.value = { name: '', sort: 0 }
  catModalVisible.value = true
}

function openCatEdit(c: ServiceCategoryItem) {
  catEditing.value = c
  catForm.value = { name: c.name ?? '', sort: c.sort ?? 0 }
  catModalVisible.value = true
}

async function submitCategory() {
  if (!catForm.value.name.trim()) {
    alert('分类名必填')
    return
  }
  catSubmitting.value = true
  try {
    if (catEditing.value) {
      await updateServiceCategory(catEditing.value.id, {
        name: catForm.value.name.trim(),
        sort: catForm.value.sort,
        status: catEditing.value.status
      })
    } else {
      await createServiceCategory({ name: catForm.value.name.trim(), sort: catForm.value.sort, status: 1 })
    }
    catModalVisible.value = false
    loadCategories()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    catSubmitting.value = false
  }
}

// ---------- 项目 ----------
function openItemCreate() {
  itemEditing.value = null
  itemForm.value = {
    categoryId: activeCategory.value ?? categories.value[0]?.id ?? 0,
    name: '',
    durationMin: 60,
    price: 0,
    introduce: ''
  }
  itemModalVisible.value = true
}

function openItemEdit(it: ServiceItemRow) {
  itemEditing.value = it
  itemForm.value = {
    categoryId: it.categoryId,
    name: it.name,
    durationMin: it.durationMin,
    price: it.price,
    introduce: it.introduce ?? ''
  }
  itemModalVisible.value = true
}

async function submitItem() {
  const f = itemForm.value
  if (!f.categoryId || !f.name.trim() || !f.durationMin || f.price <= 0) {
    alert('分类、项目名、时长、价格必填')
    return
  }
  itemSubmitting.value = true
  const payload: ServiceItemPayload = {
    categoryId: f.categoryId,
    name: f.name.trim(),
    durationMin: f.durationMin,
    price: f.price,
    introduce: f.introduce.trim() || undefined
  }
  try {
    if (itemEditing.value) {
      await updateServiceItem(itemEditing.value.id, payload)
    } else {
      await createServiceItem(payload)
    }
    itemModalVisible.value = false
    loadItems()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    itemSubmitting.value = false
  }
}

async function toggleItem(it: ServiceItemRow) {
  try {
    await updateServiceItemStatus(it.id, it.status === 1 ? 0 : 1)
    loadItems()
  } catch (e) {
    alert((e as Error).message)
  }
}

onMounted(() => {
  loadCategories().then(() => loadItems())
})
</script>

<template>
  <div class="page">
    <div class="toolbar">
      <div>
        <h2 class="page-h2">服务配置</h2>
        <p class="page-desc">服务分类与项目维护：分类组织项目，项目含时长/价格，上架后 C 端首页可见</p>
      </div>
      <button v-if="canCreateCategory" class="btn primary" @click="openCatCreate">新建分类</button>
      <button v-if="canCreateItem" class="btn" @click="openItemCreate">新建项目</button>
    </div>

    <div v-if="error" class="error">{{ error }}</div>

    <div class="cols">
      <!-- 左：分类 -->
      <aside class="col-cats">
        <h3 class="col-title">服务分类</h3>
        <ul class="cat-list">
          <li v-if="loadingCats" class="empty">加载中…</li>
          <li
            v-for="c in categories"
            :key="c.id"
            :class="['cat-item', activeCategory === c.id ? 'on' : '']"
            @click="selectCategory(c.id)"
          >
            <span class="cat-name">{{ c.name }}</span>
            <span class="cat-ops">
              <span :class="c.status === 1 ? 'badge ok' : 'badge off'">{{ c.status === 1 ? '上架' : '下架' }}</span>
              <button v-if="canUpdateCategory" class="btn link" @click.stop="openCatEdit(c)">编辑</button>
            </span>
          </li>
          <li v-if="!loadingCats && !categories.length" class="empty">暂无分类</li>
        </ul>
      </aside>

      <!-- 右：项目 -->
      <section class="col-items">
        <h3 class="col-title">服务项目</h3>
        <div class="filters">
          <select v-model="statusFilter" @change="setStatusFilter(statusFilter)">
            <option :value="undefined">全部状态</option>
            <option :value="1">上架</option>
            <option :value="0">下架</option>
          </select>
        </div>
        <table class="table item-table">
          <colgroup>
            <col style="width: 240px" />
            <col style="width: 100px" />
            <col style="width: 110px" />
            <col style="width: 80px" />
            <col style="width: 150px" />
          </colgroup>
          <thead>
            <tr>
              <th>项目名</th>
              <th>时长</th>
              <th>价格</th>
              <th>状态</th>
              <th class="ops">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loadingItems">
              <td colspan="5" class="empty">加载中…</td>
            </tr>
            <tr v-else-if="!items.length">
              <td colspan="5" class="empty">暂无项目，点击右上角新建</td>
            </tr>
            <tr v-for="it in items" :key="it.id">
              <td class="col-name">
                {{ it.name }}
                <span v-if="it.introduce" class="muted">{{ it.introduce }}</span>
              </td>
              <td>{{ it.durationMin }} 分钟</td>
              <td>¥{{ it.price }}</td>
              <td>
                <span :class="it.status === 1 ? 'badge ok' : 'badge off'">{{ it.status === 1 ? '上架' : '下架' }}</span>
              </td>
              <td class="ops">
                <button v-if="canUpdateItem" class="btn link" @click="openItemEdit(it)">编辑</button>
                <button v-if="canToggleItem" class="btn link" @click="toggleItem(it)">
                  {{ it.status === 1 ? '下架' : '上架' }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
    </div>

    <!-- 分类弹窗 -->
    <div v-if="catModalVisible" class="modal-mask" @click.self="catModalVisible = false">
      <div class="modal">
        <h3 class="modal-title">{{ catEditing ? '编辑分类' : '新建分类' }}</h3>
        <label class="field">
          <span>分类名 <i>*</i></span>
          <input v-model="catForm.name" placeholder="如：中式推拿" />
        </label>
        <label class="field">
          <span>展示排序</span>
          <input v-model.number="catForm.sort" type="number" min="0" />
        </label>
        <div class="modal-actions">
          <button class="btn" @click="catModalVisible = false">取消</button>
          <button class="btn primary" :disabled="catSubmitting" @click="submitCategory">
            {{ catSubmitting ? '提交中…' : '保存' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 项目弹窗 -->
    <div v-if="itemModalVisible" class="modal-mask" @click.self="itemModalVisible = false">
      <div class="modal">
        <h3 class="modal-title">{{ itemEditing ? '编辑项目' : '新建项目' }}</h3>
        <div class="form-grid">
          <label class="field">
            <span>所属分类 <i>*</i></span>
            <select v-model.number="itemForm.categoryId">
              <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
          </label>
          <label class="field">
            <span>项目名 <i>*</i></span>
            <input v-model="itemForm.name" placeholder="如：肩颈推拿" />
          </label>
          <label class="field">
            <span>时长（分钟）<i>*</i></span>
            <input v-model.number="itemForm.durationMin" type="number" min="1" />
          </label>
          <label class="field">
            <span>价格（元）<i>*</i></span>
            <input v-model.number="itemForm.price" type="number" min="0" step="0.01" />
          </label>
          <label class="field full">
            <span>项目介绍</span>
            <input v-model="itemForm.introduce" placeholder="一句话介绍，可为空" />
          </label>
        </div>
        <div class="modal-actions">
          <button class="btn" @click="itemModalVisible = false">取消</button>
          <button class="btn primary" :disabled="itemSubmitting" @click="submitItem">
            {{ itemSubmitting ? '提交中…' : '保存' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cols {
  display: grid;
  grid-template-columns: 200px 1fr;
  gap: 16px;
  align-items: start;
}
.col-title {
  font-size: 13px;
  color: var(--muted, #8a8f99);
  margin: 4px 0 10px;
  font-weight: 600;
}
.cat-list {
  list-style: none;
  border: 1px solid var(--border);
  border-radius: 8px;
  overflow: hidden;
  background: #fff;
}
.cat-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 12px;
  font-size: 13px;
  cursor: pointer;
  border-bottom: 1px solid var(--border);
  transition: background 0.15s;
}
.cat-item:last-child {
  border-bottom: none;
}
.cat-item:hover {
  background: #fafbfc;
}
.cat-item.on {
  background: var(--primary-weak, #eaf1ff);
  font-weight: 600;
}
.cat-item .cat-name {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.cat-ops {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}
.cat-ops .btn {
  opacity: 0;
  transition: opacity 0.15s;
  padding: 1px 6px;
  font-size: 12px;
}
.cat-item:hover .cat-ops .btn {
  opacity: 1;
}
.filters {
  margin-bottom: 10px;
}
.filters select {
  border: 1px solid var(--border);
  border-radius: 6px;
  background: #fff;
  padding: 6px 10px;
  font-size: 13px;
  color: var(--text);
  outline: none;
}
.item-table {
  table-layout: fixed;
}
.item-table .col-name {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.item-table .col-name .muted {
  display: block;
  font-size: 12px;
  color: var(--text-2);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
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
