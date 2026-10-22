# 六项流程缺陷修复与验证说明

适用范围：课程设计／毕业设计演示，2026-10-08。批次规则由用户确认，技术决策见 ADR-007/008。

## 后续模块更新（2026-10-22）

[初筛与版本化报告](screening-report.md)已实施（S03/S04，补充 S01），43 项独立数据库／接口验收通过。默认不共享、补充信息可不愿回答、独立安全关注及复核、旧报告不重算已验证；[T03 摘要](teacher-results.md)已于 2026-10-18 实施，[T04 预警依据](teacher-alerts.md)已随后实施并完成 42 项隔离验收与浏览器核对，[T05 复核建议](teacher-review.md)已于 2026-10-22 实施并通过 39 项隔离检查与浏览器核对；随后 [T06 任务统计](task-statistics.md)完成 35 项隔离检查及浏览器核对，[A03 知识内容](knowledge-management.md)完成 38 项隔离检查与列表页浏览器核对。

本文保留 2026-10-08 的流程修复与当时验证结果。后续 [A01 账号管理](account-management.md)、[A02 班级关系](class-management.md)和 [T01 教师名单与数据授权](teacher-access.md)已补充实现；当前总进度见 [README](../README.md#当前实施进度2026-10-22)。

最近一次全量回归为后端 168 项、前端 68 项测试通过，前后端构建成功；本次执行证据见 [知识内容验证](knowledge-management.md#验证)，T06 的 35 项隔离检查保留历史记录，早期授权记录见 [教师授权验证](teacher-access.md#升级与验证)。A02 历史验收保留 38 项隔离检查及浏览器记录。下文旧测试数量和浏览器工具失败记录只代表 2026-10-08 的那次验证。

已有库升级须按实际版本补齐筛查批次、A01 账号、A02 班级、T05 复核和 A03 知识内容迁移；新库使用最新 `schema.sql`。教师授权模块复用这些表，没有新增迁移；现有业务数据库尚未执行本轮升级。S02/T02 任务已实施，追加 `20261016_screening_tasks.sql` 迁移，删除自主筛查，采用发布名单固定轮次和服务端截止。任务模块新增 34 项隔离验收，见 [任务验证](screening-tasks.md#升级与验证)。学生目标分类和安全标记已由初筛与报告模块补充；教师摘要已由 T03 补充，按任务统计已由 T06 补充，知识内容维护已由 A03 补充。

2026-10-18 的 T03 另完成 36 项隔离接口／数据库检查及浏览器核对，不新增迁移，现有业务库未升级；T03 证据见 [教师结果](teacher-results.md#验证)，T04 证据见 [教师预警](teacher-alerts.md#验证)，T05 证据见 [复核建议](teacher-review.md#验证)，T06 证据见 [任务统计](task-statistics.md#数据库与验证)，最新 A03 证据见 [知识内容](knowledge-management.md#验证)。

## 行为约定

| 场景       | 修复后的行为                                                                                         |
|------------|------------------------------------------------------------------------------------------------------|
| 报告历史   | 按后端分页对象的 `records/current/total` 渲染，支持翻页和查看具体报告                                |
| 退出登录   | 调用后端清除 HttpOnly Cookie，成功后清理页面状态；失败保留状态并提示                                 |
| 聊天上下文 | 取当前消息之前最近 20 条历史，再按时间顺序传给模型                                                   |
| 聊天记录   | 首次显示最近一页；按最早已加载记录的 ID 加载更早记录，避免新消息挤动页码                             |
| 撤回同意   | 学生端有入口；新的聊天发送、历史读取和量表提交由服务端拒绝；原数据不自动删除                         |
| 综合报告   | 仅合并同一用户、同一批次的 PHQ-9 与 GAD-7；缺少一份时提示本轮未完成                                  |
| 危机项     | 使用现有配置阈值，由规则引擎判断；固定求助提示覆盖模型和低总分模板，包括危机来自本轮另一份量表的情形 |

## 数据库迁移

新数据库执行 `backend/src/main/resources/db/schema.sql`。已有数据库先备份，再执行一次 `backend/src/main/resources/db/migrations/20261008_screening_batch.sql`。

迁移新增 `scale_record.batch_id`、同一用户同批次同量表的唯一索引、`assessment.other_scale_record_id` 和 `assessment.risk_reason`。旧记录的新增字段保持 NULL，既有作答、报告和预警不删除、不重新分级。

迁移脚本不是重复执行脚本，也不会在应用启动时自动执行。应在停止旧版应用后完成迁移，再一起启动新前后端。

## 接口变更

### 提交量表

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

### 恢复筛查批次

`GET /api/scale/batch/{batchId}` 返回 `{batchId, records, complete}`，只查询登录用户的记录。没有本用户作答的 UUID 返回空 `records`。客户端保存的是批次标识，完成状态以服务端响应为准。

### 报告分页

`GET /api/assessment/list?page=1&size=10` 返回分页对象；页码须至少为 1，每页条数限制为 1-50。`GET /api/assessment/{id}` 仍限制为本人报告。

### 聊天历史

`GET /api/chat/history?page=1&size=20` 从最新一页开始，每页内部为时间升序。继续加载使用 `beforeId`：

`GET /api/chat/history?size=20&beforeId=123`

只返回 ID 小于游标的最近一页；有游标时不使用 OFFSET。`page` 保留给旧客户端，游标方式可避免加载期间新消息造成重复。

### 退出与撤回

前端调用既有 `POST /api/auth/logout` 和 `POST /api/consent/withdraw`。撤回后新的受限接口返回业务码 `1001`。`DELETE /api/chat/history` 保留本人删除能力，危机资源页也仍可访问。

## 验证

后端回归测试覆盖批次和用户过滤、重复提交、报告依据保存、危机优先、聊天排序和游标、撤回同意后停止处理、本人报告权限及分页范围。

```bash
mvn -pl backend test
cd frontend
npm run build
npm test
```

测试使用虚构数据；软件测试结果不代表量表或预警策略已经获得临床验证。数据库迁移和接口联调使用本机隔离实例，既有业务数据库和真实模型不参与验证。

前端测试用已有 Vue 编译器执行组件的真实 `script setup` 和 Pinia Store，仅替换 API、路由和消息提示边界；覆盖分页响应、乱序返回、服务端退出确认、退出失败、求助资源入口、同批次连续提交、危机优先展示、批次恢复、提交期间的操作限制、聊天前置和撤回失败。它验证状态流程，不替代真实浏览器布局检查。

### 本次执行结果（2026-10-08）

- 后端 37 项测试通过（ChatServiceTest 4 + RiskEngineTest 12 + ChatHistoryTest 6 + AssessmentServiceTest 4 + ScaleServiceTest 11），Maven `package` 成功。
- 前端 10 项状态测试通过，`npm run build` 成功；构建仍提示已有大体积资源包。
- 本机隔离 MySQL 8.0 和真实后端完成 30 项接口检查：批次合并与隔离、报告依据快照、分页、跨用户权限、危机提示、聊天游标、撤回、删除和 Cookie 退出均通过。模型使用 Mock。
- 增量迁移在含旧版记录的隔离数据库执行成功；原总分、报告等级和内容保留，新增历史字段保持 NULL。未迁移现有业务数据库。
- 浏览器控制工具两次启动失败，未完成真实浏览器视觉及交互验收。
