<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { dataScopeName } from '@/constants/dicts'

const app = useAppStore()
const router = useRouter()

// 同步恢复登录态（守卫已保证未登录必被重定向，进入此处必然有 token）
app.restore()

/** 分组展开状态：默认全部展开 */
const openGroups = ref<string[]>(['系统管理', '运营配置'])

function toggleGroup(label: string) {
  const i = openGroups.value.indexOf(label)
  if (i >= 0) {
    openGroups.value.splice(i, 1)
  } else {
    openGroups.value.push(label)
  }
}

interface MenuLeaf {
  kind: 'leaf'
  label: string
  path: string
  perm: string
}

interface MenuGroup {
  kind: 'group'
  label: string
  children: MenuLeaf[]
}

type MenuItem = MenuLeaf | MenuGroup

/** 侧栏菜单：按角色权限点（permCodes，含菜单 code）过滤；权限相关收进「系统管理」分组 */
const menus = computed<MenuItem[]>(() => {
  const perms = app.adminInfo?.permCodes ?? []
  const has = (p: string) => perms.includes(p)
  const flatAll: MenuLeaf[] = [
    { kind: 'leaf', path: '/admin/home', label: '工作台', perm: 'dashboard' },
    { kind: 'leaf', path: '/admin/users', label: '用户管理', perm: 'user' },
    { kind: 'leaf', path: '/admin/techs', label: '技师管理', perm: 'technician' },
    { kind: 'leaf', path: '/admin/stores', label: '门店管理', perm: 'store:list' },
    { kind: 'leaf', path: '/admin/orders', label: '订单管理', perm: 'order' },
    { kind: 'leaf', path: '/admin/refunds', label: '退款审核', perm: 'refund:list' },
    { kind: 'leaf', path: '/admin/finance', label: '财务结算', perm: 'finance' },
    { kind: 'leaf', path: '/admin/ai', label: 'AI 客服管理', perm: 'ai' }
  ]
  const flat = flatAll.filter((m) => has(m.perm))

  // 运营配置（含 Banner / 秒杀 / 服务配置子项）
  const opsAll: MenuLeaf[] = [
    { kind: 'leaf', path: '/admin/ops/banners', label: 'Banner 管理', perm: 'banner:list' },
    { kind: 'leaf', path: '/admin/ops/seckills', label: '限时秒杀', perm: 'seckill:list' },
    { kind: 'leaf', path: '/admin/ops/coupons', label: '优惠券管理', perm: 'coupon:list' },
    { kind: 'leaf', path: '/admin/ops/service', label: '服务配置', perm: 'service:category:list' }
  ]
  const opsChildren = opsAll.filter((m) => has(m.perm))

  const sysAll: MenuLeaf[] = [
    { kind: 'leaf', path: '/admin/orgs', label: '组织架构', perm: 'org' },
    { kind: 'leaf', path: '/admin/permissions', label: '权限管理', perm: 'perm' },
    { kind: 'leaf', path: '/admin/accounts', label: '账号管理', perm: 'account' },
    { kind: 'leaf', path: '/admin/rbac', label: '角色权限', perm: 'role' }
  ]
  const sysChildren = sysAll.filter((m) => has(m.perm))

  const result: MenuItem[] = [...flat]
  if (opsChildren.length) {
    result.push({ kind: 'group', label: '运营配置', children: opsChildren })
  }
  if (sysChildren.length) {
    result.push({ kind: 'group', label: '系统管理', children: sysChildren })
  }
  return result
})

const scopeName = computed(() => {
  const s = app.adminInfo?.dataScope
  return s === undefined ? '' : dataScopeName(s)
})

function logout() {
  app.clearToken()
  router.push('/admin/login')
}
</script>

<template>
  <div class="shell">
    <aside class="sidebar">
      <div class="brand">服务管理平台</div>
      <nav class="menu">
        <template v-for="m in menus" :key="m.label">
          <template v-if="m.kind === 'group'">
            <div class="menu-group">
              <div class="menu-group-title" @click="toggleGroup(m.label)">
                <span>{{ m.label }}</span>
                <span class="arrow">{{ openGroups.includes(m.label) ? '▾' : '▸' }}</span>
              </div>
              <div v-show="openGroups.includes(m.label)" class="menu-group-body">
                <router-link
                  v-for="c in m.children"
                  :key="c.path"
                  :to="c.path"
                  class="menu-item sub"
                >
                  {{ c.label }}
                </router-link>
              </div>
            </div>
          </template>
          <router-link v-else :key="m.path" :to="m.path" class="menu-item">
            {{ m.label }}
          </router-link>
        </template>
      </nav>
    </aside>

    <div class="main-col">
      <header class="topbar">
        <span class="page-title">{{ router.currentRoute.value.meta.title }}</span>
        <div class="right">
          <span class="who">
            {{ app.adminInfo?.username }}
            <template v-if="scopeName">（{{ scopeName }}）</template>
          </span>
          <button class="btn" @click="logout">退出</button>
        </div>
      </header>
      <main class="main">
        <router-view />
      </main>
    </div>
  </div>
</template>

<style scoped>
.menu-group {
  margin-top: 4px;
}
.menu-group-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 12px;
  border-radius: 6px;
  color: var(--sidebar-text);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  user-select: none;
}
.menu-group-title:hover {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}
.menu-group-title .arrow {
  font-size: 11px;
  opacity: 0.75;
}
.menu-group-body {
  margin-top: 2px;
}
.menu-item.sub {
  padding-left: 28px;
  font-size: 13px;
}
</style>

<!-- 布局样式已统一置于 App.vue 全局（入口常驻加载），此处不再重复 -->
