<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  listBanners,
  createBanner,
  updateBanner,
  deleteBanner,
  updateBannerStatus,
  uploadFile,
  type BannerItem,
  type BannerPayload
} from '@/api/admin'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

const list = ref<BannerItem[]>([])
const loading = ref(false)
const error = ref('')

// 图片本地上传
const uploading = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)

async function pickAndUpload() {
  const input = fileInput.value
  if (!input || !input.files?.length) return
  const file = input.files[0]
  uploading.value = true
  try {
    const res = await uploadFile(file)
    form.value.imageUrl = res.url
  } catch (e) {
    modalError.value = (e as Error).message
  } finally {
    uploading.value = false
    input.value = ''
  }
}

// 新建 / 编辑弹窗
const modalVisible = ref(false)
const modalSubmitting = ref(false)
const modalError = ref('')
const editingId = ref<number | null>(null)
const form = ref({
  bannerName: '',
  imageUrl: '',
  linkType: 1,
  linkUrl: '',
  sort: 0,
  status: 1
})

const canCreate = app.hasPerm('banner:create')
const canUpdate = app.hasPerm('banner:update')
const canDelete = app.hasPerm('banner:delete')

const linkTypeText = (t?: number) => (t === 2 ? '外部链接' : t === 1 ? '内部页面' : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    list.value = await listBanners()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  modalError.value = ''
  form.value = { bannerName: '', imageUrl: '', linkType: 1, linkUrl: '', sort: 0, status: 1 }
  modalVisible.value = true
}

function openEdit(b: BannerItem) {
  editingId.value = b.id
  modalError.value = ''
  form.value = {
    bannerName: b.bannerName,
    imageUrl: b.imageUrl,
    linkType: b.linkType,
    linkUrl: b.linkUrl ?? '',
    sort: b.sort,
    status: b.status
  }
  modalVisible.value = true
}

async function submit() {
  if (!form.value.bannerName.trim() || !form.value.imageUrl.trim()) {
    alert('Banner 名称与图片 URL 必填')
    return
  }
  modalSubmitting.value = true
  modalError.value = ''
  const payload: BannerPayload = {
    bannerName: form.value.bannerName.trim(),
    imageUrl: form.value.imageUrl.trim(),
    linkType: form.value.linkType,
    linkUrl: form.value.linkUrl.trim() || undefined,
    sort: form.value.sort,
    status: form.value.status
  }
  try {
    if (editingId.value) {
      await updateBanner(editingId.value, payload)
    } else {
      await createBanner(payload)
    }
    modalVisible.value = false
    load()
  } catch (e) {
    modalError.value = (e as Error).message
  } finally {
    modalSubmitting.value = false
  }
}

async function toggleStatus(b: BannerItem) {
  try {
    await updateBannerStatus(b.id, b.status === 1 ? 0 : 1)
    load()
  } catch (e) {
    alert((e as Error).message)
  }
}

async function remove(b: BannerItem) {
  if (!window.confirm(`确认删除 Banner「${b.bannerName}」？`)) return
  try {
    await deleteBanner(b.id)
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
        <h2 class="page-h2">Banner 运营位</h2>
        <p class="page-desc">首页顶部轮播配置：按展示顺序（sort）升序轮播，仅上架项对 C 端可见</p>
      </div>
      <button v-if="canCreate" class="btn primary" @click="openCreate">新建 Banner</button>
    </div>

    <div v-if="error" class="error">{{ error }}</div>

    <table class="table banner-table">
      <colgroup>
        <col style="width: 60px" />
        <col style="width: 150px" />
        <col style="width: 120px" />
        <col style="width: 140px" />
        <col style="width: 70px" />
        <col style="width: 80px" />
        <col style="width: 190px" />
      </colgroup>
      <thead>
        <tr>
          <th>ID</th>
          <th>名称</th>
          <th>图片</th>
          <th>跳转</th>
          <th>顺序</th>
          <th>状态</th>
          <th class="ops">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="loading">
          <td colspan="7" class="empty">加载中…</td>
        </tr>
        <tr v-else-if="!list.length">
          <td colspan="7" class="empty">暂无 Banner，点击右上角新建</td>
        </tr>
        <tr v-for="b in list" :key="b.id">
          <td class="col-id">{{ b.id }}</td>
          <td class="col-name" :title="b.bannerName">{{ b.bannerName }}</td>
          <td>
            <img v-if="b.imageUrl" :src="b.imageUrl" class="thumb" alt="banner" />
            <span v-else class="muted">无图</span>
          </td>
          <td class="col-link">
            <span>{{ linkTypeText(b.linkType) }}</span>
            <span v-if="b.linkUrl" class="link-url" :title="b.linkUrl">{{ b.linkUrl }}</span>
          </td>
          <td>{{ b.sort }}</td>
          <td>
            <span :class="b.status === 1 ? 'badge ok' : 'badge off'">{{ b.status === 1 ? '上架' : '下架' }}</span>
          </td>
          <td class="ops">
            <button v-if="canUpdate" class="btn link" @click="openEdit(b)">编辑</button>
            <button v-if="canUpdate" class="btn link" @click="toggleStatus(b)">
              {{ b.status === 1 ? '下架' : '上架' }}
            </button>
            <button v-if="canDelete" class="btn link danger" @click="remove(b)">删除</button>
          </td>
        </tr>
      </tbody>
    </table>

    <!-- 新建 / 编辑弹窗 -->
    <div v-if="modalVisible" class="modal-mask" @click.self="modalVisible = false">
      <div class="modal">
        <h3 class="modal-title">{{ editingId ? '编辑 Banner' : '新建 Banner' }}</h3>
        <div class="form-grid">
          <label class="field">
            <span>Banner 名称 <i>*</i></span>
            <input v-model="form.bannerName" placeholder="如：新人专享礼包" />
          </label>
          <label class="field full">
            <span>图片 <i>*</i></span>
            <div class="upload-row">
              <input v-model="form.imageUrl" placeholder="https://…（运营图，建议 750×360）" />
              <input ref="fileInput" type="file" accept="image/*" class="file-input" @change="pickAndUpload" />
              <button class="btn" :disabled="uploading" @click="fileInput?.click()">
                {{ uploading ? '上传中…' : '本地上传' }}
              </button>
            </div>
            <img v-if="form.imageUrl" :src="form.imageUrl" class="preview" alt="预览" />
          </label>
          <label class="field">
            <span>跳转类型</span>
            <select v-model.number="form.linkType">
              <option :value="1">内部页面</option>
              <option :value="2">外部链接</option>
            </select>
          </label>
          <label class="field">
            <span>跳转地址</span>
            <input v-model="form.linkUrl" placeholder="路由 / URL，可为空" />
          </label>
          <label class="field">
            <span>展示顺序</span>
            <input v-model.number="form.sort" type="number" min="0" />
          </label>
          <label class="field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="1">上架</option>
              <option :value="0">下架</option>
            </select>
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
.banner-table {
  table-layout: fixed;
}
.banner-table .col-id {
  color: var(--text-2);
}
.banner-table .col-name {
  font-weight: 500;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.banner-table .col-link {
  font-size: 12px;
  color: var(--text-2);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.banner-table .col-link .link-url {
  display: block;
  color: var(--text-3, #8a8f99);
  font-size: 11px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.thumb {
  width: 110px;
  height: 46px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--border);
  display: block;
}
.preview {
  margin-top: 8px;
  max-width: 260px;
  max-height: 90px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--border);
}
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.field.full {
  grid-column: 1 / -1;
}
.upload-row {
  display: flex;
  gap: 8px;
}
.upload-row input[type='text'],
.upload-row input:not(.file-input) {
  flex: 1;
}
.file-input {
  display: none;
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
