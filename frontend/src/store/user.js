import { defineStore } from 'pinia'
import { login as loginApi } from '@/api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('sms_token') || '',
    user: JSON.parse(localStorage.getItem('sms_user') || 'null')
  }),
  getters: {
    role: (s) => (s.user ? s.user.role : ''),
    realName: (s) => (s.user ? s.user.realName : ''),
    isLoggedIn: (s) => !!s.token
  },
  actions: {
    async login(payload) {
      const data = await loginApi(payload)
      this.token = data.token
      this.user = data.user
      localStorage.setItem('sms_token', data.token)
      localStorage.setItem('sms_user', JSON.stringify(data.user))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('sms_token')
      localStorage.removeItem('sms_user')
    }
  }
})
