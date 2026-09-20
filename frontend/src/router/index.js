import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue') },
  {
    path: '/student',
    component: () => import('@/layout/StudentLayout.vue'),
    meta: { role: 'STUDENT' },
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
    meta: { role: 'ADMIN' },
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

router.beforeEach((to) => {
  const token = localStorage.getItem('sms_token')
  const user = JSON.parse(localStorage.getItem('sms_user') || 'null')

  if (to.path === '/login') {
    return true
  }
  if (!token) {
    return '/login'
  }
  if (to.meta.role && user && user.role !== to.meta.role) {
    return user.role === 'ADMIN' ? '/admin/dashboard' : '/student/scale'
  }
  return true
})

export default router
