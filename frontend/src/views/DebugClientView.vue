<script setup lang="ts">
import { ref } from 'vue'
import { fetchClientOrder, type ClientOrderDetail } from '@/api/client'
import { useAppStore } from '@/stores/app'

const app = useAppStore()
const orderId = ref('1')
const result = ref<ClientOrderDetail | null>(null)
const raw = ref('')
const error = ref('')
const loading = ref(false)

async function run() {
  const id = Number(orderId.value)
  if (!Number.isInteger(id) || id <= 0) {
    error.value = '请输入有效的订单 ID'
    return
  }
  loading.value = true
  error.value = ''
  result.value = null
  raw.value = ''
  try {
    const res = await fetchClientOrder(id)
    result.value = res
    raw.value = JSON.stringify(res, null, 2)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div>
    <section class="card">
      <h2>BFF 聚合接口调试</h2>
      <p class="muted">
        一次调用聚合 4 个功能服务（订单 + 用户 + 技师 + 优惠券）：<code>GET /client-service/client/order/{id}</code>。
        需要用户登录态（Bearer token 自动携带），trade-service 当前为 mock 订单数据。
      </p>

      <div class="run-row">
        <input v-model="orderId" placeholder="订单 ID" class="grow" />
        <button class="btn primary" :disabled="loading" @click="run">
          {{ loading ? '请求中…' : '调用聚合接口' }}
        </button>
      </div>

      <p v-if="!app.token" class="warn">当前未登录：请先到「用户中心」完成登录，聚合接口会校验会话。</p>
      <p v-if="error" class="error">{{ error }}</p>
    </section>

    <section class="card" v-if="raw">
      <div class="head-row">
        <h2>返回结果</h2>
        <span v-if="result" class="tag ok">聚合成功</span>
      </div>
      <pre class="json">{{ raw }}</pre>
    </section>
  </div>
</template>

<style scoped>
.card {
  background: var(--card);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  padding: 20px;
  margin-bottom: 16px;
}

h2 {
  font-size: 16px;
  margin-bottom: 12px;
}

.muted {
  color: var(--text-2);
  font-size: 13px;
  margin-bottom: 14px;
}

code {
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 4px;
  padding: 1px 6px;
  font-size: 13px;
}

.run-row {
  display: flex;
  gap: 10px;
}

.grow {
  flex: 1;
}

input {
  padding: 9px 12px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 14px;
  outline: none;
}

input:focus {
  border-color: var(--primary);
}

.btn {
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 6px;
  padding: 8px 14px;
  font-size: 14px;
  cursor: pointer;
}

.btn.primary {
  background: var(--primary);
  border-color: var(--primary);
  color: #fff;
}

.warn {
  color: #b25e09;
  background: #fdf6ec;
  border-radius: 6px;
  padding: 8px 12px;
  font-size: 13px;
  margin-top: 12px;
}

.error {
  color: var(--danger);
  font-size: 13px;
  margin-top: 12px;
}

.head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.head-row h2 {
  margin-bottom: 0;
}

.tag.ok {
  color: var(--ok);
  border: 1px solid var(--ok);
  border-radius: 999px;
  padding: 1px 8px;
  font-size: 12px;
}

.json {
  margin-top: 12px;
  background: #1f2329;
  color: #d3d7de;
  border-radius: 8px;
  padding: 16px;
  font-size: 13px;
  line-height: 1.6;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 420px;
  overflow-y: auto;
}
</style>
