/**
 * 来源网址由管理员录入。只允许不含账号密码的 http/https 地址，
 * 避免 javascript: 等协议的链接在学生端或管理端页面执行脚本。
 */
export function safeSource(value) {
  try {
    const url = new URL(value)
    return ['http:', 'https:'].includes(url.protocol) && !url.username && !url.password ? url.href : null
  } catch {
    return null
  }
}
