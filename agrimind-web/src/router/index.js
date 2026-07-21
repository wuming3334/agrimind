import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/Login.vue'),
    meta: { guest: true, title: '用户登录' }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/Register.vue'),
    meta: { guest: true, title: '注册账号' }
  },
  {
    path: '/',
    component: () => import('@/views/Layout.vue'),
    redirect: '/home/dashboard',
    children: [
      // ===== 工作台 =====
      {
        path: 'home',
        redirect: '/home/dashboard',
        meta: { auth: true, title: '工作台', icon: 'sprout', group: '工作台' }
      },
      {
        path: 'home/dashboard',
        name: 'dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { auth: true, title: '今日长势', parent: 'home' }
      },
      // ===== 农场管理 =====
      {
        path: 'farm',
        redirect: '/farm/list',
        meta: { auth: true, title: '农场管理', icon: 'wheat', group: '农场管理' }
      },
      {
        path: 'farm/list',
        name: 'farm-list',
        component: () => import('@/views/farm/FarmList.vue'),
        meta: { auth: true, title: '我的农场', parent: 'farm' }
      },
      {
        path: 'farm/detail/:id',
        name: 'farm-detail',
        component: () => import('@/views/farm/FarmDetail.vue'),
        meta: { auth: true, title: '农场详情', parent: 'farm' }
      },
      {
        path: 'farm/records',
        name: 'record-list',
        component: () => import('@/views/farm/RecordList.vue'),
        meta: { auth: true, title: '种植记录', parent: 'farm' }
      },
      {
        path: 'farm/records/new',
        name: 'record-new',
        component: () => import('@/views/farm/RecordForm.vue'),
        meta: { auth: true, title: '新增种植记录', parent: 'farm' }
      },
      {
        path: 'farm/records/:id/edit',
        name: 'record-edit',
        component: () => import('@/views/farm/RecordForm.vue'),
        meta: { auth: true, title: '编辑种植记录', parent: 'farm' }
      },
      // ===== 智能助手 =====
      {
        path: 'ai',
        redirect: '/ai/chat',
        meta: { auth: true, title: '智能助手', icon: 'message-circle', group: '智能助手' }
      },
      {
        path: 'ai/chat',
        name: 'chat',
        component: () => import('@/views/chat/Chat.vue'),
        meta: { auth: true, title: 'AI 农事问答', parent: 'ai' }
      },
      {
        path: 'ai/statistics',
        name: 'statistics',
        component: () => import('@/views/statistics/Statistics.vue'),
        meta: { auth: true, title: '数据看板', parent: 'ai' }
      },
      // ===== 账户中心 =====
      {
        path: 'account',
        redirect: '/account/profile',
        meta: { auth: true, title: '账户中心', icon: 'user', group: '账户中心' }
      },
      {
        path: 'account/profile',
        name: 'profile',
        component: () => import('@/views/profile/Profile.vue'),
        meta: { auth: true, title: '个人中心', parent: 'account' }
      },
      // ===== 管理后台(仅超管) =====
      {
        path: 'admin',
        name: 'admin-panel',
        component: () => import('@/views/admin/AdminPanel.vue'),
        meta: { auth: true, requireAdmin: true, title: '管理后台', icon: 'shield-check', group: '管理后台' }
      },
      // ===== 旧路径兼容重定向 =====
      { path: 'dashboard',           redirect: '/home/dashboard' },
      { path: 'farms',                redirect: '/farm/list' },
      { path: 'farms/:id',            redirect: to => `/farm/detail/${to.params.id}` },
      { path: 'records',              redirect: '/farm/records' },
      { path: 'records/new',          redirect: '/farm/records/new' },
      { path: 'records/:id/edit',     redirect: to => `/farm/records/${to.params.id}/edit` },
      { path: 'chat',                 redirect: '/ai/chat' },
      { path: 'statistics',           redirect: '/ai/statistics' },
      { path: 'profile',              redirect: '/account/profile' }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/home/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  }
})

router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} · AI智慧农业家庭助手` : 'AI智慧农业家庭助手'
  const userStore = useUserStore()

  // 进入受保护页面前主动检查 token 是否已过期(本地 exp 判断)
  if (userStore.token && userStore.isTokenExpired) {
    userStore.logout()
    if (to.meta.auth) {
      next({ name: 'login', query: { redirect: to.fullPath, expired: '1' } })
      return
    }
  }

  if (to.meta.auth && !userStore.isLoggedIn) {
    next({ name: 'login', query: { redirect: to.fullPath } })
  } else if (to.meta.requireAdmin && !userStore.isAdmin) {
    // 非 admin 用户访问管理后台,拒绝并跳转首页
    next({ name: 'dashboard' })
  } else if (to.meta.requireSuperAdmin && !userStore.isSuperAdmin) {
    // 非超管访问超管专属页,拒绝并跳转首页
    next({ name: 'dashboard' })
  } else if (to.meta.guest && userStore.isLoggedIn) {
    next({ name: 'dashboard' })
  } else {
    next()
  }
})

export default router
