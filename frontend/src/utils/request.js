import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getCachedUser, handleUnauthorized } from '@/utils/authSession'

const request = axios.create({
  baseURL: '/api',
  timeout: 30000,
  withCredentials: true  // 自动携带 httpOnly Cookie
})

const WITHOUT_SESSION = new Set(['/auth/login', '/auth/register', '/auth/registration', '/auth/me'])

request.interceptors.request.use(async (config) => {
  // 服务端依旧通过 Cookie 鉴权。此字段用于核对 Cookie 与当前页面的身份是否一致。
  const expectedUser = getCachedUser()
  if (expectedUser) {
    config.headers['X-SMS-User-Id'] = String(expectedUser.id)
  } else if (!WITHOUT_SESSION.has(config.url)) {
    // 跨标签页切号或登出后，旧页面可能仍保留待确认操作；没有已验证身份时不得携带新 Cookie 发请求。
    handleUnauthorized()
    throw new Error('登录状态已变更，请重新登录')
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
      handleUnauthorized()
    }
    ElMessage.error(res.message || '请求失败')
    const error = new Error(res.message || '请求失败')
    error.businessCode = res.code
    return Promise.reject(error)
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
