import { defineStore } from 'pinia'
import { login as loginApi, register as registerApi, logout as logoutApi } from '@/api'
import { clearAuthCache, notifySessionChange } from '@/utils/authSession'

/**
 * 从 sessionStorage 安全读取用户信息
 * 使用 sessionStorage 替代 localStorage，标签页关闭即清除，降低 XSS 泄露风险
 */
function safeReadUser() {
  try {
    const raw = sessionStorage.getItem('sms_user')
    return raw ? JSON.parse(raw) : null
  } catch {
    // 数据被篡改时清除，防止白屏
    sessionStorage.removeItem('sms_user')
    return null
  }
}

/**
 * 仅存储最小必要信息到 sessionStorage（排除敏感字段如 realName、studentNo）
 */
function safeWriteUser(user) {
  if (!user) {
    sessionStorage.removeItem('sms_user')
    return
  }
  // 仅保留展示所需的非敏感字段
  const minimal = {
    id: user.id,
    username: user.username,
    role: user.role
  }
  sessionStorage.setItem('sms_user', JSON.stringify(minimal))
}

export const useUserStore = defineStore('user', {
  state: () => ({
    user: safeReadUser()
  }),
  getters: {
    role: (s) => (s.user ? s.user.role : ''),
    // 敏感信息（realName）不再从本地存储获取，需通过 API 获取
    realName: (s) => (s.user ? s.user.realName : ''),
    isLoggedIn: (s) => !!s.user
  },
  actions: {
    /** 导航守卫验证通过后回写身份：会话有效但本地 store 为空时（新标签页、刷新）补齐菜单与用户名。 */
    hydrate(user) {
      if (!user) return
      safeWriteUser(user)
      this.user = safeReadUser()
    },
    clearSession() {
      this.user = null
      sessionStorage.removeItem('sms_user')
      clearAuthCache()
    },
    async login(payload) {
      const data = await loginApi(payload)
      clearAuthCache()
      this.user = data.user
      safeWriteUser(data.user)
      notifySessionChange(data.user.id)
      return data
    },
    async register(payload) {
      const data = await registerApi(payload)
      clearAuthCache()
      this.user = data.user
      safeWriteUser(data.user)
      notifySessionChange(data.user.id)
      return data
    },
    async logout() {
      // Cookie 只有服务端可以清除；失败时保留登录状态，避免显示已经退出的假象。
      await logoutApi()
      this.clearSession()
      notifySessionChange()
    }
  }
})
