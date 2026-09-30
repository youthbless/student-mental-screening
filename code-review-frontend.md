# 前端代码审查报告

**项目**: 学生心理状态辅助筛查与预警系统  
**审查范围**: `frontend/src/` 全部文件  
**审查日期**: 2026-09-30  
**框架**: Vue 3 + Pinia + Vue Router + Element Plus + ECharts + Axios

---

## 一、正确性问题

### 1.1 [高] Report.vue — 串联请求导致单点失败

**文件**: `src/views/student/Report.vue` (第 77-86 行)

```js
onMounted(async () => {
  try {
    list.value = await getAssessments()      // 如果这里失败...
    latest.value = await getLatestAssessment()  // ...这里永远不会执行
  } catch (e) {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
})
```

**问题**: 两个请求串联执行，若 `getAssessments()` 失败，`getLatestAssessment()` 不会执行，导致即使有最新报告也无法显示。

**建议**: 使用 `Promise.allSettled` 或将两个请求分开处理：

```js
onMounted(async () => {
  loading.value = true
  const [listRes, latestRes] = await Promise.allSettled([
    getAssessments(),
    getLatestAssessment()
  ])
  if (listRes.status === 'fulfilled') list.value = listRes.value
  if (latestRes.status === 'fulfilled') latest.value = latestRes.value
  loading.value = false
})
```

---

### 1.2 [高] Chat.vue — 使用数组索引作为 `:key` 导致渲染异常

**文件**: `src/views/student/Chat.vue` (第 12-14 行)

```html
<div v-for="(m, i) in messages" :key="i" :class="['msg', ...]>
```

**问题**: 当加载更多消息时（`onLoadMore` 在数组前面插入新消息），所有消息的索引都会改变。Vue 的 diff 算法会认为所有元素都发生了变化，导致：
- 所有消息气泡重新渲染
- 正在输入的"正在思考…"指示器可能闪烁
- 如果未来添加动画或过渡，会出现异常行为

**建议**: 使用唯一标识作为 key。如果消息没有 ID，可以组合 `m.role + m.content + index`，或者在接收消息时添加唯一 ID：

```js
// 在 onMounted 和 onSend 中
messages.value = list.map((m, idx) => ({ ...m, _id: `${idx}-${Date.now()}` }))
```

---

### 1.3 [中] StudentLayout.vue — 与路由守卫重复请求 consent

**文件**: `src/layout/StudentLayout.vue` (第 59-71 行)  
**关联**: `src/router/index.js` (第 68-73 行)

**问题**: 路由守卫 `beforeEach` 已经检查了学生的 consent 状态，`StudentLayout` 的 `onMounted` 又重复调用 `getConsent()`。这导致每次进入学生布局都会额外发起一次 API 请求。

**建议**: 移除 `StudentLayout` 中的重复检查，依赖路由守卫即可。或者将 consent 状态缓存到 store 中。

---

### 1.4 [中] store/user.js — JSON.parse 缺少异常保护

**文件**: `src/store/user.js` (第 7 行)

```js
user: JSON.parse(localStorage.getItem('sms_user') || 'null')
```

**问题**: 如果 localStorage 中的 `sms_user` 被手动篡改为无效 JSON 字符串（例如通过浏览器控制台），`JSON.parse` 会抛出异常，导致整个应用启动失败（白屏）。

**建议**: 添加 try-catch 保护：

```js
state: () => {
  let user = null
  try {
    user = JSON.parse(localStorage.getItem('sms_user') || 'null')
  } catch {
    localStorage.removeItem('sms_user')
  }
  return { user }
}
```

---

### 1.5 [低] Dashboard.vue — 图表无数据更新机制

**文件**: `src/views/admin/Dashboard.vue` (第 69-124 行)

**问题**: `renderCharts()` 只在 `onMounted` 中调用一次。如果后续数据变化（虽然当前不会），图表不会自动更新。此外，`echarts.init` 在 `data.value` 赋值后立即调用，但由于 Vue 的响应式更新是异步的，DOM 可能还未更新。不过因为使用了 `ref` 且在同一事件循环中，当前实现可以正常工作。

**建议**: 添加 `watch` 监听数据变化并重新渲染图表，或者使用 `nextTick` 确保 DOM 已更新。

---

## 二、安全性问题

### 2.1 [高] 敏感信息存储在 localStorage

**文件**: `src/store/user.js` (第 19、24 行)

```js
localStorage.setItem('sms_user', JSON.stringify(data.user))
```

**问题**: 用户信息（包括 `realName`、`studentNo`、`role` 等敏感信息）存储在 localStorage 中。localStorage 可被同一域名下的任意 JavaScript 访问，一旦存在 XSS 漏洞（即使当前未发现），这些信息将直接泄露。

**风险**: 该项目涉及心理健康数据，属于高度敏感的个人隐私信息。

**建议**:
- 将 `sessionStorage` 替代 `localStorage`（标签页关闭即清除）
- 或者仅在 localStorage 中存储最小必要信息（如仅用户名用于显示）
- 敏感信息（realName、studentNo）在显示时从服务器获取，不持久化到本地

---

### 2.2 [中] App.vue — 全局样式重置影响第三方组件

**文件**: `src/App.vue` (第 9-13 行)

```css
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}
```

**问题**: 通配符 `*` 选择器重置了所有元素的 margin 和 padding，这可能破坏 Element Plus 组件库的默认样式。例如：
- Element Plus 的 `el-dialog`、`el-tooltip` 等组件可能依赖特定的 margin/padding
- 第三方图标（Element Plus Icons）可能因 reset 导致对齐异常

**建议**: 仅重置 `html`、`body`、`#app` 的样式，或使用专门的 CSS reset 库（如 `normalize.css`）：

```css
html, body, #app {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}
```

---

### 2.3 [中] index.html — 缺少安全相关的 meta 标签

**文件**: `index.html`

**问题**: 缺少 Content Security Policy (CSP) 等安全头，对于处理心理健康敏感数据的系统来说，这是一个安全隐患。

**建议**: 添加 CSP meta 标签（同时服务器也应设置响应头）：

```html
<meta http-equiv="Content-Security-Policy" 
      content="default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline';">
```

> 注：`unsafe-inline` 是为了兼容 Element Plus 的动态样式，生产环境应尽量移除。

---

### 2.4 [低] vite.config.js — 开发代理配置缺少安全限制

**文件**: `vite.config.js` (第 14-18 行)

```js
proxy: {
  '/api': {
    target: 'http://localhost:8080',
    changeOrigin: true
  }
}
```

**问题**: 开发环境中代理转发到任意路径没有限制。如果后端 API 存在敏感端点，前端代理可以访问它们。

**建议**: 这是开发配置，生产环境不适用。但建议添加注释说明此配置仅用于开发环境。

---

### 2.5 [低] request.js — 401 处理未清除 authCache

**文件**: `src/utils/request.js` (第 22-25 行)

```js
if (res.code === 401) {
  localStorage.removeItem('sms_user')
  router.push('/login')
}
```

**问题**: 401 响应时清除了 localStorage，但路由守卫中的 `authCache` 模块级变量未清除。虽然 `getMe()` 失败时会设置 `authCache = null`，但如果 401 发生在其他 API 调用（非 `getMe`）时，`authCache` 可能仍然保留过期数据。

**建议**: 在 401 处理中导入并调用 `clearAuthCache()`：

```js
if (res.code === 401) {
  localStorage.removeItem('sms_user')
  clearAuthCache()
  router.push('/login')
}
```

---

## 三、代码质量问题

### 3.1 [高] Login.vue 与 Register.vue 样式完全重复

**文件**: `src/views/Login.vue` (第 81-121 行) vs `src/views/Register.vue` (第 112-151 行)

**问题**: 两个组件的 CSS 样式几乎完全相同（`.login-page`、`.login-card`、`.title`、`.subtitle`、`.btn`、`.tip` 等），违反 DRY 原则。

**建议**: 提取为公共样式文件 `src/styles/auth.css` 或在 `App.vue` 中定义为全局样式。

---

### 3.2 [中] StudentLayout.vue 与 AdminLayout.vue 结构重复

**文件**: `src/layout/StudentLayout.vue` vs `src/layout/AdminLayout.vue`

**问题**: 两个布局组件的 HTML 结构和 CSS 样式高度重复，仅菜单项和 logo 文字不同。

**建议**: 提取为通用布局组件 `BaseLayout.vue`，通过 props 或 slot 自定义菜单和 logo：

```html
<!-- BaseLayout.vue -->
<el-container class="layout">
  <el-aside width="220px">
    <div class="logo">{{ logoText }}</div>
    <el-menu ...>
      <slot name="menu" />
    </el-menu>
  </el-aside>
  <!-- ... -->
</el-container>
```

---

### 3.3 [中] scaleName 函数重复定义

**文件**: `src/views/student/Report.vue` (第 73-75 行)  
**文件**: `src/views/admin/Dashboard.vue` (第 65-67 行)

**问题**: 相同的 `scaleName` 函数在两个组件中重复定义。

**建议**: 提取到 `src/utils/format.js` 公共工具文件中：

```js
// src/utils/format.js
export const scaleName = (t) => (t === 'GAD7' ? 'GAD-7' : 'PHQ-9')
```

---

### 3.4 [中] Login.vue 缺少表单验证规则

**文件**: `src/views/Login.vue` (第 56-59 行)

```js
if (!form.username || !form.password) {
  ElMessage.warning('请输入用户名和密码')
  return
}
```

**问题**: Login.vue 仅做了简单的空值检查，而 Register.vue 使用了 `el-form` 的 `rules` 验证。Login 没有利用 Element Plus 的表单验证功能，用户体验不一致。

**建议**: 为 Login 添加 `rules` 验证，支持更复杂的规则（如密码长度限制）。

---

### 3.5 [低] Dashboard.vue — 变量命名过于泛化

**文件**: `src/views/admin/Dashboard.vue` (第 52 行)

```js
const data = ref({...})
```

**问题**: `data` 作为变量名过于泛化，在调试和阅读代码时难以理解其含义。

**建议**: 重命名为 `dashboardData` 或 `stats`。

---

### 3.6 [低] RiskList.vue — 变量命名不够具体

**文件**: `src/views/admin/RiskList.vue` (第 71 行)

```js
const list = ref([])
```

**问题**: `list` 命名过于泛化。

**建议**: 重命名为 `riskList`。

---

## 四、性能问题

### 4.1 [中] Chat.vue — 消息列表全量重渲染

**文件**: `src/views/student/Chat.vue`

**问题**: 如 1.2 所述，使用索引作为 key 会导致加载更多消息时所有消息气泡重新渲染。对于长对话历史，这会造成明显的性能开销。

**建议**: 使用唯一 ID 作为 key（见 1.2 修复建议）。

---

### 4.2 [低] router/index.js — consent 状态无缓存

**文件**: `src/router/index.js` (第 68-73 行)

```js
if (user.role === 'STUDENT' && to.path !== '/student/consent') {
  const consent = await getConsent()
  // ...
}
```

**问题**: 每次导航到学生页面都会调用 `getConsent()`，即使之前已经检查过。虽然 `authCache` 缓存了用户信息，但 consent 状态没有缓存。

**建议**: 在 `authCache` 对象中缓存 consent 状态，或将其存储在 Pinia store 中：

```js
// 在 getMe 返回后，将 consent 状态附加到缓存
if (authCache && user.role === 'STUDENT') {
  authCache.consentAgreed = (await getConsent())?.agreed
}
```

---

### 4.3 [低] Dashboard.vue — ECharts 全量引入

**文件**: `src/views/admin/Dashboard.vue` (第 49 行)

```js
import * as echarts from 'echarts'
```

**问题**: 使用 `import * as echarts` 全量引入 ECharts 库，会增加打包体积（约 300KB+）。

**建议**: 按需引入所需的图表类型和组件：

```js
import { init } from 'echarts/core'
import { PieChart, BarChart, LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, TitleComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
```

---

## 五、最佳实践问题

### 5.1 [中] 缺少统一的错误处理策略

**全局问题**: 所有组件的 catch 块都是空注释 `// 拦截器已提示`，假设拦截器总会显示错误。但某些场景需要静默处理错误（如 `StudentLayout.vue` 的 consent 检查）。

**建议**: 
- 定义错误处理策略：哪些错误需要显示，哪些需要静默
- 考虑使用全局错误边界（Error Boundary）机制

---

### 5.2 [中] 缺少 TypeScript 类型定义

**全局问题**: 整个前端项目使用纯 JavaScript，没有 TypeScript 类型定义。对于学生信息、评估报告等关键数据，缺少类型约束可能导致运行时错误。

**建议**: 逐步引入 TypeScript，至少为 API 响应定义接口类型：

```ts
// src/types/index.ts
export interface User {
  id: number
  username: string
  realName: string
  studentNo: string
  role: 'STUDENT' | 'ADMIN' | 'COUNSELOR'
}

export interface Assessment {
  id: number
  scaleType: 'PHQ9' | 'GAD7'
  totalScore: number
  riskLevel: 'GREEN' | 'YELLOW' | 'RED'
  severity: string
  aiSummary: string
  aiSuggestion: string
  createdAt: string
}
```

---

### 5.3 [低] 缺少环境变量配置

**全局问题**: API 	baseURL 在 `request.js` 中硬编码为 `/api`，代理目标在 `vite.config.js` 中硬编码为 `http://localhost:8080`。

**建议**: 使用 `.env` 文件管理环境变量：

```env
# .env.development
VITE_API_BASE=/api
VITE_API_TARGET=http://localhost:8080

# .env.production
VITE_API_BASE=https://api.example.com
```

---

### 5.4 [低] 缺少国际化准备

**全局问题**: 页面中硬编码了大量中文字符串（如"心理筛查系统"、"量表筛查"等），如果未来需要多语言支持，需要大量重构。

**建议**: 考虑使用 `vue-i18n` 进行国际化准备，至少将 UI 文本集中管理。

---

## 六、审查汇总

### 问题统计

| 严重程度 | 数量 | 关键项 |
|---------|------|--------|
| 高 | 3 | Report 串联请求、Chat key 问题、敏感信息 localStorage |
| 中 | 7 | 重复请求 consent、JSON.parse 保护、样式重复、scaleName 重复、Login 验证、ECharts 全量引入、authCache 未清除 |
| 低 | 5 | 图表更新机制、代理配置、consent 缓存、命名问题、环境变量 |

### 优先修复建议（按影响排序）

1. **Report.vue 串联请求** — 影响用户查看报告，可能导致有报告但显示"暂无"
2. **Chat.vue key 问题** — 影响聊天体验，加载历史消息时闪烁
3. **敏感信息 localStorage** — 安全风险，心理健康数据泄露后果严重
4. **request.js 401 未清除 authCache** — 可能导致权限状态不一致
5. **JSON.parse 缺少保护** — 数据被篡改时导致白屏

---

## 七、正面评价

1. ✅ **认证方式安全**: 使用 httpOnly Cookie 进行认证，有效防止 XSS 窃取 token
2. ✅ **路由权限控制**: 路由守卫实现了基于角色的访问控制（RBAC）
3. ✅ **组件化结构**: 组件划分合理，职责清晰
4. ✅ **现代 Vue 3 实践**: 全面使用 `<script setup>`、组合式 API、Pinia
5. ✅ **路由懒加载**: 所有页面组件使用动态导入，优化首屏加载
6. ✅ **ECharts 资源清理**: `Dashboard.vue` 在 `onBeforeUnmount` 中正确 dispose 图表实例
7. ✅ **知情同意流程**: 系统设计上充分考虑了伦理合规性
8. ✅ **AI 免责声明**: 聊天页面和报告页面都有适当的 AI 使用声明
