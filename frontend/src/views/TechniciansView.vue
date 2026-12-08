<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchCities, fetchHome, fetchTechnicians, type CityItem, type TechnicianBrief } from '@/api/client'

const route = useRoute()
const router = useRouter()

const list = ref<TechnicianBrief[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const loadingMore = ref(false)
const error = ref('')

const cities = ref<CityItem[]>([])
const cityCode = ref<string | undefined>(undefined)
const keyword = ref('')
const skillTag = ref('')
const sort = ref('recommend')

// 技能标签筛选项：复用首页服务分类（分类名即擅长项目维度）
const tagOptions = ref<string[]>([])

const statusText = (s?: number) =>
  s === 1 ? '空闲可约' : s === 2 ? '服务中' : s === 0 ? '离线' : '—'

async function loadCities() {
  try {
    cities.value = await fetchCities()
    const saved = localStorage.getItem('c_city_code')
    if (saved && cities.value.some((c) => c.cityCode === saved)) {
      cityCode.value = saved
    }
  } catch {
    /* 忽略 */
  }
}

async function loadTagOptions() {
  try {
    const home = await fetchHome(cityCode.value)
    tagOptions.value = (home.categories ?? []).map((c) => c.name)
  } catch {
    /* 忽略 */
  }
}

async function load(reset = false) {
  if (reset) {
    page.value = 1
    list.value = []
  }
  loading.value = reset
  loadingMore.value = !reset
  error.value = ''
  try {
    const res = await fetchTechnicians({
      cityCode: cityCode.value,
      skillTag: skillTag.value || undefined,
      sort: sort.value,
      page: page.value,
      size: size.value
    })
    total.value = res.total
    list.value = reset ? res.records : [...list.value, ...res.records]
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function reload() {
  loadCities().then(() => load(true))
}

function selectTag(tag: string) {
  skillTag.value = skillTag.value === tag ? '' : tag
  load(true)
}

function changeSort() {
  load(true)
}

function loadMore() {
  if (loadingMore.value || loading.value || list.value.length >= total.value) return
  page.value += 1
  load()
}

function goDetail(t: TechnicianBrief) {
  router.push(`/technicians/${t.id}`)
}

function toast(msg: string) {
  const el = document.createElement('div')
  el.className = 'c-toast'
  el.textContent = msg
  document.body.appendChild(el)
  setTimeout(() => el.remove(), 1600)
}

// 首页搜索词 / 分类点击跳转带参数
watch(
  () => route.query,
  (q) => {
    if (typeof q.keyword === 'string') keyword.value = q.keyword
    if (typeof q.skillTag === 'string' && q.skillTag) skillTag.value = q.skillTag
  },
  { immediate: true }
)

onMounted(() => {
  reload()
  loadTagOptions()
})
</script>

<template>
  <div class="c-page">
    <header class="topbar">
      <div class="back" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M15 18l-6-6 6-6"/></svg>
      </div>
      <div class="search">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
        <input v-model="keyword" placeholder="搜索技师昵称/姓名" @keyup.enter="load(true)" />
      </div>
      <div class="bar-btn" @click="load(true)">搜索</div>
    </header>

    <div class="filters">
      <select v-model="cityCode" class="f-city" @change="load(true)">
        <option v-for="c in cities" :key="c.cityCode" :value="c.cityCode">{{ c.cityName }}</option>
      </select>
      <select v-model="sort" class="f-sort" @change="changeSort">
        <option value="recommend">推荐排序</option>
        <option value="rating">评分优先</option>
      </select>
    </div>

    <div v-if="tagOptions.length" class="tags">
      <span :class="['tag', skillTag === '' ? 'on' : '']" @click="selectTag('')">全部</span>
      <span v-for="t in tagOptions" :key="t" :class="['tag', skillTag === t ? 'on' : '']" @click="selectTag(t)">
        {{ t }}
      </span>
    </div>

    <div class="body">
      <div v-if="error" class="err">{{ error }}</div>

      <div v-if="loading" class="tip">加载中…</div>

      <div v-else-if="!list.length" class="tip">暂无匹配技师，试试其他筛选</div>

      <template v-else>
        <div v-for="t in list" :key="t.id" class="row-card" @click="goDetail(t)">
          <div class="photo">
            <img v-if="t.avatar" :src="t.avatar" :alt="t.nickname" />
            <div v-else class="avatar">{{ (t.nickname || t.realName || '师').slice(0, 1) }}</div>
            <span :class="['state', t.onlineStatus === 1 ? 'free' : t.onlineStatus === 2 ? 'busy' : '']">
              {{ statusText(t.onlineStatus) }}
            </span>
          </div>
          <div class="info">
            <div class="r1">
              <span class="nm">{{ t.nickname || t.realName || '技师' }}</span>
              <span class="score">
                <svg viewBox="0 0 24 24" fill="currentColor"><path d="m12 2 3 6.5 7 .8-5.2 4.8 1.4 6.9-6.2-3.6-6.2 3.6 1.4-6.9L2 9.3l7-.8z"/></svg>
                {{ t.avgScore ?? '—' }}
              </span>
            </div>
            <div class="r2">
              <em v-for="tag in (t.skillTags || []).slice(0, 3)" :key="tag">{{ tag }}</em>
            </div>
            <div class="r3">
              <span class="credit">信用分 {{ t.creditScore ?? '—' }}</span>
              <span class="book">{{ statusText(t.onlineStatus) }}</span>
            </div>
          </div>
        </div>

        <div class="load-more">
          <span v-if="list.length < total" class="btn-more" @click="loadMore">
            {{ loadingMore ? '加载中…' : `加载更多（${list.length}/${total}）` }}
          </span>
          <span v-else class="no-more">已全部加载</span>
        </div>
      </template>
    </div>

    <nav class="tabbar">
      <div class="tab" @click="router.push('/')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1z"/></svg>
        首页
      </div>
      <div class="tab on">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M8 21c1-5 2-8 4-8s3 3 4 8"/><circle cx="12" cy="7" r="3"/><path d="M5 21h14"/></svg>
        技师
      </div>
      <div class="tab" @click="toast('订单中心（演示）')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M6 2h12l2 20H4z"/><path d="M9 8h6M9 12h6"/></svg>
        订单
      </div>
      <div class="tab" @click="toast('我的（演示）')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="12" cy="8" r="4"/><path d="M4 21c1-5 4-8 8-8s7 3 8 8"/></svg>
        我的
      </div>
    </nav>
  </div>
</template>

<style scoped>
.c-page {
  --brand: #0fa36b;
  --bg: #f4f7f6;
  max-width: 520px;
  margin: 0 auto;
  min-height: 100vh;
  background: var(--bg);
  color: #1b2a24;
  padding-bottom: 64px;
}
.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  background: linear-gradient(180deg, #0fa36b 0%, #12b877 100%);
  color: #fff;
}
.back {
  width: 24px;
  height: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.back svg {
  width: 20px;
  height: 20px;
}
.search {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 6px;
  background: rgba(255, 255, 255, 0.94);
  border-radius: 18px;
  padding: 6px 12px;
}
.search svg {
  width: 15px;
  height: 15px;
  color: #8aa09a;
}
.search input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
}
.bar-btn {
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  padding: 0 2px;
}
.filters {
  display: flex;
  gap: 8px;
  padding: 10px 14px 0;
}
.filters select {
  flex: 1;
  border: 1px solid #dde8e3;
  border-radius: 8px;
  background: #fff;
  padding: 7px 10px;
  font-size: 13px;
  color: #33443d;
  outline: none;
}
.tags {
  display: flex;
  gap: 7px;
  padding: 10px 14px 4px;
  overflow-x: auto;
  scrollbar-width: none;
}
.tags::-webkit-scrollbar {
  display: none;
}
.tag {
  flex-shrink: 0;
  font-size: 12px;
  color: #5d7269;
  background: #fff;
  border: 1px solid #dde8e3;
  border-radius: 14px;
  padding: 4px 12px;
  cursor: pointer;
}
.tag.on {
  color: #fff;
  background: var(--brand);
  border-color: var(--brand);
  font-weight: 600;
}
.body {
  padding: 10px 12px;
}
.row-card {
  display: flex;
  gap: 10px;
  background: #fff;
  border-radius: 12px;
  padding: 10px;
  margin-bottom: 10px;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(27, 42, 36, 0.05);
}
.photo {
  position: relative;
  width: 96px;
  height: 96px;
  flex-shrink: 0;
  border-radius: 12px;
  overflow: hidden;
}
.photo img,
.avatar {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.avatar {
  background: linear-gradient(135deg, #cdeeda, #a9e0c6);
  color: var(--brand);
  font-size: 26px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.state {
  position: absolute;
  top: 5px;
  left: 5px;
  font-size: 9px;
  padding: 1px 6px;
  border-radius: 8px;
  color: #fff;
  background: rgba(0, 0, 0, 0.45);
}
.state.free {
  background: var(--brand);
}
.state.busy {
  background: #e8a23d;
}
.info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.r1 {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.nm {
  font-size: 15px;
  font-weight: 600;
}
.score {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  font-weight: 600;
  color: #e8a23d;
}
.score svg {
  width: 13px;
  height: 13px;
}
.r2 {
  display: flex;
  gap: 5px;
  margin-top: 5px;
  flex-wrap: wrap;
}
.r2 em {
  font-style: normal;
  font-size: 10px;
  color: var(--brand);
  background: #e9f9f1;
  padding: 2px 7px;
  border-radius: 8px;
}
.r3 {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
  font-size: 11px;
  color: #8aa09a;
}
.book {
  color: var(--brand);
  font-weight: 600;
}
.tip {
  text-align: center;
  color: #8aa09a;
  font-size: 13px;
  padding: 30px 0;
}
.err {
  color: #e85b3d;
  font-size: 13px;
  background: #fff;
  border-radius: 10px;
  padding: 12px;
  margin-bottom: 10px;
}
.load-more {
  text-align: center;
  padding: 12px 0 4px;
}
.btn-more {
  font-size: 13px;
  color: var(--brand);
  font-weight: 600;
  cursor: pointer;
}
.no-more {
  font-size: 12px;
  color: #9db0a8;
}
.tabbar {
  position: fixed;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 520px;
  display: flex;
  background: #fff;
  border-top: 1px solid #e8efeb;
  padding: 6px 0 calc(6px + env(safe-area-inset-bottom));
  z-index: 30;
}
.tab {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  color: #9db0a8;
  cursor: pointer;
}
.tab.on {
  color: var(--brand);
  font-weight: 600;
}
.tab svg {
  width: 21px;
  height: 21px;
}
</style>
