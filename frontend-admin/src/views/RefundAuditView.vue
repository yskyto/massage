<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { pageRefunds, auditRefund, type RefundApplicationItem } from '@/api/admin'

const statusTabs = [
  { label: '待审核', value: 0 },
  { label: '已同意', value: 1 },
  { label: '已驳回', value: 2 },
  { label: '全部', value: -1 }
]
const statusLabel = (s: number) => statusTabs.find((t) => t.value === s)?.label ?? `未知(${s})`

const list = ref<RefundApplicationItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const activeStatus = ref(-1)
const loading = ref(false)
const error = ref('')

// 审核弹窗
const auditVisible = ref(false)
const auditTarget = ref<RefundApplicationItem | null>(null)
const auditAction = ref<'approve' | 'reject'>('approve')
const auditRemark = ref('')
const auditSubmitting = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await pageRefunds(activeStatus.value, page.value, size.value)
    list.value = res.list
    total.value = res.total
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function switchTab(v: number) {
  activeStatus.value = v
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

function openAudit(row: RefundApplicationItem, action: 'approve' | 'reject') {
  auditTarget.value = row
  auditAction.value = action
  auditRemark.value = ''
  auditVisible.value = true
}

async function submitAudit() {
  if (!auditTarget.value) return
  auditSubmitting.value = true
  try {
    await auditRefund(auditTarget.value.id, auditAction.value, auditRemark.value.trim())
    auditVisible.value = false
    load()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    auditSubmitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <div class="tabs">
          <button
            v-for="t in statusTabs"
            :key="t.value"
            class="tab"
            :class="{ active: activeStatus === t.value }"
            @click="switchTab(t.value)"
          >
            {{ t.label }}
          </button>
        </div>
        <span class="muted">共 {{ total }} 条退款申请</span>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <table class="table">
        <thead>
          <tr>
            <th>ID</th>
            <th>订单ID</th>
            <th>用户ID</th>
            <th>技师ID</th>
            <th>退款金额</th>
            <th>退款理由</th>
            <th>状态</th>
            <th>审核人</th>
            <th>审核备注</th>
            <th>申请时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in list" :key="r.id">
            <td>{{ r.id }}</td>
            <td>{{ r.orderId }}</td>
            <td>{{ r.userId }}</td>
            <td>{{ r.technicianId ?? '—' }}</td>
            <td>¥{{ r.amount }}</td>
            <td class="reason">{{ r.reason || '—' }}</td>
            <td>
              <span class="badge" :class="r.status === 0 ? 'badge-warn' : r.status === 1 ? 'badge-ok' : 'badge-gray'">
                {{ statusLabel(r.status) }}
              </span>
            </td>
            <td>{{ r.auditName || '—' }}</td>
            <td class="reason">{{ r.auditRemark || '—' }}</td>
            <td>{{ r.createTime || '—' }}</td>
            <td>
              <template v-if="r.status === 0">
                <button class="btn primary btn-sm" @click="openAudit(r, 'approve')">通过</button>
                <button class="btn danger btn-sm" @click="openAudit(r, 'reject')">驳回</button>
              </template>
              <span v-else class="muted">已处理</span>
            </td>
          </tr>
          <tr v-if="!loading && list.length === 0">
            <td colspan="11" class="empty">暂无退款申请</td>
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

    <!-- 审核确认弹窗 -->
    <div v-if="auditVisible" class="modal-mask" @click.self="auditVisible = false">
      <div class="modal">
        <h3>{{ auditAction === 'approve' ? '通过退款申请' : '驳回退款申请' }}</h3>
        <p class="muted">
          订单 #{{ auditTarget?.orderId }}，退款金额 ¥{{ auditTarget?.amount }}
        </p>
        <p class="muted">{{ auditTarget?.reason || '（无退款理由）' }}</p>
        <textarea
          v-model="auditRemark"
          class="ta"
          rows="3"
          :placeholder="auditAction === 'approve' ? '审核备注（可空）' : '驳回原因（建议填写）'"
        ></textarea>
        <div class="modal-actions">
          <button class="btn" @click="auditVisible = false">取消</button>
          <button class="btn primary" :disabled="auditSubmitting" @click="submitAudit">
            {{ auditAction === 'approve' ? '确认通过' : '确认驳回' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  gap: 6px;
}
.tab {
  padding: 7px 14px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--card);
  font-size: 13px;
  cursor: pointer;
}
.tab.active {
  background: var(--primary);
  color: #fff;
  border-color: var(--primary);
}
.error {
  color: var(--danger);
  font-size: 13px;
  margin-bottom: 10px;
}
.reason {
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.btn-sm {
  padding: 5px 10px;
  font-size: 13px;
  margin-right: 4px;
}
.empty {
  text-align: center;
  color: var(--text-3);
  padding: 32px 0;
}
.badge-warn {
  background: #fff4e5;
  color: #d97706;
}
.ta {
  width: 100%;
  box-sizing: border-box;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 13px;
  margin: 10px 0;
}
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}
.modal {
  width: 380px;
  max-width: 92vw;
  background: var(--card);
  border-radius: 12px;
  padding: 18px 20px;
}
.modal h3 {
  margin: 0 0 6px;
  font-size: 15px;
}
.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
