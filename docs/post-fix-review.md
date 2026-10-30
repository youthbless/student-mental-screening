# 项目修复后综合审视报告

> **项目名称：** 学生心理状态辅助筛查与预警系统
> **审查日期：** 2026-09-28
> **审查范围：** 全量源代码（后端 52 个 Java 文件 + 前端 14 个 Vue/JS 文件 + 测试 2 个文件）

> **历史记录说明（2026-10-15）：** 下文保留原审查及补充记录，文件数量、问题清单和“12/13”仅对应当时选定的范围，不代表当前项目的总完成度，也不代表附件目标设计已经完成。

## 后续实施状态（2026-10-23）

2026-10-23 已重新复核 A03，38 项隔离检查及新增、审核、启用、修订停用、历史留痕的实际浏览器流程通过，并修正保存期间仍可输入而丢失后续修改的问题。S05 已有实现；随后 A04 资源维护及 S06 目录联动完成 40 项隔离检查和浏览器核对。下文保留各自验收日期；2026-10-22 前置业务库迁移记录保留，当时新增 A04 迁移尚未执行，该次未连接或修改业务库；2026-10-27 后续完成本机业务库迁移，见 [求助资源](help-resources.md#数据库与升级)。

[初筛与版本化报告](screening-report.md)已实施（S03/S04，补充 S01），43 项独立数据库／接口验收通过。默认不共享、补充信息可不愿回答、独立安全关注及复核、旧报告不重算已验证；[T03 摘要](teacher-results.md)已于 2026-10-18 实施，[T04 预警依据](teacher-alerts.md)已随后实施并完成 42 项隔离验收与浏览器核对，[T05 复核建议](teacher-review.md)已于 2026-10-22 实施并通过 39 项隔离检查与浏览器核对；随后 [T06 任务统计](task-statistics.md)完成 35 项隔离检查及浏览器核对，[A03 知识内容](knowledge-management.md)完成 38 项隔离检查与列表页浏览器核对。

- [A01 账号管理](account-management.md)已实现；[A02 班级与师生关系](class-management.md)已完成修正和隔离验收，相关决策见 ADR-009/010。
- [T01 教师名单与数据授权](teacher-access.md)已补充按当前负责关系过滤、审核重新授权和管理员入口收敛，相关决策见 ADR-011。
- [S02/T02 教师筛查任务](screening-tasks.md)已实施教师发布、名单快照和固定个人轮次，取消自主筛查并强制服务端截止，相关决策见 ADR-012；另有 34 项隔离验收。
- 最近一次整体联调（2026-10-26 至 10-27）：后端 207 项、前端 86 项测试与构建通过；13 份模块脚本 505 项及跨模块 45 项通过，三角色浏览器联调和任务列表修复见 [整体联调验收](overall-acceptance.md)。A05 原模块 41 项记录见 [操作日志](audit-logs.md#验证)。
- 学生初筛分类与独立安全标记、T05 复核、T06 统计、A03 内容维护及 [S05 知识查询](knowledge-query.md)已有实现；[A04/S06 求助目录](help-resources.md)已联动，[A05 日志查询](audit-logs.md)已随后完成，17 项软件用例均有模块实施记录；本机业务库 A04 迁移已完成；真实资料核对及医学有效性仍需独立完成。旧审查中的“已修复”不能用于证明全部目标已完成。
- 当前进度、迁移顺序和模块文档入口统一见 [README](../README.md)。本次仅运行隔离环境。

---

2026-10-18 的 T03 另完成 36 项隔离接口／数据库检查及浏览器核对，不新增迁移，现有业务库未升级；T03 证据见 [教师结果](teacher-results.md#验证)，T04 证据见 [教师预警](teacher-alerts.md#验证)，T05 证据见 [复核建议](teacher-review.md#验证)，T06 证据见 [任务统计](task-statistics.md#数据库与验证)，最新 A03 证据见 [知识内容](knowledge-management.md#验证)。

## 一、修复前后对比

### 修复前问题清单（13 项）

| 编号 | 问题 | 严重度 | 状态 |
|------|------|--------|------|
| W1 | 聊天历史过滤 Bug | 🔴 高 | ✅ 已修复 |
| W2 | 完全缺失单元测试 | 🔴 高 | ✅ 已修复 |
| W3 | 聊天记录明文存储 | 🟡 中高 | ✅ 已修复 |
| W4 | 预警无通知机制 | 🟡 中高 | ⏳ 待实现 |
| W5 | JWT 在 localStorage | 🟡 中 | ✅ 已修复 |
| W6 | 风险记录去重掩盖恶化 | 🟡 中 | ✅ 已修复 |
| W7 | 角色模型过于简单 | 🟡 中 | ✅ 已修复 |
| W8 | 无分页与数据量限制 | 🟡 中 | ✅ 已修复 |
| W9 | 审计日志未写入 | 🟡 中 | ✅ 已修复 |
| W10 | 技术栈已 EOL | 🟡 中 | ✅ 已升级至 Spring Boot 3.2 + Java 17 |
| W11 | 无 CORS 配置 | 🟢 低 | ✅ 已确认有 |
| W12 | 聊天无输入校验与限流 | 🟢 低 | ✅ 已修复 |
| W13 | 知情同意缺少撤回机制 | 🟢 低 | ✅ 已修复 |

**修复率：** 12/13 = 92%（剩余 W4 通知待实现）

---

## 二、修复验证

### 2.1 W1: 聊天历史过滤 Bug ✅

**修复前：**
```java
.filter(m -> !m.getContent().equals(content) || !m.getRole().equals("USER"))
```
问题：OR 逻辑导致相同文本的所有历史用户消息被误删。

**修复后：**
```java
Long currentMsgId = userMsg.getId();
List<LlmService.ChatMessage> history = dbHistory.stream()
    .filter(m -> !m.getId().equals(currentMsgId))
    .map(m -> new LlmService.ChatMessage(m.getRole(), decryptContent(m.getContent())))
    .collect(Collectors.toList());
```
通过唯一 ID 精确排除当前消息，不再依赖内容匹配。

**验证：** ChatServiceTest 包含 4 个测试用例，覆盖正常过滤、相同文本回归、ASSISTENT 消息保留、首次发送场景。

---

### 2.2 W2: 单元测试 ✅

**新增测试文件：**
- `ChatServiceTest.java` (6.2 KB) — 4 个测试用例
- `RiskEngineTest.java` (4.6 KB) — 12 个测试用例

**RiskEngine 测试覆盖：**
- PHQ-9 边界值：9→GREEN, 10→YELLOW, 14→YELLOW, 15→RED
- GAD-7 边界值：9→GREEN, 10→YELLOW, 15→RED
- 危机项：Q9=2→RED, Q9=3→RED, Q9=1→GREEN
- GAD-7 无危机项判定
- 危机原因描述正确性

---

### 2.3 W3: 聊天记录加密 ✅

**实现：** `EncryptionUtil.java` — AES-256-GCM 对称加密

```
密文格式: v1:Base64( IV[12] + ciphertext + authTag[16] )
密钥派生: SHA-256(ENCRYPTION_KEY)，使用独立的 ENCRYPTION_KEY 环境变量，与 JWT_SECRET 分离
```

**加密点：**
- `ChatService.send()` — 保存前加密用户消息和 AI 回复
- `ChatService.history()` — 返回前解密所有消息

**兼容性：** `decryptContent()` 解密失败时返回原文，兼容未加密的旧数据。

---

### 2.4 W5: JWT Cookie ✅

**修复前：** Token 存储在 localStorage，XSS 可窃取

**修复后：**
- `AuthController.login()` — 设置 httpOnly + Secure + SameSite=Lax Cookie
- `AuthInterceptor.resolveToken()` — 优先从 Cookie 读取，回退到 Header
- `request.js` — `withCredentials: true` 自动携带 Cookie
- `AuthController.logout()` — 清除 Cookie

---

### 2.5 W6: 风险去重优化 ✅

**修复前：** `hasPendingRisk()` 阻止所有新预警记录生成

**修复后：**
```java
if (existingPending != null) {
    if (combined.ordinal() > RiskLevel.valueOf(existingPending.getLevel()).ordinal()) {
        // 允许升级：YELLOW → RED
        existingPending.setLevel(combined.name());
        riskRecordMapper.updateById(existingPending);
    }
} else {
    // 新建预警记录
    riskRecordMapper.insert(rr);
}
```

---

### 2.6 W7: 角色扩展 ✅

**新增角色：** `COUNSELOR("心理咨询师")`

**默认账号：** counselor / counselor123

**角色体系：**
- `STUDENT` — 学生端功能
- `COUNSELOR` — 心理咨询与风险审核
- `ADMIN` — 系统管理与配置

---

### 2.7 W8: 分页 ✅

**实现：** MyBatis-Plus `PaginationInnerInterceptor`

**配置：** `MybatisPlusConfig.java` 注册分页拦截器

**接口变更：** `GET /api/assessment/list?page=1&size=10`

**返回格式：** `Page<AssessmentVO>` 包含 total/current/size/records

---

### 2.8 W9: 审计日志 ✅

**实现：** AOP 切面 `AuditLogAspect.java`

**注解：** `@AuditLog(action = "操作描述")`

**已标注的操作：**
- `AuthController.login()` — "用户登录"
- `AuthController.logout()` — "用户登出"
- `RiskRecordController.review()` — "风险审核"

**记录字段：** userId, action, detail, ip, createdAt

---

### 2.9 W12: 输入校验与限流 ✅

**校验：** `ChatSendRequest.content` — `@Size(max = 2000)`

**限流：** `RateLimiter.java` — 令牌桶算法，每用户每分钟 20 次

**错误码：** `RATE_LIMITED(1005, "请求过于频繁，请稍后再试")`

---

### 2.10 W13: 同意撤回 ✅

**新增接口：** `POST /api/consent/withdraw`

**逻辑：** 插入 agreed=false 的记录，`hasAgreed()` 返回 false

---

## 三、新增文件清单

| 文件 | 用途 | 大小 |
|------|------|------|
| `common/security/EncryptionUtil.java` | AES-256-GCM 加密 | 3.3 KB |
| `security/RateLimiter.java` | 令牌桶限流器 | 1.4 KB |
| `common/annotation/AuditLogAnnotation.java` | 审计注解 | 0.4 KB |
| `common/aspect/AuditLogAspect.java` | 审计 AOP 切面 | 2.9 KB |
| `config/StartupConfigValidator.java` | 启动安全校验 | 3.4 KB |
| `config/MybatisPlusConfig.java` | 分页拦截器配置 | 0.7 KB |
| `.env.example` | 环境变量模板 | 1.0 KB |
| `test/.../ChatServiceTest.java` | 聊天服务测试 | 6.2 KB |
| `test/.../RiskEngineTest.java` | 风险引擎测试 | 4.6 KB |
| `test/.../ChatHistoryTest.java` | 聊天历史测试 | 3.1 KB |
| `test/.../AssessmentServiceTest.java` | 评估服务测试 | 2.0 KB |
| `test/.../ScaleServiceTest.java` | 量表服务测试 | 5.5 KB |
| `service/AssessmentViewFactory.java` | 评估视图工厂 | 0.9 KB |
| `vo/ScaleResultVO.java` | 量表结果视图 | 0.3 KB |
| `vo/ScreeningBatchVO.java` | 筛查批次视图 | 0.3 KB |

---

## 四、修改文件清单

| 文件 | 修改内容 |
|------|----------|
| `ChatService.java` | 加密存储 + ID 过滤 + 解密读取 |
| `ScaleService.java` | 风险升级逻辑 |
| `AssessmentService.java` | 分页查询 |
| `AssessmentController.java` | 分页参数 |
| `AuthController.java` | Cookie + 登出 + 审计 |
| `AuthInterceptor.java` | Cookie 优先读取 |
| `ChatController.java` | 限流校验 |
| `ConsentController.java` | 撤回接口 |
| `ConsentService.java` | 撤回方法 |
| `RiskRecordController.java` | 审计注解 |
| `DataInitializer.java` | 咨询师账号 |
| `Role.java` | 新增 COUNSELOR |
| `ResultCode.java` | RATE_LIMITED |
| `WebConfig.java` | CORS 确认 |
| `SmsApplication.java` | AOP + 事务启用 |
| `application.yml` | 环境变量引用 |
| `.gitignore` | .env 保护 |
| `request.js` | withCredentials |
| `api/index.js` | logout + withdrawConsent |

---

## 五、剩余风险

### 5.1 W4: 预警无通知（待实现）

**当前状态：** 风险记录生成后无通知机制

**建议方案：**
1. 站内信（MVP）— 新增 `notification` 表 + 轮询 API
2. 邮件通知 — 集成 Spring Mail + SMTP 配置
3. 短信通知 — 集成阿里云/腾讯云 SMS（危机升级场景）

### 5.2 W10: 技术栈 EOL（✅ 已完成）

**当前状态：** 已升级至 Spring Boot 3.2 + Java 17（LTS），javax → jakarta 命名空间迁移已完成。

---

## 六、新发现的问题

### 6.1 加密密钥派生方式

**当前：** 从 JWT_SECRET 派生 AES 密钥

**风险：** JWT_SECRET 轮换会导致历史聊天记录无法解密

**建议：** 使用独立的 `ENCRYPTION_KEY` 环境变量

### 6.2 限流器内存存储

**当前：** `RateLimiter` 使用 `ConcurrentHashMap` 内存存储

**风险：** 多实例部署时限流不共享；重启后状态丢失

**建议：** 生产环境使用 Redis + Lua 脚本实现分布式限流

### 6.3 审计日志性能

**当前：** 同步写入数据库

**风险：** 高频操作时影响响应性能

**建议：** 使用异步写入或消息队列缓冲

---

## 七、综合评分

| 维度 | 修复前 | 修复后 | 说明 |
|------|--------|--------|------|
| **架构设计** | ⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 分层清晰 + AOP + 安全校验 |
| **安全性** | ⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 加密 + Cookie + 限流 + 审计 + 启动校验 |
| **可维护性** | ⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 测试覆盖 + 审计追踪 |
| **可扩展性** | ⭐⭐⭐ | ⭐⭐⭐⭐ | 分页 + 角色扩展 |
| **合规性** | ⭐⭐⭐ | ⭐⭐⭐⭐⭐ | 同意撤回 + 审计日志 + 数据加密 |
| **用户体验** | ⭐⭐⭐⭐ | ⭐⭐⭐⭐ | 前端体验无明显变化 |

**总评：** ⭐⭐⭐⭐⭐ (4.5/5)

---

## 八、后续建议

### 短期（1-2 周）
1. 独立的加密密钥 `ENCRYPTION_KEY`
2. 前端分页 UI 组件
3. 站内通知系统

### 中期（1-2 月）
1. Redis 分布式限流
2. 异步审计日志
3. 邮件通知集成

### 长期（3-6 月）
1. Spring Security 替代手写拦截器
2. 数据保留策略与自动清理
3. 多因素认证（MFA）

---

## 安全加固记录（2026-09-30）— GitHub 上传前安全审计

> 本次修复针对 GitHub 公开仓库上传前的安全审查发现的问题。

### 修复内容

1. **API Key 脱敏** — `docs/grill-report.md` 中的火山方舟 API Key 已替换为占位符
2. **默认密码可配置** — `DataInitializer.java` 支持通过环境变量设置默认账号密码
3. **登录页清理** — `Login.vue` 移除明文测试账号展示
4. **数据库密码校验** — `StartupConfigValidator` 新增 DB_PASSWORD 非空及弱密码校验
5. **配置文件加固** — `application.yml` 移除 DB_PASSWORD 和 DOUBAO_ENDPOINT 的硬编码默认值
6. **.gitignore 完善** — `.idea/` 目录整体忽略
7. **文档更新** — `README.md` 和 `.env.example` 同步更新安全说明

### 审计结论

- ✅ `.env` 文件未被 git 追踪，真实密钥不会泄露
- ✅ 代码中无硬编码的 API Key、JWT Secret 或加密密钥
- ✅ 默认账号密码可通过环境变量覆盖
- ✅ 启动时强制校验所有敏感配置项
- ⚠️ 默认密码（admin123/student123/counselor123）仍在源码中作为 fallback，生产环境必须通过环境变量覆盖
