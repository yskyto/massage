<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  pageAccounts,
  createAccount,
  updateAccount,
  updateAccountStatus,
  resetPassword,
  listAllRoles,
  fetchOrgTreeEnabled,
  listStores,
  type AccountItem,
  type RoleItem,
  type OrgNode,
  type StoreItem
} from '@/api/admin'
import { userTypeMap, dataScopeMap } from '@/constants/dicts'

const list = ref<AccountItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const loading = ref(false)
const error = ref('')

const roleOptions = ref<RoleItem[]>([])
interface OrgOption {
  id: number
  label: string
}
const orgOptions = ref<OrgOption[]>([])
const storeOptions = ref<StoreItem[]>([])

// 弹窗状态
const showCreate = ref(false)
const showEdit = ref(false)
const showReset = ref(false)
const editing = ref<AccountItem | null>(null)
const resetTarget = ref<AccountItem | null>(null)
const saving = ref(false)

// 新建表单
const createForm = ref({
  username: '',
  password: '',
  realName: '',
  userType: 0,
  orgId: 0 as number,
  storeId: 0 as number,
  roleId: 0 as number
})

// 编辑表单
const editForm = ref({
  realName: '',
  userType: 0,
  orgId: 0 as number,
  storeId: 0 as number,
  roleId: 0 as number,
  status: 1
})

const resetPwd = ref('')

/** 组织树扁平化为下拉选项（带层级前缀） */
function flattenOrgs(nodes: OrgNode[], depth: number, out: OrgOption[]) {
  for (const n of nodes) {
    out.push({ id: n.id, label: `${'　'.repeat(depth)}${n.orgName}` })
    if (n.children?.length) {
      flattenOrgs(n.children, depth + 1, out)
    }
  }
  return out
}
function orgLabel(id: number | undefined): string {
  if (!id) return '—'
  const found = orgOptions.value.find((o) => o.id === id)
  return found ? found.label.trim() : `#${id}`
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await pageAccounts(page.value, size.value, keyword.value)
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

async function ensureRoles() {
  if (!roleOptions.value.length) {
    roleOptions.value = await listAllRoles()
  }
}

async function ensureOrgs() {
  if (!orgOptions.value.length) {
    orgOptions.value = flattenOrgs(await fetchOrgTreeEnabled(), 0, [])
  }
}

async function ensureStores() {
  if (!storeOptions.value.length) {
    storeOptions.value = await listStores()
  }
}

/** 门店管理员必须选择门店 */
function isStoreAdminRole(roleId: number): boolean {
  const r = roleOptions.value.find((x) => x.id === roleId)
  return r?.roleCode === 'store_admin'
}

function storeLabel(id: number | undefined): string {
  if (!id) return '—'
  const found = storeOptions.value.find((s) => s.id === id)
  return found ? found.storeName : `#${id}`
}

function openCreate() {
  createForm.value = {
    username: '',
    password: '',
    realName: '',
    userType: 0,
    orgId: orgOptions.value[0]?.id || 0,
    storeId: 0,
    roleId: roleOptions.value[0]?.id || 0
  }
  showCreate.value = true
}

async function submitCreate() {
  if (!createForm.value.username || !createForm.value.password || !createForm.value.roleId) {
    alert('请填写用户名、密码并选择角色')
    return
  }
  if (!createForm.value.orgId) {
    alert('请选择归属组织')
    return
  }
  if (isStoreAdminRole(createForm.value.roleId) && !createForm.value.storeId) {
    alert('门店管理员必须绑定门店')
    return
  }
  saving.value = true
  try {
    await createAccount({ ...createForm.value })
    showCreate.value = false
    search()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openEdit(a: AccountItem) {
  editing.value = a
  editForm.value = {
    realName: a.realName || '',
    userType: a.userType,
    orgId: a.orgId || 0,
    storeId: a.storeId || 0,
    roleId: a.roleId || 0,
    status: a.status
  }
  showEdit.value = true
}

async function submitEdit() {
  if (!editing.value || !editForm.value.roleId) {
    alert('请选择角色')
    return
  }
  if (!editForm.value.orgId) {
    alert('请选择归属组织')
    return
  }
  if (isStoreAdminRole(editForm.value.roleId) && !editForm.value.storeId) {
    alert('门店管理员必须绑定门店')
    return
  }
  saving.value = true
  try {
    await updateAccount(editing.value.id, { ...editForm.value })
    showEdit.value = false
    search()
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(a: AccountItem) {
  const target = a.status === 1 ? 0 : 1
  if (!window.confirm(`确认${target === 1 ? '启用' : '禁用'}账号 ${a.username}？`)) {
    return
  }
  try {
    await updateAccountStatus(a.id, target)
    a.status = target
  } catch (e) {
    alert((e as Error).message)
  }
}

function openReset(a: AccountItem) {
  resetTarget.value = a
  resetPwd.value = ''
  showReset.value = true
}

async function submitReset() {
  if (!resetTarget.value || !resetPwd.value) {
    alert('请输入新密码')
    return
  }
  saving.value = true
  try {
    await resetPassword(resetTarget.value.id, resetPwd.value)
    showReset.value = false
    alert('密码已重置')
  } catch (e) {
    alert((e as Error).message)
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  load()
  await ensureRoles().catch(() => {})
  await ensureOrgs().catch(() => {})
  await ensureStores().catch(() => {})
})
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <input v-model="keyword" placeholder="按用户名搜索" @keyup.enter="search" />
        <button class="btn primary" :disabled="loading" @click="search">查询</button>
        <button class="btn primary" @click="openCreate">新建账号</button>
        <span class="muted">管理端账号（平台运营 / 代理商 / 客服），仅超级管理员可操作</span>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>ID</th>
            <th>用户名</th>
            <th>姓名</th>
            <th>类型</th>
            <th>归属组织</th>
            <th>绑定门店</th>
            <th>角色</th>
            <th>数据范围</th>
            <th>状态</th>
            <th>创建时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="a in list" :key="a.id">
            <td>{{ a.id }}</td>
            <td>{{ a.username }}</td>
            <td>{{ a.realName || '—' }}</td>
            <td>{{ userTypeMap[a.userType] ?? a.userType }}</td>
            <td>{{ a.orgName || orgLabel(a.orgId) }}</td>
            <td>{{ storeLabel(a.storeId) }}</td>
            <td>{{ a.roleName || '—' }}</td>
            <td>
              <span class="badge badge-gray">{{ dataScopeMap[a.dataScope ?? -1] ?? '—' }}</span>
            </td>
            <td>
              <span class="badge" :class="a.status === 1 ? 'badge-ok' : 'badge-off'">
                {{ a.status === 1 ? '正常' : '禁用' }}
              </span>
            </td>
            <td>{{ a.createTime || '—' }}</td>
            <td class="ops">
              <button class="btn" @click="openEdit(a)">编辑</button>
              <button class="btn" @click="toggleStatus(a)">{{ a.status === 1 ? '禁用' : '启用' }}</button>
              <button class="btn" @click="openReset(a)">重置密码</button>
            </td>
          </tr>
          <tr v-if="!loading && list.length === 0">
            <td colspan="11" class="empty">暂无账号</td>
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

    <!-- 新建账号 -->
    <div v-if="showCreate" class="mask" @click.self="showCreate = false">
      <div class="modal">
        <div class="modal-head"><h3>新建账号</h3><button class="btn" @click="showCreate = false">关闭</button></div>
        <div class="modal-body">
          <div class="form-row"><label>用户名 *</label><input v-model="createForm.username" placeholder="登录用户名" /></div>
          <div class="form-row"><label>密码 *</label><input v-model="createForm.password" type="password" placeholder="初始密码" /></div>
          <div class="form-row"><label>真实姓名</label><input v-model="createForm.realName" placeholder="姓名" /></div>
          <div class="form-row">
            <label>账号类型</label>
            <select v-model="createForm.userType">
              <option :value="0">平台运营</option>
              <option :value="1">代理商</option>
              <option :value="2">客服</option>
            </select>
          </div>
          <div class="form-row">
            <label>归属组织</label>
            <select v-model="createForm.orgId">
              <option :value="0">请选择组织</option>
              <option v-for="o in orgOptions" :key="o.id" :value="o.id">{{ o.label }}</option>
            </select>
          </div>
          <div class="form-row">
            <label>绑定门店</label>
            <select v-model="createForm.storeId">
              <option :value="0">请选择门店（门店管理员必选）</option>
              <option v-for="s in storeOptions" :key="s.id" :value="s.id">{{ s.storeName }}</option>
            </select>
          </div>
          <div class="form-row">
            <label>绑定角色 *</label>
            <select v-model="createForm.roleId">
              <option v-for="r in roleOptions" :key="r.id" :value="r.id">{{ r.roleName }}</option>
            </select>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitCreate">保存</button>
        </div>
      </div>
    </div>

    <!-- 编辑账号 -->
    <div v-if="showEdit && editing" class="mask" @click.self="showEdit = false">
      <div class="modal">
        <div class="modal-head"><h3>编辑账号：{{ editing.username }}</h3><button class="btn" @click="showEdit = false">关闭</button></div>
        <div class="modal-body">
          <div class="form-row"><label>真实姓名</label><input v-model="editForm.realName" placeholder="姓名" /></div>
          <div class="form-row">
            <label>账号类型</label>
            <select v-model="editForm.userType">
              <option :value="0">平台运营</option>
              <option :value="1">代理商</option>
              <option :value="2">客服</option>
            </select>
          </div>
          <div class="form-row">
            <label>归属组织</label>
            <select v-model="editForm.orgId">
              <option :value="0">请选择组织</option>
              <option v-for="o in orgOptions" :key="o.id" :value="o.id">{{ o.label }}</option>
            </select>
          </div>
          <div class="form-row">
            <label>绑定门店</label>
            <select v-model="editForm.storeId">
              <option :value="0">请选择门店（门店管理员必选）</option>
              <option v-for="s in storeOptions" :key="s.id" :value="s.id">{{ s.storeName }}</option>
            </select>
          </div>
          <div class="form-row">
            <label>绑定角色</label>
            <select v-model="editForm.roleId">
              <option v-for="r in roleOptions" :key="r.id" :value="r.id">{{ r.roleName }}</option>
            </select>
          </div>
          <div class="form-row">
            <label>状态</label>
            <select v-model="editForm.status">
              <option :value="1">正常</option>
              <option :value="0">禁用</option>
            </select>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitEdit">保存</button>
        </div>
      </div>
    </div>

    <!-- 重置密码 -->
    <div v-if="showReset && resetTarget" class="mask" @click.self="showReset = false">
      <div class="modal">
        <div class="modal-head"><h3>重置密码：{{ resetTarget.username }}</h3><button class="btn" @click="showReset = false">关闭</button></div>
        <div class="modal-body">
          <div class="form-row"><label>新密码 *</label><input v-model="resetPwd" type="password" placeholder="输入新密码" /></div>
        </div>
        <div class="modal-foot">
          <button class="btn primary" :disabled="saving" @click="submitReset">确认重置</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.error { color: var(--danger); font-size: 13px; margin-bottom: 10px; }
.empty { text-align: center; color: var(--text-3); padding: 32px 0; }
.ops { display: flex; gap: 8px; }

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
.form-row label { width: 80px; flex-shrink: 0; font-size: 13px; color: var(--text-2); text-align: right; }
.form-row input, .form-row select {
  flex: 1; padding: 9px 12px; border: 1px solid var(--border); border-radius: 8px;
  font-size: 14px; outline: none;
}
.form-row input:focus, .form-row select:focus { border-color: var(--primary); }
</style>
