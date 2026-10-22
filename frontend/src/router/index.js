import { createRouter, createWebHistory } from 'vue-router'
import { getMe, getConsent } from '@/api'

const routes = [
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue') },
  { path: '/register', name: 'register', component: () => import('@/views/Register.vue') },
  {
    path: '/student',
    component: () => import('@/layout/StudentLayout.vue'),
    meta: { roles: ['STUDENT'] },
    redirect: '/student/tasks',
    children: [
      { path: 'consent', name: 'consent', component: () => import('@/views/student/Consent.vue') },
      { path: 'scale', redirect: '/student/tasks' },
      { path: 'tasks', name: 'student-tasks', component: () => import('@/views/student/Tasks.vue') },
      { path: 'tasks/:taskId/scale', name: 'scale', component: () => import('@/views/student/Scale.vue') },
      { path: 'report', name: 'report', component: () => import('@/views/student/Report.vue') },
      { path: 'chat', name: 'chat', component: () => import('@/views/student/Chat.vue') },
      { path: 'crisis', name: 'crisis', component: () => import('@/views/student/Crisis.vue') }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layout/AdminLayout.vue'),
    meta: { roles: ['ADMIN'] },
    redirect: '/admin/users',
    children: [
      { path: 'users', name: 'admin-users', meta: { roles: ['ADMIN'] }, component: () => import('@/views/admin/Users.vue') },
      { path: 'classes', name: 'admin-classes', meta: { roles: ['ADMIN'] }, component: () => import('@/views/admin/Classes.vue') },
      { path: 'knowledge', name: 'admin-knowledge', meta: { roles: ['ADMIN'] }, component: () => import('@/views/admin/Knowledge.vue') }
    ]
  },
  {
    path: '/teacher',
    component: () => import('@/layout/AdminLayout.vue'),
    meta: { roles: ['COUNSELOR'] },
    redirect: '/teacher/classes',
    children: [
      { path: 'classes', name: 'teacher-classes', component: () => import('@/views/teacher/Classes.vue') },
      { path: 'tasks', name: 'teacher-tasks', component: () => import('@/views/teacher/Tasks.vue') },
      { path: 'dashboard', name: 'teacher-dashboard', component: () => import('@/views/admin/Dashboard.vue') },
      { path: 'statistics', name: 'teacher-statistics', component: () => import('@/views/teacher/TaskStatistics.vue') },
      { path: 'risks', name: 'teacher-risks', component: () => import('@/views/admin/RiskList.vue') }
    ]
  },
  { path: '/admin/dashboard', redirect: '/teacher/dashboard' },
  { path: '/admin/risks', redirect: '/teacher/risks' },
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
      if (user.role === 'ADMIN') return '/admin/users'
      if (user.role === 'COUNSELOR') return '/teacher/classes'
      return '/student/tasks'
    }

    // 未签知情同意时仍允许管理同意和查看求助资源。
    if (user.role === 'STUDENT' && !['/student/consent', '/student/crisis'].includes(to.path)) {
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
