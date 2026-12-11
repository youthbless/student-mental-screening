import { createRouter, createWebHistory } from 'vue-router'
import { getMe, getConsent } from '@/api'
import { getCachedUser, setCachedUser, clearAuthCache, setLoginRedirect } from '@/utils/authSession'
import { useUserStore } from '@/store/user'

const routes = [
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue') },
  { path: '/register', name: 'register', component: () => import('@/views/Register.vue') },
  {
    path: '/student',
    component: () => import('@/layout/StudentLayout.vue'),
    meta: { roles: ['STUDENT'] },
    redirect: '/student/tasks',
    children: [
      { path: 'consent', name: 'consent', meta: { allowBeforeConsent: true }, component: () => import('@/views/student/Consent.vue') },
      { path: 'scale', redirect: '/student/tasks' },
      { path: 'tasks', name: 'student-tasks', component: () => import('@/views/student/Tasks.vue') },
      { path: 'tasks/:taskId/scale', name: 'scale', component: () => import('@/views/student/Scale.vue') },
      { path: 'report', name: 'report', component: () => import('@/views/student/Report.vue') },
      { path: 'chat', name: 'chat', component: () => import('@/views/student/Chat.vue') },
      { path: 'knowledge', name: 'student-knowledge', meta: { allowBeforeConsent: true }, component: () => import('@/views/student/Knowledge.vue') },
      { path: 'crisis', name: 'crisis', meta: { allowBeforeConsent: true }, component: () => import('@/views/student/Crisis.vue') }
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
      { path: 'knowledge', name: 'admin-knowledge', meta: { roles: ['ADMIN'] }, component: () => import('@/views/admin/Knowledge.vue') },
      { path: 'resources', name: 'admin-resources', meta: { roles: ['ADMIN'] }, component: () => import('@/views/admin/Resources.vue') },
      { path: 'audit-logs', name: 'admin-audit-logs', meta: { roles: ['ADMIN'] }, component: () => import('@/views/admin/AuditLogs.vue') }
    ]
  },
  {
    // 教师处置页在 views/teacher。管理员页留在 views/admin（ADR-011）。
    path: '/teacher',
    component: () => import('@/layout/AdminLayout.vue'),
    meta: { roles: ['COUNSELOR'] },
    redirect: '/teacher/classes',
    children: [
      { path: 'classes', name: 'teacher-classes', component: () => import('@/views/teacher/Classes.vue') },
      { path: 'tasks', name: 'teacher-tasks', component: () => import('@/views/teacher/Tasks.vue') },
      { path: 'dashboard', name: 'teacher-dashboard', component: () => import('@/views/teacher/Dashboard.vue') },
      { path: 'statistics', name: 'teacher-statistics', component: () => import('@/views/teacher/TaskStatistics.vue') },
      { path: 'risks', name: 'teacher-risks', component: () => import('@/views/teacher/RiskList.vue') }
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

// 401 时由 authSession 统一清会话并跳转，注入跳转实现避免 request.js 反向依赖 router。
setLoginRedirect(() => {
  useUserStore().clearSession()
  return router.replace('/login')
})

router.beforeEach(async (to) => {
  if (to.path === '/login' || to.path === '/register') {
    return true
  }

  // 验证登录状态
  try {
    if (getCachedUser() === null) {
      const me = await getMe()
      setCachedUser(me)
      // 新标签页或刷新后 store 为空：回写守卫验证到的身份，避免菜单与用户名空白。
      useUserStore().hydrate(me)
    }
    const user = getCachedUser()

    // 角色校验
    if (to.meta.roles && !to.meta.roles.includes(user.role)) {
      if (user.role === 'ADMIN') return '/admin/users'
      if (user.role === 'COUNSELOR') return '/teacher/classes'
      return '/student/tasks'
    }

    if (user.role === 'STUDENT' && !to.meta.allowBeforeConsent) {
      let consent
      try {
        consent = await getConsent()
      } catch (e) {
        // 登录失效由拦截器清理并跳转；仍保有已验证身份时说明只是同意状态暂时读不到，
        // 转到同意页重新读取，不把网络故障当成未登录，也不在未确认同意的情况下放行。
        return getCachedUser() ? '/student/consent' : '/login'
      }
      if (!consent.agreed) {
        return '/student/consent'
      }
    }

    return true
  } catch (e) {
    // 未登录或登录已过期
    clearAuthCache()
    return '/login'
  }
})

export default router
