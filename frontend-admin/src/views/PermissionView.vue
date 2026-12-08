<script setup lang="ts">
import { onMounted, ref } from 'vue'
import PermTreeNode from './PermTreeNode.vue'
import {
  fetchPermTree,
  createPerm,
  updatePerm,
  updatePermStatus,
  deletePerm,
  type PermTreeNode as PermNode,
  type PermPayload
} from '@/api/admin'
import { permTypeMap } from '@/constants/dicts'

const tree = ref<PermNode[]>([])
const loading = ref(false)
const error = ref('')

// 弹窗
const showForm = ref(false)
const saving = ref(false)
const editingId = ref(0)
const parentName = ref('')
const form = ref<PermPayload>({})

function load() {
  loading.value = true
  error.value = ''
  fetchPermTree()
    .then((data) => (tree.value = data))
    .catch((e) => (error.value = (e as Error).message))
    .finally(() => (loading.value = false))
}

function openCreate(parent?: PermNode | null) {
  editingId.value = 0
  parentName.value = parent ? parent.permName : '根'
  form.value = {
    parentId: parent ? parent.id : 0,
    permCode: '',
    permName: '',
    permType: parent ? 2 : 1,
    path: parent ? '' : '/admin/xxx',
    icon: parent ? '' : 'module',
    sort: 0
  }
  showForm.value = true
}

function openEdit(node: PermNode) {
  editingId.value = node.id
  parentName.value = node.permName
  form.value = {
    parentId: node.parentId || 0,
    permCode: node.permCode,
    permName: node.permName,
    permType: node.permType,
    path: node.path || '',
    icon: node.icon || '',
    sort: node.sort,
    status: node.status
  }
  showForm.value = true
}

async function submitForm() {
  if (!form.value.permCode || !form.value.permName || !form.value.permType) {
    alert('请填写权限编码、名称并选择类型')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updatePerm(editingId.value, form.value)
    } else {
      await createPerm(form.value)
    }
    showForm.value = false
    load()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(node: PermNode) {
  const target = node.status === 1 ? 0 : 1
  if (!window.confirm(`确认${target === 1 ? '启用' : '停用'}权限 ${node.permName}？`)) {
    return
  }
  try {
    await updatePermStatus(node.id, target)
    load()
  } catch (e) {
    alert((e as Error).message)
  }
}

async function remove(node: PermNode) {
  if (!window.confirm(`确认删除权限 ${node.permName}？存在子权限或被角色引用将阻止删除。`)) {
    return
  }
  try {
    await deletePerm(node.id)
    load()
  } catch (e) {
    alert((e as Error).message)
  }
}

onMounted(load)
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <span class="title">权限树（菜单 / 操作按钮 / 接口）</span>
        <button class="btn primary" :disabled="loading" @click="openCreate()">新增一级权限</button>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>权限</th>
            <th>类型</th>
            <th>排序</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <template v-for="node in tree" :key="node.id">
            <PermTreeNode
              :node="node"
              :depth="0"
              @create="openCreate"
              @edit="openEdit"
              @toggle="toggleStatus"
              @remove="remove"
            />
          </template>
          <tr v-if="!loading && tree.length === 0">
            <td colspan="5" class="empty">暂无权限，请先新增</td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- 新增/编辑权限 -->
    <div v-if="showForm" class="mask" @click.self="showForm = false">
      <div class="modal">
        <div class="modal-head">
          <h3>{{ editingId ? '编辑权限' : '新增权限' }}（上级：{{ parentName }}）</h3>
          <button class="btn" @click="showForm = false">关闭</button>
        </div>
        <div class="modal-body">
          <div class="form-row"><label>权限编码 *</label><input v-model="form.permCode" placeholder="如 order:list" /></div>
          <div class="form-row"><label>权限名称 *</label><input v-model="form.permName" placeholder="如 订单列表查看" /></div>
          <div class="form-row">
            <label>权限类型 *</label>
            <select v-model="form.permType">
              <option v-for="(label, t) in permTypeMap" :key="t" :value="Number(t)">{{ label }}</option>
            </select>
          </div>
          <div v-if="form.permType === 1" class="form-row">
            <label>菜单路由</label>
            <input v-model="form.path" placeholder="如 /admin/orders" />
          </div>
          <div v-if="form.permType === 1" class="form-row">
            <label>菜单图标</label>
            <input v-model="form.icon" placeholder="图标标识" />
          </div>
          <div class="form-row">
            <label>排序</label>
            <input v-model.number="form.sort" type="number" placeholder="0" />
          </div>
          <div v-if="editingId" class="form-row">
            <label>状态</label>
            <select v-model="form.status">
              <option :value="1">启用</option>
              <option :value="0">停用</option>
            </select>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitForm">保存</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.title { font-size: 14px; font-weight: 600; margin-right: auto; }
.error { color: var(--danger); font-size: 13px; margin-bottom: 10px; }
.empty { text-align: center; color: var(--text-3); padding: 32px 0; }
.ops { display: flex; gap: 8px; flex-wrap: wrap; }

.mask {
  position: fixed; inset: 0; background: rgba(15, 23, 42, 0.4);
  display: flex; align-items: center; justify-content: center; z-index: 100;
}
.modal {
  width: 460px; max-width: calc(100vw - 32px); background: #fff;
  border-radius: 12px; box-shadow: 0 18px 48px rgba(0, 0, 0, 0.16);
  display: flex; flex-direction: column; max-height: 86vh;
}
.modal-head { display: flex; align-items: center; justify-content: space-between; padding: 14px 20px; border-bottom: 1px solid var(--border); }
.modal-head h3 { font-size: 15px; }
.modal-body { padding: 18px 20px; overflow-y: auto; }
.modal-foot { padding: 12px 20px; border-top: 1px solid var(--border); display: flex; justify-content: flex-end; }
.form-row { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.form-row label { width: 90px; flex-shrink: 0; font-size: 13px; color: var(--text-2); text-align: right; }
.form-row input, .form-row select {
  flex: 1; padding: 9px 12px; border: 1px solid var(--border); border-radius: 8px;
  font-size: 14px; outline: none;
}
.form-row input:focus, .form-row select:focus { border-color: var(--primary); }
</style>
