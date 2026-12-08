<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { pageOrders, type OrderItem } from '@/api/admin'
import { useAppStore } from '@/stores/app'
import { orderStatusMap as statusMap } from '@/constants/dicts'

const app = useAppStore()

const list = ref<OrderItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const orderNo = ref('')
const orderStatus = ref(-1)
const loading = ref(false)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await pageOrders(page.value, size.value, orderNo.value, orderStatus.value)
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

onMounted(load)
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <input v-model="orderNo" placeholder="按订单号搜索" @keyup.enter="search" />
        <select v-model="orderStatus" class="sel">
          <option :value="-1">全部状态</option>
          <option v-for="(label, s) in statusMap" :key="s" :value="Number(s)">{{ label }}</option>
        </select>
        <button class="btn primary" :disabled="loading" @click="search">查询</button>
        <span v-if="app.adminInfo?.dataScope === 0" class="muted">数据权限：全部城市</span>
        <span v-else-if="app.adminInfo?.dataScope === 1" class="muted">
          数据权限：本组织及子组织（{{ app.adminInfo.orgName || '未绑定组织' }}）
        </span>
        <span v-else-if="app.adminInfo?.dataScope === 2" class="muted">
          数据权限：仅本组织（{{ app.adminInfo.orgName || '未绑定组织' }}）
        </span>
        <span v-else class="muted">数据权限：仅本人（无可视订单）</span>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>ID</th>
            <th>订单号</th>
            <th>用户ID</th>
            <th>技师ID</th>
            <th>城市</th>
            <th>金额</th>
            <th>实付</th>
            <th>状态</th>
            <th>下单时间</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="o in list" :key="o.id">
            <td>{{ o.id }}</td>
            <td>{{ o.orderNo }}</td>
            <td>{{ o.userId }}</td>
            <td>{{ o.technicianId ?? '—' }}</td>
            <td>{{ o.cityCode || '—' }}</td>
            <td>¥{{ o.amount }}</td>
            <td>¥{{ o.payAmount }}</td>
            <td>
              <span class="badge" :class="o.orderStatus === 6 ? 'badge-ok' : o.orderStatus === 7 ? 'badge-off' : 'badge-gray'">
                {{ statusMap[o.orderStatus] ?? o.orderStatus }}
              </span>
            </td>
            <td>{{ o.createTime || '—' }}</td>
          </tr>
          <tr v-if="!loading && list.length === 0">
            <td colspan="9" class="empty">暂无订单（数据权限内无可视订单）</td>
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
  </div>
</template>

<style scoped>
.sel {
  padding: 8px 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 14px;
  background: var(--card);
}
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
</style>
