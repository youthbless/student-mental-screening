# 管理端

管理员维护账号、班级、知识和求助资源，并查看管理与认证日志。账号和班级页面显示管理所需的真实姓名。完整筛查报告、聊天和教师预警由相应业务角色访问。

分页默认第 1 页、每页 10 条，接口通常允许 1–50 条。未登录返回 401，角色不符返回 403。

<a name="account-management"></a>

## A01 账号和角色

支持创建、启停、分配角色和重置密码。学生必须有唯一学号。系统保留至少一名启用管理员。实际启停、改角色或重置密码会使已有登录失效。角色变更保留用户 ID、学号和历史记录。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/admin/users` | 按关键字、角色和启停分页 |
| `POST /api/admin/users` | 创建账号，学生另填 `studentNo` |
| `PUT /api/admin/users/{id}/status` | 写入 `enabled` |
| `PUT /api/admin/users/{id}/role` | 写入 `role`，首次转学生时附学号 |
| `POST /api/admin/users/{id}/password` | 重置密码 |

密码为 8–64 字符，最多 72 个 UTF-8 字节。登录按连接对端 IP 每分钟最多 30 次，成功和失败都计入。注册默认关闭，开启后单独按连接地址限流。代理后用户可能共用额度，计数在单进程内有效。

<a name="account-management--验证"></a>

复现用 [账号验证脚本](../backend/src/test/scripts/verify-account-management.py) 和[空库账号脚本](../backend/src/test/scripts/verify-initial-accounts.py)。

<a name="class-management"></a>

## A02 班级和归属

每班一位负责教师，每位学生最多一个当前班级。只把启用学生加入新班。停用学生可留在原班，也可移出。教师停用或改角色前先改派所负责班级，在班学生改角色前先移出。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/admin/classes` · `POST /api/admin/classes` | 查班级或建班 |
| `PUT /api/admin/classes/{id}` · `DELETE /api/admin/classes/{id}` | 改班级或删除未被引用的空班 |
| `GET /api/admin/classes/students` | 查可分配的学生 |
| `GET /api/admin/classes/{id}/students` | 查本班成员 |
| `PUT /api/admin/classes/{id}/students/{studentId}` | 分配或移班，带 `expectedClassId` |
| `DELETE /api/admin/classes/{id}/students/{studentId}` | 移出本班 |

原归属与提交值不同返回 409。移班或移出保留账号与历史数据。变更和审计一起保存。

<a name="class-management--验证与复现"></a>

复现用 [班级验证脚本](../backend/src/test/scripts/verify-class-management.py)。

<a name="knowledge-management"></a>

## A03 知识条目

流程是新增草稿、登记当前版本的专业审核、显式启用。正文、来源或适用范围修订会创建新版本并下架。系统保留旧版和审核记录。审核登记只记录外部审核人、日期和依据，资质与结论由实际审核方确认。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/admin/knowledge` · `POST /api/admin/knowledge` | 查当前版本或新增停用草稿 |
| `GET /api/admin/knowledge/{id}` · `PUT /api/admin/knowledge/{id}` | 读详情或创建新版本 |
| `POST /api/admin/knowledge/{id}/review` | 登记当前版本的审核 |
| `PUT /api/admin/knowledge/{id}/status` | 启用或停用 |
| `GET /api/admin/knowledge/{id}/versions` | 查看版本历史 |

修订、审核和启停共用 `expectedRevision`。冲突返回 409，先重新读取再确认。学生只看到当前启用且审核登记完整的版本。

<a name="knowledge-management--验证"></a>

复现用 [知识管理验证脚本](../backend/src/test/scripts/verify-knowledge-management.py)。

<a name="help-resources"></a>

## A04、S06 求助目录

新增资源默认停用。核对联系方式和适用范围后，填写 `verificationBasis`、`verifiedOn` 并启用。修订会停用资源并清掉核对。重新启用须重新核对。修改和启停都带 `expectedRevision`。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/admin/resources` · `POST /api/admin/resources` | 查目录或新增资源 |
| `GET /api/admin/resources/{id}` · `PUT /api/admin/resources/{id}` | 读详情或修订 |
| `PUT /api/admin/resources/{id}/status` | 启用或停用 |
| `GET /api/student/resources` | 学生查看可用目录 |

<a name="help-resources--学生读取与固定提示"></a>

学生目录返回 ID、名称、联系方式、说明和核对日期。目录为空或读取失败时继续显示固定紧急提示。学生可在未签署或撤回同意后查看目录。

<a name="help-resources--数据库与升级"></a>
<a name="help-resources--2026-10-27-本机业务库迁移记录"></a>

本机业务库于 2026-10-27 备份并执行 A04 迁移。次日完成有限恢复演练及一项本地资源录入。记录只覆盖本机和当次核对范围。

<a name="help-resources--验证"></a>

复现用 [资源验证脚本](../backend/src/test/scripts/verify-help-resources.py)。

<a name="audit-logs"></a>

## A05 操作日志

只读查询 23 类管理和认证动作。页面显示时间、原操作者 ID、当前账号资料、动作和安全摘要。可按操作者、动作、日期筛选。教师任务和复核、原始详情、IP 和学生正文不在查询结果中。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/admin/audit-logs` | 分页。可选 `operatorId`、`operatorKeyword`、`action`、`startDate`、`endDate` |
| `GET /api/admin/audit-logs/actions` | 读取可选动作 |

起止日期包含当天，账号不存在时保留日志并标记。新认证日志只记录成功事件。管理变更与审计在同一事务保存。

<a name="audit-logs--验证"></a>

复现用 [日志验证脚本](../backend/src/test/scripts/verify-audit-logs.py)。旧库升级统一见[部署核对](deployment-readiness.md#数据库升级)。
