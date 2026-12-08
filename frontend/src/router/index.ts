import { createRouter, createWebHistory } from 'vue-router'
import { useAppStore } from '@/stores/app'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      name: 'home',
      component: () => import('@/views/HomeView.vue'),
      meta: { title: '首页' }
    },
    {
      // C 端：技师列表（城市/技能标签/排序筛选）
      path: '/technicians',
      name: 'technicians',
      component: () => import('@/views/TechniciansView.vue'),
      meta: { title: '技师列表' }
    },
    {
      // C 端：技师详情
      path: '/technicians/:id',
      name: 'technician-detail',
      component: () => import('@/views/TechnicianDetailView.vue'),
      meta: { title: '技师详情' }
    },
    {
      // C 端：确认预约（下单）
      path: '/order/create',
      name: 'order-create',
      component: () => import('@/views/order/OrderCreateView.vue'),
      meta: { title: '确认预约' }
    },
    {
      // C 端：我的订单
      path: '/orders',
      name: 'order-list',
      component: () => import('@/views/order/OrderListView.vue'),
      meta: { title: '我的订单' }
    },
    {
      // C 端：订单详情
      path: '/orders/:id',
      name: 'order-detail',
      component: () => import('@/views/order/OrderDetailView.vue'),
      meta: { title: '订单详情' }
    },
    {
      // 用户端：登录 / 注册
      path: '/user/login',
      name: 'user-login',
      component: () => import('@/views/user/LoginView.vue'),
      meta: { title: '用户登录' }
    },
    {
      // 用户端：实名认证 + 地址管理
      path: '/user/account',
      name: 'user-account',
      component: () => import('@/views/user/AccountView.vue'),
      meta: { title: '用户中心' }
    },
    {
      // 智能客服（AI 客服 Agent：SSE 流式对话）
      path: '/chat',
      name: 'chat',
      component: () => import('@/views/ChatView.vue'),
      meta: { title: '智能客服' }
    },
    {
      // 领券中心（E1）
      path: '/user/coupons/center',
      name: 'coupon-center',
      component: () => import('@/views/user/CouponCenterView.vue'),
      meta: { title: '领券中心' }
    },
    {
      // 我的优惠券（E1）
      path: '/user/coupons',
      name: 'user-coupons',
      component: () => import('@/views/user/CouponsView.vue'),
      meta: { title: '我的优惠券' }
    },
    {
      // 技师端：登录 / 入驻申请（独立账号体系，不依赖 C 端用户）
      path: '/technician/login',
      name: 'technician-login',
      component: () => import('@/views/technician/LoginView.vue'),
      meta: { title: '技师登录' }
    },
    {
      // 技师端：入驻 → 审核 → 上线工作台（守卫：需技师 JWT）
      path: '/technician',
      name: 'technician-workbench',
      component: () => import('@/views/technician/WorkbenchView.vue'),
      meta: { title: '技师工作台', requiresTechAuth: true }
    },
    {
      // client BFF 聚合接口调试
      path: '/debug/client',
      name: 'debug-client',
      component: () => import('@/views/DebugClientView.vue'),
      meta: { title: '聚合接口调试' }
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: '404' }
    }
  ]
})

router.beforeEach((to) => {
  // 技师工作台守卫：无技师 JWT 跳登录页
  if (to.meta.requiresTechAuth) {
    const app = useAppStore()
    app.restoreTech()
    if (!app.techToken) {
      return { path: '/technician/login', query: { redirect: to.fullPath } }
    }
  }
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 上门服务管理平台` : '上门服务管理平台'
})

export default router
