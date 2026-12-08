<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  pageUsers,
  getUserDetail,
  updateUserStatus,
  type AdminUserItem,
  type AdminUserDetail
} from '@/api/admin'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

const list = ref<AdminUserItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const phone = ref('')
const loading = ref(false)
const error = ref('')

// 详情抽屉
const detailVisible = ref(false)
const detail = ref<AdminUserDetail | null>(null)
const detailLoading = ref(false)

const canDetail = app.hasPerm('user:detail')
const canStatus = app.hasPerm('user:status')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await pageUsers(page.value, size.value, phone.value)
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

async function openDetail(u: AdminUserItem) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await getUserDetail(u.id)
  } catch (e) {
    detail.value = null
    alert((e as Error).message)
  } finally {
    detailLoading.value = false
  }
}

async function toggleStatus(u: AdminUserItem) {
  const target = u.status === 1 ? 0 : 1
  if (!window.confirm(`确认${target === 1 ? '启用' : '禁用'}用户 ${u.nickname || u.phone}？`)) {
    return
  }
  try {
    await updateUserStatus(u.id, target)
    u.status = target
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
        <input v-model="phone" placeholder="按手机号搜索" @keyup.enter="search" />
        <button class="btn primary" :disabled="loading" @click="search">查询</button>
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
            <th>ID</th>
            <th>手机号</th>
            <th>昵称</th>
            <th>真实姓名</th>
            <th>实名状态</th>
            <th>城市</th>
            <th>状态</th>
            <th>注册时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in list" :key="u.id">
            <td>{{ u.id }}</td>
            <td>{{ u.phone }}</td>
            <td>{{ u.nickname }}</td>
            <td>{{ u.realName || '—' }}</td>
            <td>
              <span class="badge" :class="u.isRealAuth === 1 ? 'badge-ok' : 'badge-gray'">
                {{ u.isRealAuth === 1 ? '已实名' : '未实名' }}
              </span>
            </td>
            <td>{{ u.cityCode || '—' }}</td>
            <td>
              <span class="badge" :class="u.status === 1 ? 'badge-ok' : 'badge-off'">
                {{ u.status === 1 ? '正常' : '禁用' }}
              </span>
            </td>
            <td>{{ u.createTime || '—' }}</td>
            <td class="ops">
              <button v-if="canDetail" class="btn" @click="openDetail(u)">详情</button>
              <button v-if="canStatus" class="btn" @click="toggleStatus(u)">
                {{ u.status === 1 ? '禁用' : '启用' }}
              </button>
            </td>
          </tr>
          <tr v-if="!loading && list.length === 0">
            <td colspan="9" class="empty">暂无用户（可在 C 端注册或等待数据）</td>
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

    <!-- 详情抽屉 -->
    <div v-if="detailVisible" class="mask" @click.self="detailVisible = false">
      <div class="drawer">
        <div class="drawer-head">
          <h3>用户详情</h3>
          <button class="btn" @click="detailVisible = false">关闭</button>
        </div>
        <div v-if="detailLoading" class="muted drawer-body">加载中…</div>
        <div v-else-if="detail" class="drawer-body">
          <div class="kv">
            <span class="k">ID</span><span>{{ detail.id }}</span>
            <span class="k">手机号</span><span>{{ detail.phone }}</span>
            <span class="k">昵称</span><span>{{ detail.nickname || '—' }}</span>
            <span class="k">真实姓名</span><span>{{ detail.realName || '—' }}</span>
            <span class="k">城市</span><span>{{ detail.cityCode || '—' }}</span>
            <span class="k">实名状态</span>
            <span>{{ detail.isRealAuth === 1 ? '已实名' : '未实名' }}</span>
            <span class="k">账号状态</span>
            <span>{{ detail.status === 1 ? '正常' : '禁用' }}</span>
            <span class="k">注册时间</span><span>{{ detail.createTime || '—' }}</span>
          </div>
          <h4 class="addr-title">常用地址（{{ detail.addresses.length }}）</h4>
          <table v-if="detail.addresses.length" class="table">
            <thead>
              <tr><th>联系人</th><th>电话</th><th>地址</th><th>默认</th></tr>
            </thead>
            <tbody>
              <tr v-for="a in detail.addresses" :key="a.id">
                <td>{{ a.contact || '—' }}</td>
                <td>{{ a.phone || '—' }}</td>
                <td>{{ a.address || '—' }}</td>
                <td>{{ a.isDefault === 1 ? '是' : '—' }}</td>
              </tr>
            </tbody>
          </table>
          <p v-else class="muted">暂无地址</p>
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
}

.mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.4);
  display: flex;
  justify-content: flex-end;
  z-index: 100;
}

.drawer {
  width: 460px;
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

.addr-title {
  font-size: 14px;
  margin: 18px 0 10px;
  color: var(--text);
}
</style>
