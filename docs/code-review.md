# 代码审查报告（Code Review Report）

> **项目名称：** 学生心理状态辅助筛查与预警系统
> **审查日期：** 2026-09-29
> **审查范围：** 后端全部 Java 源码 + 前端全部 Vue 源码 + 数据库 schema
> **审查方法：** grill-me 方法论，逐层拷问，零容忍放过

---

## 一、严重问题（Critical — 必须立即修复）

### C1. 注册接口未排除鉴权拦截器

**位置：** `WebConfig.java` 第 26 行 + `AuthController.register()`

```java
registry.addInterceptor(authInterceptor)
    .addPathPatterns("/api/**")
    .excludePathPatterns("/api/auth/login", "/error");
```

**问题：** `POST /api/auth/register` 被 `AuthInterceptor` 拦截，会因无 Token 而抛 `UNAUTHORIZED`，导致注册功能完全不可用。

**修复：** 在 `excludePathPatterns` 中添加 `/api/auth/register`。

---

## 二、高危问题（High — 本周修复）

### H1. `RateLimiter.tryAcquire(null)` 可能抛 NPE

**位置：** `ChatController.java` 第 23 行 / `RateLimiter.java` 第 28 行

**问题：** `UserContext.getUserId()` 可能返回 null，`ConcurrentHashMap.compute()` 遇到 null key 会抛 NPE。

**修复：** 在 `RateLimiter.tryAcquire()` 入口添加 null 检查。

---

### H2. N+1 查询 — 风险记录列表

**位置：** `RiskRecordService.toVO()` 第 46-58 行

**问题：** 每条风险记录触发 2 次额外 SQL 查询（学生 + 审核人）。50 条记录 = 100 次查询。

**修复：** 批量查询用户 ID → Map 缓存，或 JOIN 查询。

---

### H3. AES 加密密钥无版本管理

**位置：** `EncryptionUtil` + `ChatService`

**问题：** 所有聊天记录用同一个密钥加密。密钥轮换后历史数据永久不可解密。解密失败时返回密文字符串给前端。

**修复：** 密文前添加密钥版本前缀，轮换时保留旧密钥。

---

### H4. 聊天记录无分页 — 全量加载

**位置：** `ChatService.history()` + `Chat.vue`

**问题：** LIMIT 100 全返，超过 100 条被静默截断。前端一次性渲染所有消息。

**修复：** 增加分页参数 + 前端「加载更多」交互。

---

## 三、中等问题（Major — 本月修复）

### M1. `removeThinking()` 是死代码

**位置：** `DoubaoLlmServiceImpl.java` 第 145 行

**问题：** 方法已定义但从未被调用。

**修复：** 删除死代码。

---

### M2. 全局异常处理未区分日志级别

**位置：** `GlobalExceptionHandler.java`

**问题：** 所有未预期异常一律 `log.error`，客户端频繁错误请求时日志充斥堆栈。

**修复：** 对已知异常类型使用 `log.warn`。

---

### M3. 风险记录分页缺失

**位置：** `RiskRecordService.list()` + `RiskList.vue`

**问题：** 风险记录列表无分页，随数据增长性能下降。

**修复：** 参考 `AssessmentService.list()` 的分页实现。

---

### M4. 分页参数无校验

**位置：** `AssessmentController.list()`

**问题：** `page` 可为负数，`size` 可任意大。

**修复：** 添加 `@Min(1)` 注解，`size <= 100`。

---

### M5. `setHeader` + `addCookie` 双重设置 Cookie

**位置：** `AuthController.setAuthCookie()`

**问题：** 可能设置两个 `sms_token` Cookie，行为不一致。

**修复：** 只保留 `setHeader` 方式（精确控制 SameSite）。

---

### M6. `PromptTemplates.analyzePrompt()` 字符串无长度限制

**位置：** `PromptTemplates.java` 第 16 行

**问题：** 如果未来增加大量表题型，提示词可能超长。

**修复：** 添加 `answerText` 长度上限截断。

---

### M7. 前端 `authCache` 无失效机制

**位置：** `router/index.js` 第 36 行

**问题：** 退出登录后 `authCache` 不清零，后续路由守卫可能认为仍已登录。

**修复：** 退出登录时清 `authCache = null`。

---

### M8. `ChatService.send()` 历史条数不一致

**位置：** `ChatService` + `DoubaoImpl` + `MockImpl`

**问题：** `history()` 返回 100 条，`DoubaoImpl` 只用 20 条，`MockImpl` 用全量。

**修复：** 在 `ChatService` 层统一限制传给 LLM 的历史条数。

---

## 四、低优先级（Minor — 可后续优化）

### S1. `DataInitializer` 测试账号密码硬编码

**问题：** 默认测试账号名称泄露在源码中。

**修复：** 测试账号名称加随机后缀。

---

### S2. 前端错误处理策略不一致

**问题：** 部分场景需要静默降级但统一弹提示。

**修复：** 规范错误处理策略。

---

### S3. `consentAgreed` 字段命名对注册场景语义不清

**问题：** 注册后始终返回 false，但字段名未体现此场景。

**修复：** 添加注释说明。

---

### S4. `Dashboard.vue` ECharts 容器可能 0 尺寸

**问题：** `v-if` 延迟渲染时 `pieRef.value` 可能为 null。

**修复：** `renderCharts()` 前添加 `nextTick()`。

---

### S5. `Logout` 未清除后端 JWT 状态

**问题：** JWT 无状态，Token 被窃取后无法从服务端注销。

**评估：** 当前规模可接受，高安全场景需引入 JWT 黑名单。

---

### S6. `schema.sql` role 注释不一致

**问题：** 注释只写了 `STUDENT/ADMIN`，实际已有 `COUNSELOR`。

**修复：** 更新注释。

---

### S7. `Register.vue` 未提示密码要求

**问题：** 用户不知道密码规则。

**修复：** 添加 placeholder 提示。

---

### S8. `ConsentController.withdraw()` 无审计日志

**问题：** 撤回知情同意是敏感操作，未记录审计。

**修复：** 添加 `@AuditLogAnnotation`。

---

## 五、问题统计

| 级别 | 数量 | 说明 |
|------|------|------|
| Critical | 1 | C1 — 注册接口被拦截器阻断 |
| High | 4 | H1-H4 — NPE、N+1、密钥、分页 |
| Major | 8 | M1-M8 — 死代码、日志、校验等 |
| Minor | 8 | S1-S8 — 命名、提示、注释等 |

---

## 六、修复优先级

### P0 — 立即修复（注册功能不可用）
1. **C1**: WebConfig 排除 `/api/auth/register` — 1 分钟

### P1 — 本周修复（安全和性能）
2. **H1**: RateLimiter null 安全检查 — 30 分钟
3. **H2**: RiskRecordService N+1 优化 — 1 小时
4. **H4**: 聊天记录分页 — 2 小时
5. **M4**: 分页参数校验 — 30 分钟
6. **M7**: authCache 退出清除 — 30 分钟

### P2 — 本月修复（质量和可维护性）
7. **M2**: 异常日志级别优化 — 30 分钟
8. **M5**: 统一 Cookie 设置方式 — 30 分钟
9. **M3**: 风险记录分页 — 1 小时
10. **H3**: AES 密钥版本管理 — 2 小时
11. **M8**: ChatService 历史条数统一 — 30 分钟
12. **M1**: 删除 removeThinking 死代码 — 5 分钟

---

## 七、总体评价

| 维度 | 评级 | 说明 |
|------|------|------|
| 架构设计 | ★★★★★ | 分层清晰，职责单一，扩展性好 |
| 安全设计 | ★★★★ | 全面但有关键遗漏（注册拦截） |
| 代码质量 | ★★★★ | 规范整洁，少量死代码 |
| 性能 | ★★★ | 存在 N+1 和全量加载问题 |
| 可维护性 | ★★★★ | 命名清晰，注释到位，文档齐全 |
| 测试覆盖 | ★ | 零单元测试，风险引擎无保护 |
| 生产就绪度 | ★★★ | 核心流程完整，缺少监控和运维 |

**一句话总结：** 项目架构优秀、安全设计到位，但存在一个阻塞性 Bug（注册被拦截）和多个性能隐患。核心服务缺少单元测试是最大技术债务。
