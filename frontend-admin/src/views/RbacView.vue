<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  pageRoles,
  createRole,
  updateRole,
  updateRoleStatus,
  listPermissions,
  assignPermissions,
  type RoleItem,
  type PermissionItem
} from '@/api/admin'
import { dataScopeMap } from '@/constants/dicts'

const list = ref<RoleItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const loading = ref(false)
const error = ref('')

// 权限点
const perms = ref<PermissionItem[]>([])

// 弹窗
const showCreate = ref(false)
const showEdit = ref(false)
const showAssign = ref(false)
const saving = ref(false)
const editingId = ref(0)
const assignTarget = ref<RoleItem | null>(null)
const checkedPermIds = ref<number[]>([])

const createForm = ref({ roleCode: '', roleName: '', dataScope: 0 })
const editForm = ref({ roleName: '', dataScope: 0, status: 1 })

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await pageRoles(page.value, size.value, keyword.value)
    list.value = res.list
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

function openCreate() {
  createForm.value = { roleCode: '', roleName: '', dataScope: 0 }
  showCreate.value = true
}

async function submitCreate() {
  if (!createForm.value.roleCode || !createForm.value.roleName) {
    alert('请填写角色编码与名称')
    return
  }
  saving.value = true
  try {
    await createRole({ ...createForm.value })
    showCreate.value = false
    search()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openEdit(r: RoleItem) {
  editingId.value = r.id
  editForm.value = { roleName: r.roleName, dataScope: r.dataScope, status: r.status }
  showEdit.value = true
}

async function submitEdit() {
  if (!editForm.value.roleName) {
    alert('请填写角色名称')
    return
  }
  saving.value = true
  try {
    await updateRole(editingId.value, { ...editForm.value })
    showEdit.value = false
    search()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(r: RoleItem) {
  const target = r.status === 1 ? 0 : 1
  if (!window.confirm(`确认${target === 1 ? '启用' : '停用'}角色 ${r.roleName}？`)) {
    return
  }
  try {
    await updateRoleStatus(r.id, target)
    r.status = target
  } catch (e) {
    alert((e as Error).message)
  }
}

async function openAssign(r: RoleItem) {
  if (!perms.value.length) {
    try {
      perms.value = await listPermissions()
    } catch (e) {
      alert((e as Error).message)
      return
    }
  }
  assignTarget.value = r
  // 已分配权限点按 permCodes 回显
  const known = new Map(perms.value.map((p) => [p.permCode, p.id]))
  checkedPermIds.value = (r.permCodes || [])
    .map((c) => known.get(c))
    .filter((id): id is number => id != null)
  showAssign.value = true
}

async function submitAssign() {
  if (!assignTarget.value) {
    return
  }
  saving.value = true
  try {
    await assignPermissions(assignTarget.value.id, checkedPermIds.value)
    showAssign.value = false
    search()
    alert('权限已保存，账号重新登录后生效')
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

function togglePerm(id: number) {
  const i = checkedPermIds.value.indexOf(id)
  if (i >= 0) {
    checkedPermIds.value.splice(i, 1)
  } else {
    checkedPermIds.value.push(id)
  }
}

onMounted(load)
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <input v-model="keyword" placeholder="按角色名称/编码搜索" @keyup.enter="search" />
        <button class="btn primary" :disabled="loading" @click="search">查询</button>
        <button class="btn primary" @click="openCreate">新建角色</button>
        <span class="muted">角色 = 功能权限（权限点）+ 数据权限（data_scope）</span>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>ID</th>
            <th>角色编码</th>
            <th>角色名称</th>
            <th>数据范围</th>
            <th>权限点</th>
            <th>状态</th>
            <th>创建时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in list" :key="r.id">
            <td>{{ r.id }}</td>
            <td>{{ r.roleCode }}</td>
            <td>{{ r.roleName }}</td>
            <td>
              <span class="badge badge-gray">{{ dataScopeMap[r.dataScope] ?? r.dataScope }}</span>
            </td>
            <td class="perms-cell">
              <span v-for="c in (r.permCodes || []).slice(0, 5)" :key="c" class="badge badge-gray">{{ c }}</span>
              <span v-if="(r.permCodes || []).length > 5" class="muted">+{{ (r.permCodes || []).length - 5 }}</span>
            </td>
            <td>
              <span class="badge" :class="r.status === 1 ? 'badge-ok' : 'badge-off'">
                {{ r.status === 1 ? '启用' : '停用' }}
              </span>
            </td>
            <td>{{ r.createTime || '—' }}</td>
            <td class="ops">
              <button class="btn" @click="openEdit(r)">编辑</button>
              <button class="btn" @click="toggleStatus(r)">{{ r.status === 1 ? '停用' : '启用' }}</button>
              <button class="btn primary" @click="openAssign(r)">分配权限</button>
            </td>
          </tr>
          <tr v-if="!loading && list.length === 0">
            <td colspan="8" class="empty">暂无角色</td>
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

    <!-- 新建角色 -->
    <div v-if="showCreate" class="mask" @click.self="showCreate = false">
      <div class="modal">
        <div class="modal-head"><h3>新建角色</h3><button class="btn" @click="showCreate = false">关闭</button></div>
        <div class="modal-body">
          <div class="form-row"><label>角色编码 *</label><input v-model="createForm.roleCode" placeholder="如 city_manager" /></div>
          <div class="form-row"><label>角色名称 *</label><input v-model="createForm.roleName" placeholder="如 城市经理" /></div>
          <div class="form-row">
            <label>数据范围</label>
            <select v-model="createForm.dataScope">
              <option :value="0">全部数据</option>
              <option :value="1">本组织及子组织</option>
              <option :value="2">仅本组织</option>
              <option :value="3">仅本人</option>
            </select>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitCreate">保存</button>
        </div>
      </div>
    </div>

    <!-- 编辑角色 -->
    <div v-if="showEdit" class="mask" @click.self="showEdit = false">
      <div class="modal">
        <div class="modal-head"><h3>编辑角色</h3><button class="btn" @click="showEdit = false">关闭</button></div>
        <div class="modal-body">
          <div class="form-row"><label>角色名称 *</label><input v-model="editForm.roleName" /></div>
          <div class="form-row">
            <label>数据范围</label>
            <select v-model="editForm.dataScope">
              <option :value="0">全部数据</option>
              <option :value="1">本组织及子组织</option>
              <option :value="2">仅本组织</option>
              <option :value="3">仅本人</option>
            </select>
          </div>
          <div class="form-row">
            <label>状态</label>
            <select v-model="editForm.status">
              <option :value="1">启用</option>
              <option :value="0">停用</option>
            </select>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitEdit">保存</button>
        </div>
      </div>
    </div>

    <!-- 分配权限 -->
    <div v-if="showAssign && assignTarget" class="mask" @click.self="showAssign = false">
      <div class="modal wide">
        <div class="modal-head">
          <h3>分配权限：{{ assignTarget.roleName }}（{{ assignTarget.roleCode }}）</h3>
          <button class="btn" @click="showAssign = false">关闭</button>
        </div>
        <div class="modal-body">
          <p class="muted assign-tip">勾选该角色可访问的功能权限点；数据范围由角色 data_scope 控制</p>
          <div class="perm-grid">
            <label v-for="p in perms" :key="p.id" class="perm-item">
              <input
                type="checkbox"
                :checked="checkedPermIds.includes(p.id)"
                @change="togglePerm(p.id)"
              />
              <span>{{ p.permName }}</span>
              <code>{{ p.permCode }}</code>
            </label>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitAssign">保存</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.error { color: var(--danger); font-size: 13px; margin-bottom: 10px; }
.empty { text-align: center; color: var(--text-3); padding: 32px 0; }
.ops { display: flex; gap: 8px; flex-wrap: wrap; }
.perms-cell { display: flex; gap: 4px; flex-wrap: wrap; max-width: 260px; }

.mask {
  position: fixed; inset: 0; background: rgba(15, 23, 42, 0.4);
  display: flex; align-items: center; justify-content: center; z-index: 100;
}
.modal {
  width: 460px; max-width: calc(100vw - 32px); background: #fff;
  border-radius: 12px; box-shadow: 0 18px 48px rgba(0, 0, 0, 0.16);
  display: flex; flex-direction: column; max-height: 86vh;
}
.modal.wide { width: 620px; }
.modal-head { display: flex; align-items: center; justify-content: space-between; padding: 14px 20px; border-bottom: 1px solid var(--border); }
.modal-head h3 { font-size: 15px; }
.modal-body { padding: 18px 20px; overflow-y: auto; }
.modal-foot { padding: 12px 20px; border-top: 1px solid var(--border); display: flex; justify-content: flex-end; }
.form-row { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.form-row label { width: 80px; flex-shrink: 0; font-size: 13px; color: var(--text-2); text-align: right; }
.form-row input, .form-row select {
  flex: 1; padding: 9px 12px; border: 1px solid var(--border); border-radius: 8px;
  font-size: 14px; outline: none;
}
.form-row input:focus, .form-row select:focus { border-color: var(--primary); }

.assign-tip { margin-bottom: 12px; }
.perm-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px 16px; }
.perm-item { display: flex; align-items: center; gap: 8px; font-size: 14px; padding: 6px 8px; border: 1px solid var(--border); border-radius: 8px; cursor: pointer; }
.perm-item code { color: var(--text-3); font-size: 12px; }
</style>
