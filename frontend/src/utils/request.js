import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { clearAuthCache } from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 30000,
  withCredentials: true  // 自动携带 httpOnly Cookie
})

request.interceptors.request.use((config) => {
  // 纯 Cookie 认证模式：withCredentials 自动携带 httpOnly Cookie，无需 Authorization Header
  return config
})

request.interceptors.response.use(
  (resp) => {
    const res = resp.data
    if (res.code === 200) {
      return res.data
    }
    if (res.code === 401) {
      sessionStorage.removeItem('sms_user')
      clearAuthCache()
      router.push('/login')
    }
    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  (err) => {
    ElMessage.error('网络异常，请稍后重试')
    return Promise.reject(err)
  }
)

export default request