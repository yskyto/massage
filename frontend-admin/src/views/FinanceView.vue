<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchFinanceSummary, runReconcile, type FinanceSummary, type ReconcileResult } from '@/api/admin'

const loading = ref(false)
const error = ref('')
const s = ref<FinanceSummary | null>(null)
const rec = ref<ReconcileResult | null>(null)
const reconciling = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    s.value = await fetchFinanceSummary()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

async function reconcile() {
  reconciling.value = true
  try {
    rec.value = await runReconcile()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    reconciling.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <section class="card">
      <div class="toolbar">
        <h3 class="title">财务汇总</h3>
        <span v-if="s" class="muted">
          订单 {{ s.orderCount }} 单 · 已完成 {{ s.finishedOrderCount }} 单
        </span>
        <button class="btn primary" :disabled="reconciling" @click="reconcile">
          {{ reconciling ? '对账中…' : '运行资金守恒对账' }}
        </button>
      </div>

      <p v-if="error" class="error">{{ error }}</p>

      <div v-if="s" class="cards">
        <div class="stat"><span>平台佣金收入</span><b class="money">¥{{ s.platformIncome.toFixed(2) }}</b></div>
        <div class="stat"><span>技师结算池</span><b>¥{{ s.technicianSettled.toFixed(2) }}</b></div>
        <div class="stat"><span>代理商分成</span><b>¥{{ s.agentIncome.toFixed(2) }}</b></div>
        <div class="stat"><span>已支付总额</span><b>¥{{ s.paidAmount.toFixed(2) }}</b></div>
        <div class="stat"><span>退款总额</span><b class="warn">¥{{ s.refundAmount.toFixed(2) }}</b></div>
        <div class="stat"><span>违约金</span><b class="warn">¥{{ s.penaltyAmount.toFixed(2) }}</b></div>
      </div>
    </section>

    <section v-if="rec" class="card">
      <h3 class="title">对账结果</h3>
      <div class="rec-banner" :class="rec.balanced ? 'ok' : 'bad'">
        {{ rec.balanced ? '✓ 资金守恒：冻结 = 解冻 + 退款 + 违约金，差额 0' : '✗ 存在差额，请核查' }}
      </div>
      <div class="kv-grid">
        <div><span>Σ冻结</span><b>¥{{ rec.frozenAmount.toFixed(2) }}</b></div>
        <div><span>Σ支出</span><b>¥{{ rec.outflowAmount.toFixed(2) }}</b></div>
        <div><span>差额</span><b :class="rec.diffAmount === 0 ? '' : 'warn'">¥{{ rec.diffAmount.toFixed(2) }}</b></div>
      </div>
      <ul class="items">
        <li v-for="(it, i) in rec.items" :key="i">{{ it }}</li>
      </ul>
      <div class="wechat">
        <span class="badge" :class="rec.wechat.matched ? 'badge-ok' : 'badge-off'">
          {{ rec.wechat.matched ? '微信对账：无差异' : '微信对账：有差异' }}
        </span>
        <span class="muted">（{{ rec.wechat.remark }} 对账日 {{ rec.wechat.fileDate }}）</span>
      </div>
    </section>
  </div>
</template>

<style scoped>
.title { font-size: 15px; margin: 0; }
.error { color: var(--danger); font-size: 13px; margin-bottom: 10px; }
.cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 12px; margin-top: 14px; }
.stat { background: #f7f8fa; border-radius: 10px; padding: 14px; }
.stat span { display: block; font-size: 12px; color: var(--text-2); margin-bottom: 8px; }
.stat b { font-size: 18px; }
.stat b.money { color: var(--primary); }
.stat b.warn { color: #d97706; }
.rec-banner { padding: 12px 14px; border-radius: 10px; font-size: 14px; font-weight: 600; margin: 12px 0; }
.rec-banner.ok { background: #e8f7f0; color: #0fa36b; }
.rec-banner.bad { background: #fdeceb; color: #d54941; }
.kv-grid { display: flex; gap: 24px; padding: 10px 0; border-bottom: 1px solid #f2f3f5; }
.kv-grid div span { font-size: 12px; color: var(--text-2); display: block; }
.kv-grid div b { font-size: 16px; }
.kv-grid .warn { color: #d97706; }
.items { margin: 10px 0; padding-left: 18px; color: var(--text-2); font-size: 13px; }
.items li { margin: 4px 0; }
.wechat { display: flex; align-items: center; gap: 8px; margin-top: 10px; font-size: 13px; }
</style>
