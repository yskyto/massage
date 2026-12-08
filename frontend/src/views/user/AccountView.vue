<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  getMe,
  realAuth,
  listAddresses,
  addAddress,
  updateAddress,
  deleteAddress,
  type UserInfo,
  type Address,
  type AddressPayload
} from '@/api/user'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

const me = ref<UserInfo | null>(null)
const addresses = ref<Address[]>([])
const error = ref('')
const okMsg = ref('')

// 实名认证表单
const realName = ref('')
const idCard = ref('')

// 地址表单（编辑时复用）
const editingId = ref<number | null>(null)
const formVisible = ref(false)
const form = ref<AddressPayload>({
  cityCode: '110100',
  addressDetail: '',
  contactName: '',
  contactPhone: '',
  longitude: undefined,
  latitude: undefined,
  isDefault: 0
})

const isLoggedIn = () => !!app.token

async function loadAll() {
  if (!isLoggedIn()) return
  error.value = ''
  okMsg.value = ''
  try {
    me.value = await getMe()
  } catch (e) {
    error.value = (e as Error).message
  }
  await loadAddresses()
}

async function loadAddresses() {
  try {
    addresses.value = await listAddresses()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function submitRealAuth() {
  if (!realName.value || !idCard.value) {
    error.value = '请填写姓名与身份证号'
    return
  }
  error.value = ''
  try {
    me.value = await realAuth(realName.value, idCard.value)
    realName.value = ''
    idCard.value = ''
    okMsg.value = '实名认证成功'
  } catch (e) {
    error.value = (e as Error).message
  }
}

function openAdd() {
  editingId.value = null
  form.value = {
    cityCode: '110100',
    addressDetail: '',
    contactName: '',
    contactPhone: '',
    isDefault: 0
  }
  formVisible.value = true
}

function openEdit(a: Address) {
  editingId.value = a.id
  form.value = {
    cityCode: a.cityCode,
    addressDetail: a.addressDetail,
    longitude: a.longitude,
    latitude: a.latitude,
    contactName: a.contactName,
    contactPhone: a.contactPhone,
    isDefault: a.isDefault
  }
  formVisible.value = true
}

async function submitAddress() {
  if (!form.value.addressDetail || !form.value.contactName || !form.value.contactPhone) {
    error.value = '请填写完整地址信息'
    return
  }
  error.value = ''
  try {
    if (editingId.value != null) {
      await updateAddress(editingId.value, form.value)
    } else {
      await addAddress(form.value)
    }
    formVisible.value = false
    okMsg.value = editingId.value != null ? '地址已更新' : '地址已新增'
    await loadAddresses()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function setDefault(a: Address) {
  try {
    await updateAddress(a.id, {
      cityCode: a.cityCode,
      addressDetail: a.addressDetail,
      longitude: a.longitude,
      latitude: a.latitude,
      contactName: a.contactName,
      contactPhone: a.contactPhone,
      isDefault: 1
    })
    await loadAddresses()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function removeAddress(a: Address) {
  try {
    await deleteAddress(a.id)
    await loadAddresses()
  } catch (e) {
    error.value = (e as Error).message
  }
}

onMounted(loadAll)
</script>

<template>
  <div>
    <template v-if="!isLoggedIn()">
      <section class="card">
        <h2>未登录</h2>
        <p class="muted">用户中心需要登录态（实名认证、地址管理均为受保护接口）。</p>
        <router-link to="/user/login" class="btn primary inline">去登录 / 注册</router-link>
      </section>
    </template>

    <template v-else>
      <p v-if="error" class="banner error">{{ error }}</p>
      <p v-if="okMsg" class="banner ok">{{ okMsg }}</p>

      <section class="card" v-if="me">
        <h2>当前用户</h2>
        <div class="kv">
          <div class="kv-row"><span class="k">用户 ID</span><span>{{ me.id }}</span></div>
          <div class="kv-row"><span class="k">手机号</span><span>{{ me.phone }}</span></div>
          <div class="kv-row"><span class="k">昵称</span><span>{{ me.nickname }}</span></div>
          <div class="kv-row">
            <span class="k">实名状态</span>
            <span :class="me.realNameStatus === 1 ? 'tag ok' : 'tag'">
              {{ me.realNameStatus === 1 ? '已实名' : '未实名' }}
            </span>
          </div>
        </div>
      </section>

      <section class="card">
        <h2>实名认证</h2>
        <p class="muted">开发期 mock：提交后直接通过（正式版对接第三方人脸/实名核验）。</p>
        <div class="form-grid">
          <input v-model="realName" placeholder="真实姓名" />
          <input v-model="idCard" placeholder="身份证号" />
          <button class="btn primary" @click="submitRealAuth">提交实名</button>
        </div>
      </section>

      <section class="card menu-card">
        <router-link to="/orders" class="menu-row">
          <span>我的订单</span>
          <span class="arrow">›</span>
        </router-link>
        <router-link to="/user/coupons/center" class="menu-row">
          <span>领券中心</span>
          <span class="arrow">›</span>
        </router-link>
        <router-link to="/user/coupons" class="menu-row">
          <span>我的优惠券</span>
          <span class="arrow">›</span>
        </router-link>
      </section>

      <section class="card">
        <div class="head-row">
          <h2>上门地址</h2>
          <button class="btn" @click="openAdd">+ 新增地址</button>
        </div>

        <div v-if="formVisible" class="addr-form">
          <div class="form-grid">
            <input v-model="form.cityCode" placeholder="城市编码，如 110100" />
            <input v-model="form.addressDetail" placeholder="详细上门地址" class="wide" />
            <input v-model="form.contactName" placeholder="联系人" />
            <input v-model="form.contactPhone" placeholder="联系电话" />
            <input v-model.number="form.longitude" placeholder="经度（选填）" />
            <input v-model.number="form.latitude" placeholder="纬度（选填）" />
            <label class="check">
              <input
                type="checkbox"
                :checked="form.isDefault === 1"
                @change="form.isDefault = ($event.target as HTMLInputElement).checked ? 1 : 0"
              />
              设为默认地址
            </label>
          </div>
          <div class="form-actions">
            <button class="btn primary" @click="submitAddress">{{ editingId != null ? '保存修改' : '新增' }}</button>
            <button class="btn" @click="formVisible = false">取消</button>
          </div>
        </div>

        <div v-if="addresses.length === 0" class="empty">暂无地址，点击右上角新增。</div>
        <div v-else class="addr-list">
          <div v-for="a in addresses" :key="a.id" class="addr-item">
            <div class="addr-main">
              <div class="addr-line">
                <strong>{{ a.contactName }}</strong>
                <span class="muted">{{ a.contactPhone }}</span>
                <span v-if="a.isDefault === 1" class="tag ok">默认</span>
              </div>
              <div class="muted">{{ a.cityCode }} · {{ a.addressDetail }}</div>
            </div>
            <div class="addr-ops">
              <button class="btn tiny" v-if="a.isDefault !== 1" @click="setDefault(a)">设为默认</button>
              <button class="btn tiny" @click="openEdit(a)">编辑</button>
              <button class="btn tiny danger" @click="removeAddress(a)">删除</button>
            </div>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.menu-card { padding: 0; }
.menu-row { display: flex; align-items: center; justify-content: space-between; padding: 14px 16px; color: inherit; text-decoration: none; font-size: 15px; font-weight: 500; }
.menu-row .arrow { color: #aab; font-size: 20px; }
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
}

.banner {
  border-radius: 6px;
  padding: 10px 14px;
  font-size: 14px;
  margin-bottom: 12px;
}

.banner.error {
  background: var(--danger-weak);
  color: var(--danger);
}

.banner.ok {
  background: var(--primary-weak);
  color: var(--primary);
}

.kv {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.kv-row {
  display: flex;
  gap: 12px;
  font-size: 14px;
}

.k {
  width: 90px;
  color: var(--text-2);
}

.tag {
  display: inline-block;
  font-size: 12px;
  border: 1px solid var(--border);
  border-radius: 999px;
  padding: 1px 8px;
  color: var(--text-2);
}

.tag.ok {
  color: var(--ok);
  border-color: var(--ok);
  background: var(--primary-weak);
}

.form-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 10px;
}

.form-grid input {
  flex: 1 1 180px;
  padding: 9px 12px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 14px;
  outline: none;
}

.form-grid input.wide {
  flex-basis: 100%;
}

.form-grid input:focus {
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

.btn.inline {
  display: inline-block;
  margin-top: 12px;
  text-decoration: none;
}

.btn.tiny {
  padding: 4px 10px;
  font-size: 13px;
}

.btn.danger {
  color: var(--danger);
  border-color: var(--danger);
}

.head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.head-row h2 {
  margin-bottom: 0;
}

.addr-form {
  border-top: 1px solid var(--border);
  margin-top: 14px;
  padding-top: 14px;
}

.check {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--text-2);
}

.form-actions {
  display: flex;
  gap: 10px;
  margin-top: 10px;
}

.empty {
  color: var(--text-3);
  font-size: 13px;
  padding: 20px 0;
}

.addr-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 12px;
}

.addr-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 12px 14px;
}

.addr-line {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.addr-ops {
  display: flex;
  gap: 6px;
}
</style>
