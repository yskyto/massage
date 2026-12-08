import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      // 登录页独立布局：不套管理后台侧栏壳
      path: '/admin/login',
      name: 'admin-login',
      component: () => import('@/views/LoginView.vue'),
      meta: { title: '登录' }
    },
    {
      // 业务页统一挂管理后台布局（侧栏 + 顶栏）
      path: '/admin',
      component: () => import('@/views/AdminLayout.vue'),
      children: [
        { path: '', redirect: '/admin/home' },
        {
          path: 'home',
          name: 'admin-home',
          component: () => import('@/views/HomeView.vue'),
          meta: { title: '工作台' }
        },
        {
          path: 'users',
          name: 'admin-users',
          component: () => import('@/views/UsersView.vue'),
          meta: { title: '用户管理' }
        },
        {
          path: 'accounts',
          name: 'admin-accounts',
          component: () => import('@/views/AccountsView.vue'),
          meta: { title: '账号管理' }
        },
        {
          path: 'rbac',
          name: 'admin-rbac',
          component: () => import('@/views/RbacView.vue'),
          meta: { title: '权限配置' }
        },
        {
          path: 'techs',
          name: 'admin-techs',
          component: () => import('@/views/TechnicianView.vue'),
          meta: { title: '技师管理', module: '技师管理' }
        },
        {
          path: 'stores',
          name: 'admin-stores',
          component: () => import('@/views/StoreView.vue'),
          meta: { title: '门店管理', module: '门店管理' }
        },
        {
          path: 'orders',
          name: 'admin-orders',
          component: () => import('@/views/OrderView.vue'),
          meta: { title: '订单管理' }
        },
        {
          path: 'refunds',
          name: 'admin-refunds',
          component: () => import('@/views/RefundAuditView.vue'),
          meta: { title: '退款审核' }
        },
        {
          path: 'finance',
          name: 'admin-finance',
          component: () => import('@/views/FinanceView.vue'),
          meta: { title: '财务结算', module: '财务结算' }
        },
        {
          path: 'ai',
          name: 'admin-ai',
          component: () => import('@/views/AiAdminView.vue'),
          meta: { title: 'AI 客服管理', module: 'AI 客服管理' }
        },
        {
          path: 'ops',
          name: 'admin-ops',
          redirect: '/admin/ops/banners',
          meta: { title: '运营配置', module: '运营配置' }
        },
        {
          path: 'ops/banners',
          name: 'admin-ops-banners',
          component: () => import('@/views/BannerView.vue'),
          meta: { title: 'Banner 管理', module: '运营配置' }
        },
        {
          path: 'ops/seckills',
          name: 'admin-ops-seckills',
          component: () => import('@/views/SeckillView.vue'),
          meta: { title: '限时秒杀', module: '运营配置' }
        },
        {
          path: 'ops/coupons',
          name: 'admin-ops-coupons',
          component: () => import('@/views/CouponView.vue'),
          meta: { title: '优惠券管理', module: '运营配置' }
        },
        {
          path: 'ops/service',
          name: 'admin-ops-service',
          component: () => import('@/views/ServiceItemView.vue'),
          meta: { title: '服务配置', module: '运营配置' }
        },
        {
          path: 'orgs',
          name: 'admin-orgs',
          component: () => import('@/views/OrgView.vue'),
          meta: { title: '组织架构' }
        },
        {
          path: 'permissions',
          name: 'admin-permissions',
          component: () => import('@/views/PermissionView.vue'),
          meta: { title: '权限管理' }
        }
      ]
    },
    {
      path: '/',
      redirect: '/admin/home'
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      redirect: '/admin/home'
    }
  ]
})

/** 登录守卫：未登录访问业务页 → 登录页；已登录访问登录页 → 工作台 */
router.beforeEach((to) => {
  const token = localStorage.getItem('massage_admin_token')
  if (to.name !== 'admin-login' && !token) {
    return { name: 'admin-login' }
  }
  if (to.name === 'admin-login' && token) {
    return { name: 'admin-home' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 服务管理平台` : '服务管理平台'
})

export default router
