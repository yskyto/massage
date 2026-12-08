<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import {
  fetchDashboardSummary,
  fetchDashboardTrend,
  fetchDashboardCityHeat,
  fetchDashboardFunnel,
  type DashboardSummary,
  type TrendPoint,
  type CityHeat,
  type FunnelPoint
} from '@/api/admin'

const loading = ref(true)
const error = ref('')
const summary = ref<DashboardSummary | null>(null)
const trend = ref<TrendPoint[]>([])
const cityHeat = ref<CityHeat[]>([])
const funnel = ref<FunnelPoint[]>([])

const money = (v?: number | null) =>
  v == null ? '—' : '¥' + Number(v).toLocaleString('zh-CN', { maximumFractionDigits: 2 })
const num = (v?: number | null) => (v == null ? '—' : Number(v).toLocaleString('zh-CN'))

/** 趋势图：双系列归一化折线（订单量 / GMV），SVG 手绘，无第三方图表依赖 */
const trendChart = computed(() => {
  const pts = trend.value
  if (!pts.length) return ''
  const W = 760, H = 220, PAD = 36, BOT = 30
  const maxOrder = Math.max(1, ...pts.map((p) => p.orderCount))
  const maxGmv = Math.max(1, ...pts.map((p) => p.gmv))
  const step = (W - PAD * 2) / Math.max(1, pts.length - 1)
  const orderPath = pts
    .map((p, i) => `${i === 0 ? 'M' : 'L'}${(PAD + i * step).toFixed(1)},${(H - BOT - (p.orderCount / maxOrder) * (H - PAD - BOT)).toFixed(1)}`)
    .join(' ')
  const gmvPath = pts
    .map((p, i) => `${i === 0 ? 'M' : 'L'}${(PAD + i * step).toFixed(1)},${(H - BOT - (p.gmv / maxGmv) * (H - PAD - BOT)).toFixed(1)}`)
    .join(' ')
  const area = pts
    .map((p, i) => `${i === 0 ? 'M' : 'L'}${(PAD + i * step).toFixed(1)},${(H - BOT - (p.gmv / maxGmv) * (H - PAD - BOT)).toFixed(1)}`)
    .join(' ') + ` L${(W - PAD).toFixed(1)},${H - BOT} L${PAD},${H - BOT} Z`
  const labels = pts
    .map((p, i) => `<text x="${(PAD + i * step).toFixed(1)}" y="${H - 8}" text-anchor="middle" class="tick">${p.date.slice(5)}</text>`)
    .join('')
  const grid = Array.from({ length: 5 }, (_, i) => {
    const y = (PAD + (i * (H - PAD - BOT)) / 4).toFixed(1)
    return `<line x1="${PAD}" y1="${y}" x2="${W - PAD}" y2="${y}" class="grid"/>`
  }).join('')
  return `<svg viewBox="0 0 ${W} ${H}" class="chart">${grid}${area}${orderPath ? `<path d="${orderPath}" class="line line-order"/>` : ''}<path d="${gmvPath}" class="line line-gmv"/>${labels}</svg>`
})

/** 漏斗：各环节相对下单的转化宽度 */
const funnelMax = computed(() => Math.max(1, ...funnel.value.map((f) => f.count)))
const funnelRate = (count: number) => (count / funnelMax.value) * 100

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [s, t, c, f] = await Promise.all([
      fetchDashboardSummary(),
      fetchDashboardTrend(7),
      fetchDashboardCityHeat(10),
      fetchDashboardFunnel()
    ])
    summary.value = s
    trend.value = t || []
    cityHeat.value = c || []
    funnel.value = f || []
  } catch (e) {
    error.value = (e as Error).message || '看板数据加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="dash">
    <div class="dash-head">
      <h2>经营看板</h2>
      <button class="btn refresh" :disabled="loading" @click="load">{{ loading ? '加载中…' : '刷新' }}</button>
    </div>
    <p v-if="error" class="err">{{ error }}</p>

    <!-- 指标卡 -->
    <section class="cards" v-if="summary">
      <div class="stat"><span class="lab">今日订单</span><b class="num">{{ num(summary.orderCountToday) }}</b><i class="sub">昨日 {{ num(summary.orderCountYesterday) }}</i></div>
      <div class="stat money"><span class="lab">今日 GMV</span><b class="num">{{ money(summary.gmvToday) }}</b><i class="sub">昨日 {{ money(summary.gmvYesterday) }}</i></div>
      <div class="stat"><span class="lab">累计订单</span><b class="num">{{ num(summary.orderCountTotal) }}</b></div>
      <div class="stat money"><span class="lab">累计 GMV</span><b class="num">{{ money(summary.gmvTotal) }}</b></div>
      <div class="stat"><span class="lab">注册用户</span><b class="num">{{ num(summary.userCount) }}</b></div>
      <div class="stat"><span class="lab">在册技师</span><b class="num">{{ num(summary.technicianCount) }}</b></div>
    </section>

    <div class="grid2" v-if="trend.length">
      <!-- 近 7 日趋势 -->
      <section class="card">
        <h3>近 7 日订单 / GMV 趋势</h3>
        <div class="legend"><span class="dot d-o"></span>订单量<span class="dot d-g"></span>GMV</div>
        <div class="chart-wrap" v-html="trendChart"></div>
      </section>

      <!-- 城市热力 -->
      <section class="card" v-if="cityHeat.length">
        <h3>城市订单热力 Top {{ cityHeat.length }}</h3>
        <table class="heat">
          <thead><tr><th>#</th><th>城市</th><th>订单量</th><th>GMV</th><th style="width:34%">占比</th></tr></thead>
          <tbody>
            <tr v-for="(c, i) in cityHeat" :key="c.cityCode + i">
              <td class="idx">{{ i + 1 }}</td>
              <td>{{ c.cityName || c.cityCode }}</td>
              <td class="r">{{ num(c.orderCount) }}</td>
              <td class="r">{{ money(c.gmv) }}</td>
              <td>
                <div class="bar"><i :style="{ width: (c.orderCount / Math.max(1, cityHeat[0].orderCount) * 100) + '%' }"></i></div>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
    </div>

    <!-- 漏斗 -->
    <section class="card" v-if="funnel.length">
      <h3>订单漏斗（下单 → 支付 → 接单 → 完成）</h3>
      <div class="funnel">
        <div v-for="f in funnel" :key="f.step" class="f-row">
          <span class="f-name">{{ f.name }}</span>
          <div class="f-track"><i :style="{ width: funnelRate(f.count) + '%' }" :class="'f-' + f.step"></i></div>
          <span class="f-count">{{ num(f.count) }}</span>
          <span class="f-rate">{{ funnelMax > 1 ? Math.round((f.count / funnelMax) * 100) : 100 }}%</span>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dash { display: flex; flex-direction: column; gap: 16px; }
.dash-head { display: flex; align-items: center; justify-content: space-between; }
.dash-head h2 { font-size: 18px; margin: 0; }
.refresh { padding: 6px 16px; border-radius: var(--radius, 6px); background: var(--primary, #3370ff); color: #fff; border: none; cursor: pointer; }
.refresh:disabled { opacity: 0.6; cursor: wait; }
.err { color: #d54941; background: #fdecec; padding: 10px 14px; border-radius: var(--radius, 6px); }

.cards { display: grid; grid-template-columns: repeat(6, 1fr); gap: 12px; }
.stat { background: var(--card, #fff); border: 1px solid var(--border, #e5e6eb); border-radius: var(--radius, 8px); padding: 16px; display: flex; flex-direction: column; gap: 6px; }
.stat .lab { color: var(--text-2, #86909c); font-size: 13px; }
.stat .num { font-size: 24px; font-weight: 700; line-height: 1.2; }
.stat.money .num { color: var(--primary, #3370ff); }
.stat .sub { color: var(--text-3, #c9cdd4); font-size: 12px; font-style: normal; }

.card { background: var(--card, #fff); border: 1px solid var(--border, #e5e6eb); border-radius: var(--radius, 8px); padding: 18px; }
.card h3 { font-size: 15px; margin: 0 0 14px; }
.grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }

.legend { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--text-2, #86909c); margin-bottom: 8px; }
.dot { width: 8px; height: 8px; border-radius: 50%; display: inline-block; }
.d-o { background: #3370ff; }
.d-g { background: #16b364; margin-left: 12px; }
.chart-wrap { overflow: hidden; }
.chart { width: 100%; height: auto; }
.chart .grid { stroke: #f0f1f3; stroke-width: 1; }
.chart .line { fill: none; stroke-width: 2; }
.chart .line-order { stroke: #3370ff; }
.chart .line-gmv { stroke: #16b364; }
.chart .tick { fill: #86909c; font-size: 11px; }

.heat { width: 100%; border-collapse: collapse; font-size: 13px; }
.heat th { text-align: left; color: var(--text-2, #86909c); font-weight: 500; padding: 6px 4px; border-bottom: 1px solid var(--border, #e5e6eb); }
.heat td { padding: 7px 4px; border-bottom: 1px dashed var(--border, #e5e6eb); }
.heat .idx { color: var(--text-3, #c9cdd4); }
.heat .r { text-align: right; }
.bar { background: var(--primary-weak, #eaf1ff); border-radius: 4px; height: 10px; }
.bar i { display: block; height: 100%; border-radius: 4px; background: var(--primary, #3370ff); }

.funnel { display: flex; flex-direction: column; gap: 10px; }
.f-row { display: flex; align-items: center; gap: 12px; }
.f-name { width: 48px; font-size: 13px; color: var(--text-2, #86909c); }
.f-track { flex: 1; background: #f0f1f3; border-radius: 5px; height: 18px; }
.f-track i { display: block; height: 100%; border-radius: 5px; }
.f-order { background: #3370ff; }
.f-paid { background: #23b899; }
.f-accepted { background: #ff9f0a; }
.f-finished { background: #16b364; }
.f-count { width: 60px; text-align: right; font-weight: 600; font-size: 13px; }
.f-rate { width: 44px; text-align: right; color: var(--text-2, #86909c); font-size: 12px; }

@media (max-width: 1100px) {
  .cards { grid-template-columns: repeat(3, 1fr); }
  .grid2 { grid-template-columns: 1fr; }
}
</style>
