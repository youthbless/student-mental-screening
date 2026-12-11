/**
 * 会话状态与 401 统一处理的独立模块。
 *
 * 此前 request.js 从 @/router 导入 clearAuthCache 与 router 实例，
 * 而 router 又经 @/api 依赖 request.js，形成 router→api→request→router 循环依赖；
 * 把状态与登出处理抽到本模块后，依赖边全部单向：
 *   router → api → request → authSession，router → authSession。
 *
 * 跳转登录页的实现由 router 初始化后经 setLoginRedirect 注入，
 * 本模块不持有 router 引用，因此也可在任何测试环境单独使用。
 */

let cachedUser = null
let loginRedirect = () => {}
const sessionChannel = typeof BroadcastChannel === 'function' ? new BroadcastChannel('sms-session') : null

if (sessionChannel) sessionChannel.onmessage = ({ data: userId }) => {
  if (cachedUser && userId !== cachedUser.id) handleUnauthorized()
}

export function notifySessionChange(userId = null) {
  sessionChannel?.postMessage(userId)
}

/** 读取导航守卫缓存的当前用户；未验证过返回 null。 */
export function getCachedUser() {
  return cachedUser
}

/** 导航守卫验证成功后写入缓存，避免每次导航重复请求 /auth/me。 */
export function setCachedUser(user) {
  cachedUser = user
}

/** 清除缓存的当前用户；登出、重新登录、验证失败时调用，防止切换用户后权限泄露。 */
export function clearAuthCache() {
  cachedUser = null
}

/** 由 router 注入"跳转登录页"的实现；注入前调用为空操作。 */
export function setLoginRedirect(fn) {
  loginRedirect = fn
}

/**
 * 401 统一处理：清除本地会话与守卫缓存，并跳转登录页。
 * 清理本标签页的前端状态并导航。
 */
export function handleUnauthorized() {
  sessionStorage.removeItem('sms_user')
  clearAuthCache()
  loginRedirect()
}
