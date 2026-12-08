<script setup lang="ts">
import { onMounted, ref } from 'vue'
import OrgTreeNode from './OrgTreeNode.vue'
import {
  fetchOrgTree,
  createOrg,
  updateOrg,
  updateOrgStatus,
  deleteOrg,
  type OrgNode,
  type OrgPayload
} from '@/api/admin'
import { orgTypeMap } from '@/constants/dicts'

const tree = ref<OrgNode[]>([])
const loading = ref(false)
const error = ref('')

// 弹窗
const showForm = ref(false)
const saving = ref(false)
const editingId = ref(0)
const parentName = ref('')
const form = ref<OrgPayload>({})

function load() {
  loading.value = true
  error.value = ''
  fetchOrgTree()
    .then((data) => (tree.value = data))
    .catch((e) => (error.value = (e as Error).message))
    .finally(() => (loading.value = false))
}

function openCreate(parent?: OrgNode | null) {
  editingId.value = 0
  parentName.value = parent ? parent.orgName : '总部（根）'
  form.value = {
    parentId: parent ? parent.id : 0,
    orgCode: '',
    orgName: '',
    orgType: parent ? (parent.orgType === 1 ? 2 : parent.orgType + 1) : 1,
    cityCode: '',
    leader: '',
    leaderPhone: '',
    sort: 0
  }
  showForm.value = true
}

function openEdit(node: OrgNode) {
  editingId.value = node.id
  parentName.value = node.orgName
  form.value = {
    parentId: node.parentId,
    orgCode: node.orgCode,
    orgName: node.orgName,
    orgType: node.orgType,
    cityCode: node.cityCode || '',
    leader: node.leader || '',
    leaderPhone: node.leaderPhone || '',
    sort: node.sort,
    status: node.status
  }
  showForm.value = true
}

async function submitForm() {
  if (!form.value.orgCode || !form.value.orgName || !form.value.orgType) {
    alert('请填写组织编码、名称并选择类型')
    return
  }
  if (form.value.orgType === 3 && !form.value.cityCode) {
    alert('城市节点必须填写城市编码')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateOrg(editingId.value, form.value)
    } else {
      await createOrg(form.value)
    }
    showForm.value = false
    load()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(node: OrgNode) {
  const target = node.status === 1 ? 0 : 1
  if (!window.confirm(`确认${target === 1 ? '启用' : '停用'}组织 ${node.orgName}？`)) {
    return
  }
  try {
    await updateOrgStatus(node.id, target)
    load()
  } catch (e) {
    alert((e as Error).message)
  }
}

async function remove(node: OrgNode) {
  if (!window.confirm(`确认删除组织 ${node.orgName}？存在子组织或已挂账号将阻止删除。`)) {
    return
  }
  try {
    await deleteOrg(node.id)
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
        <span class="title">组织结构（总部 / 大区 / 城市 / 片区）</span>
        <button class="btn primary" :disabled="loading" @click="openCreate()">新增一级组织</button>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>组织</th>
            <th>类型</th>
            <th>城市编码</th>
            <th>负责人</th>
            <th>排序</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <template v-for="node in tree" :key="node.id">
            <OrgTreeNode
              :node="node"
              :depth="0"
              @create="openCreate"
              @edit="openEdit"
              @toggle="toggleStatus"
              @remove="remove"
            />
          </template>
          <tr v-if="!loading && tree.length === 0">
            <td colspan="7" class="empty">暂无组织，请先新增</td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- 新增/编辑组织 -->
    <div v-if="showForm" class="mask" @click.self="showForm = false">
      <div class="modal">
        <div class="modal-head">
          <h3>{{ editingId ? '编辑组织' : '新增组织' }}（上级：{{ parentName }}）</h3>
          <button class="btn" @click="showForm = false">关闭</button>
        </div>
        <div class="modal-body">
          <div class="form-row"><label>组织编码 *</label><input v-model="form.orgCode" placeholder="如 NC-HENAN-NY" /></div>
          <div class="form-row"><label>组织名称 *</label><input v-model="form.orgName" placeholder="如 南阳城市" /></div>
          <div class="form-row">
            <label>组织类型 *</label>
            <select v-model="form.orgType">
              <option v-for="(label, t) in orgTypeMap" :key="t" :value="Number(t)">{{ label }}</option>
            </select>
          </div>
          <div class="form-row">
            <label>城市编码</label>
            <input v-model="form.cityCode" placeholder="城市节点填写，如 411300" />
          </div>
          <div class="form-row"><label>负责人</label><input v-model="form.leader" placeholder="姓名" /></div>
          <div class="form-row"><label>负责人电话</label><input v-model="form.leaderPhone" placeholder="手机号" /></div>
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
