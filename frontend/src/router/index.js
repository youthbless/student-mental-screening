import { createRouter, createWebHistory } from 'vue-router'
import { getMe, getConsent } from '@/api'

const routes = [
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue') },
  { path: '/register', name: 'register', component: () => import('@/views/Register.vue') },
  {
    path: '/student',
    component: () => import('@/layout/StudentLayout.vue'),
    meta: { roles: ['STUDENT'] },
    redirect: '/student/scale',
    children: [
      { path: 'consent', name: 'consent', component: () => import('@/views/student/Consent.vue') },
      { path: 'scale', name: 'scale', component: () => import('@/views/student/Scale.vue') },
      { path: 'report', name: 'report', component: () => import('@/views/student/Report.vue') },
      { path: 'chat', name: 'chat', component: () => import('@/views/student/Chat.vue') },
      { path: 'crisis', name: 'crisis', component: () => import('@/views/student/Crisis.vue') }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layout/AdminLayout.vue'),
    meta: { roles: ['ADMIN', 'COUNSELOR'] },
    redirect: '/admin/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('@/views/admin/Dashboard.vue') },
      { path: 'risks', name: 'risks', component: () => import('@/views/admin/RiskList.vue') }
    ]
  },
  { path: '/', redirect: '/login' },
  { path: '/:pathMatch(.*)*', redirect: '/login' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 身份验证缓存（避免每次导航都请求）
let authCache = null

/** 供登出时清除缓存，防止切换用户后权限泄露 */
export function clearAuthCache() {
  authCache = null
}

router.beforeEach(async (to) => {
  if (to.path === '/login' || to.path === '/register') {
    return true
  }

  // 验证登录状态
  try {
    if (authCache === null) {
      authCache = await getMe()
    }
    const user = authCache

    // 角色校验
    if (to.meta.roles && !to.meta.roles.includes(user.role)) {
      if (user.role === 'ADMIN' || user.role === 'COUNSELOR') {
        return '/admin/dashboard'
      }
      return '/student/scale'
    }

    // 学生未签知情同意书时，只允许访问 consent 页面
    if (user.role === 'STUDENT' && to.path !== '/student/consent') {
      const consent = await getConsent()
      if (!consent.agreed) {
        return '/student/consent'
      }
    }

    return true
  } catch (e) {
    // 未登录或登录已过期
    authCache = null
    return '/login'
  }
})

export default router
