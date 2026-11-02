# 早期修复与修复后审视

本页合并原 `docs/fix-validation.md` 与 `docs/post-fix-review.md`。每一节是原文件全文，标题降一级，当时的清单、数量和路径按原文保留。

| 原文件 | 本节 |
| --- | --- |
| `docs/fix-validation.md` | [六项流程缺陷修复与验证说明](#fix-validation) |
| `docs/post-fix-review.md` | [项目修复后综合审视报告](#post-fix-review) |

当前进度以仓库根目录 [README](../../README.md) 和 [整体验收](../overall-acceptance.md) 为准。下文里的「已修复」和当时写的「仍待实施」不能代替这两处记录。规则、危机关键词门和事务边界的现行写法以 README、[ADR-022](../adr.md#adr-022-字段加密密钥环与-cookie-会话) 和 [总架构说明第 6 节](../architecture-overview.md#6-敏感字段、密钥环与会话) 为准。

<a id="fix-validation"></a>

## 六项流程缺陷修复与验证说明

适用范围：课程设计／毕业设计演示，2026-10-08。批次规则由用户确认，技术决策见 ADR-007/008。

<a id="fix-validation--后续模块更新-2026-10-23"></a>

### 后续模块更新（2026-10-23）

2026-10-23 已重新复核 A03，完成 38 项隔离检查及新增→审核登记→启用→修订停用→历史留痕的浏览器流程，修正保存期间继续输入可能丢失修改的问题。S05 知识问答也已有实现，42 项隔离检查为 2026-10-22 的历史记录；A04 及 S06 目录联动随后完成，新增 40 项隔离检查和浏览器核对，A05 随后完成只读管理／认证日志查询、认证归属修正、41 项隔离检查及浏览器核对，见 [操作日志](../modules-admin.md#audit-logs)。详见 [知识内容](../modules-admin.md#knowledge-management)与 [知识问答](../modules-student.md#knowledge-query)。2026-10-22 前置业务库迁移记录保留；当时新增 A04 迁移尚未执行；2026-10-27 已完成本机业务库迁移，详见 [求助资源](../modules-admin.md#help-resources--数据库与升级)；下文旧模块中的“业务库未升级”保留当时状态，本轮未连接或修改业务库。

[初筛与版本化报告](../modules-student.md#screening-report)已实施（S03/S04，补充 S01），43 项独立数据库／接口验收通过。默认不共享、补充信息可不愿回答、独立安全关注及复核、旧报告不重算已验证；[T03 摘要](../modules-teacher.md#teacher-results)已于 2026-10-18 实施，[T04 预警依据](../modules-teacher.md#teacher-alerts)已随后实施并完成 42 项隔离验收与浏览器核对，[T05 复核建议](../modules-teacher.md#teacher-review)已于 2026-10-22 实施并通过 39 项隔离检查与浏览器核对；随后 [T06 任务统计](../modules-teacher.md#task-statistics)完成 35 项隔离检查及浏览器核对，[A03 知识内容](../modules-admin.md#knowledge-management)完成 38 项隔离检查与列表页浏览器核对。

本文保留 2026-10-08 的流程修复与当时验证结果。后续 [A01 账号管理](../modules-admin.md#account-management)、[A02 班级关系](../modules-admin.md#class-management)和 [T01 教师名单与数据授权](../modules-teacher.md#teacher-access)已补充实现；当前总进度见 [README](../../README.md#当前实施进度（2026-10-27）)。

2026-10-26 至 10-27 重新执行整体联调：后端 207 项、前端 86 项测试与构建通过；13 份模块脚本 505 项、跨模块 45 项及浏览器核对通过，修复学生任务多页跳回和故障误显示无任务，详见 [整体联调验收](../overall-acceptance.md)。A05 原模块执行证据见 [操作日志验证](../modules-admin.md#audit-logs--验证)，A04 的 40 项隔离与浏览器记录见 [求助资源验证](../modules-admin.md#help-resources--验证)，A03 复核记录见 [知识内容](../modules-admin.md#knowledge-management--验证)，T06 的 35 项隔离检查保留历史记录，早期授权记录见 [教师授权验证](../modules-teacher.md#teacher-access--升级与验证)。A02 历史验收保留 38 项隔离检查及浏览器记录。下文旧测试数量和浏览器工具失败记录只代表 2026-10-08 的那次验证。

已有库升级须按实际版本补齐筛查批次、A01 账号、A02 班级、T05 复核和 A03 知识内容迁移；新库使用最新 `schema.sql`。教师授权模块复用这些表，没有新增迁移；现有业务数据库尚未执行本轮升级。S02/T02 任务已实施，追加 `20261016_screening_tasks.sql` 迁移，删除自主筛查，采用发布名单固定轮次和服务端截止。任务模块新增 34 项隔离验收，见 [任务验证](../modules-teacher.md#screening-tasks--升级与验证)。学生目标分类和安全标记已由初筛与报告模块补充；教师摘要已由 T03 补充，按任务统计已由 T06 补充，知识内容维护已由 A03 补充。

2026-10-18 的 T03 另完成 36 项隔离接口／数据库检查及浏览器核对，不新增迁移，现有业务库未升级；T03 证据见 [教师结果](../modules-teacher.md#teacher-results--验证)，T04 证据见 [教师预警](../modules-teacher.md#teacher-alerts--验证)，T05 证据见 [复核建议](../modules-teacher.md#teacher-review--验证)，T06 证据见 [任务统计](../modules-teacher.md#task-statistics--数据库与验证)，最新 A03 证据见 [知识内容](../modules-admin.md#knowledge-management--验证)。

<a id="fix-validation--行为约定"></a>

### 行为约定

| 场景       | 修复后的行为                                                                                         |
|------------|------------------------------------------------------------------------------------------------------|
| 报告历史   | 按后端分页对象的 `records/current/total` 渲染，支持翻页和查看具体报告                                |
| 退出登录   | 调用后端清除 HttpOnly Cookie，成功后清理页面状态；失败保留状态并提示                                 |
| 聊天上下文 | 取当前消息之前最近 20 条历史，再按时间顺序传给模型                                                   |
| 聊天记录   | 首次显示最近一页；按最早已加载记录的 ID 加载更早记录，避免新消息挤动页码                             |
| 撤回同意   | 学生端有入口；新的聊天发送、历史读取和量表提交由服务端拒绝；原数据不自动删除                         |
| 综合报告   | 仅合并同一用户、同一批次的 PHQ-9 与 GAD-7；缺少一份时提示本轮未完成                                  |
| 危机项     | 使用现有配置阈值，由规则引擎判断；固定求助提示覆盖模型和低总分模板，包括危机来自本轮另一份量表的情形 |

<a id="fix-validation--数据库迁移"></a>

### 数据库迁移

新数据库执行 `backend/src/main/resources/db/schema.sql`。已有数据库先备份，再执行一次 `backend/src/main/resources/db/migrations/20261008_screening_batch.sql`。

迁移新增 `scale_record.batch_id`、同一用户同批次同量表的唯一索引、`assessment.other_scale_record_id` 和 `assessment.risk_reason`。旧记录的新增字段保持 NULL，既有作答、报告和预警不删除、不重新分级。

迁移脚本不是重复执行脚本，也不会在应用启动时自动执行。应在停止旧版应用后完成迁移，再一起启动新前后端。

<a id="fix-validation--接口变更"></a>

### 接口变更

<a id="fix-validation--提交量表"></a>

#### 提交量表

`POST /api/scale/submit`，需要登录和最新知情同意：

```json
{
  "batchId": "123e4567-e89b-42d3-a456-426614174000",
  "scaleType": "PHQ9",
  "answers": [0, 0, 0, 0, 0, 0, 0, 0, 0]
}
```

`batchId` 是必填 UUID，服务端规范化大小写。`scaleType` 和答案仍按既有量表规则校验。同一用户在该批次重复提交同一种量表返回业务错误；完成两份后须使用新批次。

返回报告沿用 `id/scaleType/totalScore/severity/aiSummary/aiSuggestion/riskLevel/createdAt`，新增：

- `batchId`：本轮标识，旧报告可能为 NULL。
- `batchComplete`：本报告生成时是否已包含两份量表。
- `riskReason`：生成时的规则依据，旧报告可能为 NULL。
- `sources`：本报告生成时参与评级的记录，包含 `id/scaleType/totalScore/severity/createdAt`。

<a id="fix-validation--恢复筛查批次"></a>

#### 恢复筛查批次

`GET /api/scale/batch/{batchId}` 返回 `{batchId, records, complete}`，只查询登录用户的记录。没有本用户作答的 UUID 返回空 `records`。客户端保存的是批次标识，完成状态以服务端响应为准。

<a id="fix-validation--报告分页"></a>

#### 报告分页

`GET /api/assessment/list?page=1&size=10` 返回分页对象；页码须至少为 1，每页条数限制为 1-50。`GET /api/assessment/{id}` 仍限制为本人报告。

<a id="fix-validation--聊天历史"></a>

#### 聊天历史

`GET /api/chat/history?page=1&size=20` 从最新一页开始，每页内部为时间升序。继续加载使用 `beforeId`：

`GET /api/chat/history?size=20&beforeId=123`

只返回 ID 小于游标的最近一页；有游标时不使用 OFFSET。`page` 保留给旧客户端，游标方式可避免加载期间新消息造成重复。

<a id="fix-validation--退出与撤回"></a>

#### 退出与撤回

前端调用既有 `POST /api/auth/logout` 和 `POST /api/consent/withdraw`。撤回后新的受限接口返回业务码 `1001`。`DELETE /api/chat/history` 保留本人删除能力，危机资源页也仍可访问。

<a id="fix-validation--验证"></a>

### 验证

后端回归测试覆盖批次和用户过滤、重复提交、报告依据保存、危机优先、聊天排序和游标、撤回同意后停止处理、本人报告权限及分页范围。

```bash
mvn -pl backend test
cd frontend
npm run build
npm test
```

测试使用虚构数据；软件测试结果不代表量表或预警策略已经获得临床验证。数据库迁移和接口联调使用本机隔离实例，既有业务数据库和真实模型不参与验证。

前端测试用已有 Vue 编译器执行组件的真实 `script setup` 和 Pinia Store，仅替换 API、路由和消息提示边界；覆盖分页响应、乱序返回、服务端退出确认、退出失败、求助资源入口、同批次连续提交、危机优先展示、批次恢复、提交期间的操作限制、聊天前置和撤回失败。它验证状态流程，不替代真实浏览器布局检查。

<a id="fix-validation--本次执行结果-2026-10-08"></a>

#### 本次执行结果（2026-10-08）

- 后端 37 项测试通过（ChatServiceTest 4 + RiskEngineTest 12 + ChatHistoryTest 6 + AssessmentServiceTest 4 + ScaleServiceTest 11），Maven `package` 成功。
- 前端 10 项状态测试通过，`npm run build` 成功；构建仍提示已有大体积资源包。
- 本机隔离 MySQL 8.0 和真实后端完成 30 项接口检查：批次合并与隔离、报告依据快照、分页、跨用户权限、危机提示、聊天游标、撤回、删除和 Cookie 退出均通过。模型使用 Mock。
- 增量迁移在含旧版记录的隔离数据库执行成功；原总分、报告等级和内容保留，新增历史字段保持 NULL。未迁移现有业务数据库。
- 浏览器控制工具两次启动失败，未完成真实浏览器视觉及交互验收。

<a id="post-fix-review"></a>

## 项目修复后综合审视报告

> **项目名称：** 学生心理状态辅助筛查与预警系统
> **审查日期：** 2026-09-28
> **审查范围：** 全量源代码（后端 52 个 Java 文件 + 前端 14 个 Vue/JS 文件 + 测试 2 个文件）

> **历史记录说明（2026-10-15）：** 下文保留原审查及补充记录，文件数量、问题清单和“12/13”仅对应当时选定的范围，不代表当前项目的总完成度，也不代表附件目标设计已经完成。

<a id="post-fix-review--后续实施状态-2026-10-23"></a>

### 后续实施状态（2026-10-23）

2026-10-23 已重新复核 A03，38 项隔离检查及新增、审核、启用、修订停用、历史留痕的实际浏览器流程通过，并修正保存期间仍可输入而丢失后续修改的问题。S05 已有实现；随后 A04 资源维护及 S06 目录联动完成 40 项隔离检查和浏览器核对。下文保留各自验收日期；2026-10-22 前置业务库迁移记录保留，当时新增 A04 迁移尚未执行，该次未连接或修改业务库；2026-10-27 后续完成本机业务库迁移，见 [求助资源](../modules-admin.md#help-resources--数据库与升级)。

[初筛与版本化报告](../modules-student.md#screening-report)已实施（S03/S04，补充 S01），43 项独立数据库／接口验收通过。默认不共享、补充信息可不愿回答、独立安全关注及复核、旧报告不重算已验证；[T03 摘要](../modules-teacher.md#teacher-results)已于 2026-10-18 实施，[T04 预警依据](../modules-teacher.md#teacher-alerts)已随后实施并完成 42 项隔离验收与浏览器核对，[T05 复核建议](../modules-teacher.md#teacher-review)已于 2026-10-22 实施并通过 39 项隔离检查与浏览器核对；随后 [T06 任务统计](../modules-teacher.md#task-statistics)完成 35 项隔离检查及浏览器核对，[A03 知识内容](../modules-admin.md#knowledge-management)完成 38 项隔离检查与列表页浏览器核对。

- [A01 账号管理](../modules-admin.md#account-management)已实现；[A02 班级与师生关系](../modules-admin.md#class-management)已完成修正和隔离验收，相关决策见 ADR-009/010。
- [T01 教师名单与数据授权](../modules-teacher.md#teacher-access)已补充按当前负责关系过滤、审核重新授权和管理员入口收敛，相关决策见 ADR-011。
- [S02/T02 教师筛查任务](../modules-teacher.md#screening-tasks)已实施教师发布、名单快照和固定个人轮次，取消自主筛查并强制服务端截止，相关决策见 ADR-012；另有 34 项隔离验收。
- 最近一次整体联调（2026-10-26 至 10-27）：后端 207 项、前端 86 项测试与构建通过；13 份模块脚本 505 项及跨模块 45 项通过，三角色浏览器联调和任务列表修复见 [整体联调验收](../overall-acceptance.md)。A05 原模块 41 项记录见 [操作日志](../modules-admin.md#audit-logs--验证)。
- 学生初筛分类与独立安全标记、T05 复核、T06 统计、A03 内容维护及 [S05 知识查询](../modules-student.md#knowledge-query)已有实现；[A04/S06 求助目录](../modules-admin.md#help-resources)已联动，[A05 日志查询](../modules-admin.md#audit-logs)已随后完成，17 项软件用例均有模块实施记录；本机业务库 A04 迁移已完成；真实资料核对及医学有效性仍需独立完成。旧审查中的“已修复”不能用于证明全部目标已完成。
- 当前进度、迁移顺序和模块文档入口统一见 [README](../../README.md)。本次仅运行隔离环境。

---

2026-10-18 的 T03 另完成 36 项隔离接口／数据库检查及浏览器核对，不新增迁移，现有业务库未升级；T03 证据见 [教师结果](../modules-teacher.md#teacher-results--验证)，T04 证据见 [教师预警](../modules-teacher.md#teacher-alerts--验证)，T05 证据见 [复核建议](../modules-teacher.md#teacher-review--验证)，T06 证据见 [任务统计](../modules-teacher.md#task-statistics--数据库与验证)，最新 A03 证据见 [知识内容](../modules-admin.md#knowledge-management--验证)。

<a id="post-fix-review--一-修复前后对比"></a>

### 一、修复前后对比

<a id="post-fix-review--修复前问题清单-13-项"></a>

#### 修复前问题清单（13 项）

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

<a id="post-fix-review--二-修复验证"></a>

### 二、修复验证

<a id="post-fix-review--2-1-w1-聊天历史过滤-bug"></a>

#### 2.1 W1: 聊天历史过滤 Bug ✅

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

<a id="post-fix-review--2-2-w2-单元测试"></a>

#### 2.2 W2: 单元测试 ✅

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

<a id="post-fix-review--2-3-w3-聊天记录加密"></a>

#### 2.3 W3: 聊天记录加密 ✅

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

<a id="post-fix-review--2-4-w5-jwt-cookie"></a>

#### 2.4 W5: JWT Cookie ✅

**修复前：** Token 存储在 localStorage，XSS 可窃取

**修复后：**
- `AuthController.login()` — 设置 httpOnly + Secure + SameSite=Lax Cookie
- `AuthInterceptor.resolveToken()` — 优先从 Cookie 读取，回退到 Header
- `request.js` — `withCredentials: true` 自动携带 Cookie
- `AuthController.logout()` — 清除 Cookie

---

<a id="post-fix-review--2-5-w6-风险去重优化"></a>

#### 2.5 W6: 风险去重优化 ✅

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

<a id="post-fix-review--2-6-w7-角色扩展"></a>

#### 2.6 W7: 角色扩展 ✅

**新增角色：** `COUNSELOR("心理咨询师")`

**默认账号：** counselor / counselor123

**角色体系：**
- `STUDENT` — 学生端功能
- `COUNSELOR` — 心理咨询与风险审核
- `ADMIN` — 系统管理与配置

---

<a id="post-fix-review--2-7-w8-分页"></a>

#### 2.7 W8: 分页 ✅

**实现：** MyBatis-Plus `PaginationInnerInterceptor`

**配置：** `MybatisPlusConfig.java` 注册分页拦截器

**接口变更：** `GET /api/assessment/list?page=1&size=10`

**返回格式：** `Page<AssessmentVO>` 包含 total/current/size/records

---

<a id="post-fix-review--2-8-w9-审计日志"></a>

#### 2.8 W9: 审计日志 ✅

**实现：** AOP 切面 `AuditLogAspect.java`

**注解：** `@AuditLog(action = "操作描述")`

**已标注的操作：**
- `AuthController.login()` — "用户登录"
- `AuthController.logout()` — "用户登出"
- `RiskRecordController.review()` — "风险审核"

**记录字段：** userId, action, detail, ip, createdAt

---

<a id="post-fix-review--2-9-w12-输入校验与限流"></a>

#### 2.9 W12: 输入校验与限流 ✅

**校验：** `ChatSendRequest.content` — `@Size(max = 2000)`

**限流：** `RateLimiter.java` — 令牌桶算法，每用户每分钟 20 次

**错误码：** `RATE_LIMITED(1005, "请求过于频繁，请稍后再试")`

---

<a id="post-fix-review--2-10-w13-同意撤回"></a>

#### 2.10 W13: 同意撤回 ✅

**新增接口：** `POST /api/consent/withdraw`

**逻辑：** 插入 agreed=false 的记录，`hasAgreed()` 返回 false

---

<a id="post-fix-review--三-新增文件清单"></a>

### 三、新增文件清单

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

<a id="post-fix-review--四-修改文件清单"></a>

### 四、修改文件清单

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

<a id="post-fix-review--五-剩余风险"></a>

### 五、剩余风险

<a id="post-fix-review--5-1-w4-预警无通知-待实现"></a>

#### 5.1 W4: 预警无通知（待实现）

**当前状态：** 风险记录生成后无通知机制

**建议方案：**
1. 站内信（MVP）— 新增 `notification` 表 + 轮询 API
2. 邮件通知 — 集成 Spring Mail + SMTP 配置
3. 短信通知 — 集成阿里云/腾讯云 SMS（危机升级场景）

<a id="post-fix-review--5-2-w10-技术栈-eol-已完成"></a>

#### 5.2 W10: 技术栈 EOL（✅ 已完成）

**当前状态：** 已升级至 Spring Boot 3.2 + Java 17（LTS），javax → jakarta 命名空间迁移已完成。

---

<a id="post-fix-review--六-新发现的问题"></a>

### 六、新发现的问题

<a id="post-fix-review--6-1-加密密钥派生方式"></a>

#### 6.1 加密密钥派生方式

**当前：** 从 JWT_SECRET 派生 AES 密钥

**风险：** JWT_SECRET 轮换会导致历史聊天记录无法解密

**建议：** 使用独立的 `ENCRYPTION_KEY` 环境变量

<a id="post-fix-review--6-2-限流器内存存储"></a>

#### 6.2 限流器内存存储

**当前：** `RateLimiter` 使用 `ConcurrentHashMap` 内存存储

**风险：** 多实例部署时限流不共享；重启后状态丢失

**建议：** 生产环境使用 Redis + Lua 脚本实现分布式限流

<a id="post-fix-review--6-3-审计日志性能"></a>

#### 6.3 审计日志性能

**当前：** 同步写入数据库

**风险：** 高频操作时影响响应性能

**建议：** 使用异步写入或消息队列缓冲

---

<a id="post-fix-review--七-综合评分"></a>

### 七、综合评分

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

<a id="post-fix-review--八-后续建议"></a>

### 八、后续建议

<a id="post-fix-review--短期-1-2-周"></a>

#### 短期（1-2 周）
1. 独立的加密密钥 `ENCRYPTION_KEY`
2. 前端分页 UI 组件
3. 站内通知系统

<a id="post-fix-review--中期-1-2-月"></a>

#### 中期（1-2 月）
1. Redis 分布式限流
2. 异步审计日志
3. 邮件通知集成

<a id="post-fix-review--长期-3-6-月"></a>

#### 长期（3-6 月）
1. Spring Security 替代手写拦截器
2. 数据保留策略与自动清理
3. 多因素认证（MFA）

---

<a id="post-fix-review--安全加固记录-2026-09-30-github-上传前安全审计"></a>

### 安全加固记录（2026-09-30）— GitHub 上传前安全审计

> 本次修复针对 GitHub 公开仓库上传前的安全审查发现的问题。

<a id="post-fix-review--修复内容"></a>

#### 修复内容

1. **API Key 脱敏** — `docs/grill-report.md` 中的火山方舟 API Key 已替换为占位符
2. **默认密码可配置** — `DataInitializer.java` 支持通过环境变量设置默认账号密码
3. **登录页清理** — `Login.vue` 移除明文测试账号展示
4. **数据库密码校验** — `StartupConfigValidator` 新增 DB_PASSWORD 非空及弱密码校验
5. **配置文件加固** — `application.yml` 移除 DB_PASSWORD 和 DOUBAO_ENDPOINT 的硬编码默认值
6. **.gitignore 完善** — `.idea/` 目录整体忽略
7. **文档更新** — `README.md` 和 `.env.example` 同步更新安全说明

<a id="post-fix-review--审计结论"></a>

#### 审计结论

- ✅ `.env` 文件未被 git 追踪，真实密钥不会泄露
- ✅ 代码中无硬编码的 API Key、JWT Secret 或加密密钥
- ✅ 默认账号密码可通过环境变量覆盖
- ✅ 启动时强制校验所有敏感配置项
- ⚠️ 默认密码（admin123/student123/counselor123）仍在源码中作为 fallback，生产环境必须通过环境变量覆盖
