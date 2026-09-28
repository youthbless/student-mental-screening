import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 30000,
  withCredentials: true  // 自动携带 httpOnly Cookie
})

request.interceptors.request.use((config) => {
  // Cookie 模式下无需手动设置 Authorization Header
  // 仅当有显式 token 时才设置（兼容 API 测试场景）
  const token = localStorage.getItem('sms_token')
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  (resp) => {
    const res = resp.data
    if (res.code === 200) {
      return res.data
    }
    if (res.code === 401) {
      localStorage.removeItem('sms_token')
      localStorage.removeItem('sms_user')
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
