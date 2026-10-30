import axios from 'axios'
import { ElMessage } from 'element-plus'
import { handleUnauthorized } from '@/utils/authSession'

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
      handleUnauthorized()
    }
    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  (err) => {
    // 后端对 401/403/404/400/500 返回对应 HTTP 状态（详见 GlobalExceptionHandler），
    // body 仍是 Result 结构；业务码（1001 起）走上面的成功分支。
    const status = err.response?.status
    const message = err.response?.data?.message || (status === 503 ? '服务暂不可用，请稍后重试' : '网络异常，请稍后重试')
    if (status === 401) {
      handleUnauthorized()
    }
    ElMessage.error(message)
    err.message = message
    return Promise.reject(err)
  }
)

export default request
