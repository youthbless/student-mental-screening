# A02 班级与师生关系

> 2026-10-22 后续状态：[T05 复核建议](teacher-review.md)与 [T06 任务分类统计](task-statistics.md)已实施并完成隔离验收；统计沿用 T03 当前范围，未知依据及未完成单列，旧日期及数量保持当时记录。

> 2026-10-18 后续状态：[T03 教师本次结果摘要](teacher-results.md)和 [T04 预警与触发依据](teacher-alerts.md)已实施并通过隔离验收；T04 按学生当前负责关系交接预警，T03 保留任务与学生双重范围。本文下方保留原模块日期及当时验证口径，当时 T05 完整复核和 T06 分类统计仍待完成，T05 后续进展见页首。

> 后续状态：同日 [初筛与报告模块](screening-report.md)已补充新版学生规则、2.0 同意与任务共享；本文原模块范围和验证数量保留当时记录。

2026-10-15 完成本模块已有代码的检查、修正及隔离验收，对应附件目标设计 A02。主要管理功能在本轮开始前已经存在；本轮补齐真实数据库与浏览器验证，修正教师搜索长度约束，并记录迁移及模块边界。决策见 [ADR-010](adr.md)。

## 功能与边界

管理员登录后进入“班级与师生关系”，可分页搜索班级、创建或编辑班级、改派负责教师、查看成员、添加或移入学生、移出学生及删除空班级。

- 单层班级，每班一名负责教师；同一教师可负责多个班级。班级名称去除首尾空白后须为 1–80 个字符，名称唯一。
- 负责教师必须是启用的 `COUNSELOR` 账号。选择器按姓名或用户名远程搜索，最多 50 个字符，过长时提示缩短，不发送接口不接受的请求。
- 每名学生最多归属一个班级。候选列表包含所有启用学生，并显示其当前班级；已在目标班级的学生不能重复加入，其他班学生移入前需确认。
- 移班提交 `expectedClassId`：未分班时为 `null`，已有班级时为调用方看到的班级 ID。服务端拒绝覆盖已经变化的归属，返回业务码 409；旧班级发起的过期移出同样被拒绝。
- 停用学生保留原归属，成员列表显示其停用状态，允许移出但不能新分配或移班。在班学生改成教师或管理员前须先移出。
- 仍负责班级的教师不能停用或转成其他角色，必须先改派全部班级。空班也需要一名有效负责教师。
- 班级改名或改派教师不更换班级 ID；移班不更换学生 ID。移出或删除空班不删除账号、量表、报告或聊天数据。
- 成功写入同时记录审计；无变化的保存不重复记日志。审计失败时业务写入一起回滚。
- 列表默认每页 10 条，后端上限 50 条；班级和学生搜索最多 80 个字符，按字面匹配 `%`、`_` 和反斜杠。

本模块不包括院系年级、多层班级、批量导入、历史归属管理和任务发布。2026-10-15 验收时尚未实现的教师名单与筛查数据授权，已于 2026-10-16 在 [T01 授权模块](teacher-access.md) 补充：旧预警及统计按当前教师负责关系过滤，管理员职责收敛。按任务的本轮结果与分类统计仍需后续实现。

## 接口

全部接口要求当前启用的管理员身份，使用既有 Cookie 或 Bearer 认证，返回 `{code,message,data}`。教师或学生直接调用也返回 403。

| 方法与路径 | 参数或请求体 | 结果 |
| --- | --- | --- |
| `GET /api/admin/classes` | `page=1`、`size=10`、可选 `keyword` | 班级分页，含负责教师和当前学生数 |
| `POST /api/admin/classes` | `{className, teacherId}` | 新班级 |
| `PUT /api/admin/classes/{id}` | `{className, teacherId}` | 更新后的班级 |
| `DELETE /api/admin/classes/{id}` | 无 | 仅可删除未被引用的空班级 |
| `GET /api/admin/classes/students` | 分页、可选 `keyword` | 启用学生及各自当前归属 |
| `GET /api/admin/classes/{id}/students` | 分页、可选 `keyword` | 本班成员，含停用学生 |
| `PUT /api/admin/classes/{id}/students/{studentId}` | `{expectedClassId: null}` 或 `{expectedClassId: 原班级ID}` | 分配或移班成功，`data=null` |
| `DELETE /api/admin/classes/{id}/students/{studentId}` | 无 | 移出成功，`data=null` |

未登录为 401，无角色权限为 403，目标不存在为 404，归属过期为 409；不合法的名称、教师、学生、页码或关系操作为 400。业务码以响应 JSON 的 `code` 为准。成员接口只返回账号标识、姓名、学号、启停与班级字段，不返回联系方式、密码、会话版本、报告或聊天内容。

## 数据库升级

新库执行最新 `backend/src/main/resources/db/schema.sql`。已有库先完成 A01 账号迁移，备份数据、停止旧应用、核对实际连接的数据库，再执行：

```powershell
mysql -uroot -p -e "source backend/src/main/resources/db/migrations/20261014_class_relationships.sql"
```

迁移只创建 `school_class` 与 `class_student`，不自动分配旧学生。两条 DDL 分别提交，中断后可重跑补建缺失表；`IF NOT EXISTS` 不会修复已有同名但结构错误的表，必须核对：

```sql
SHOW CREATE TABLE student_mental.school_class;
SHOW CREATE TABLE student_mental.class_student;
```

确认学生 ID 是 `class_student` 的主键、班级名称有唯一索引、三个外键齐全后再启动新后端。A02 账号联动依赖这两张表，不能仅更新应用而漏迁移。本轮未执行现有业务数据库升级。

## 验证与复现

```powershell
mvn -o -pl backend package
cd frontend
npm test
npm run build
cd ..
python -X utf8 backend/src/test/scripts/verify-class-management.py
```

需要本机 MySQL 8、JDK 17、Python bcrypt，以及已打包的后端。Maven 如不在 PATH，可使用本机已有 Maven。脚本支持与 A01 相同的 `SMS_TEST_MYSQL_HOME` 和 `SMS_TEST_JAVA_HOME`，复用 A01 客户端辅助函数，但不运行 A01 的测试流程。

脚本只在 `backend/target/class-management-verification/<时间>/mysql-data` 新建数据库，使用 13317 / 18082 端口；每次写入前核对 `@@datadir`，不读取项目 `.env`，采用虚构账号、独立测试密钥与 Mock 模型。结束时关闭测试服务，保留结果与日志；日志不包含现有业务数据。

追加 `--serve` 可在验收通过后将前端构建产物与测试 API 以同源方式提供到 `http://127.0.0.1:15174`，最多保留十分钟，便于浏览器复核。在当次输出目录创建 `STOP` 文件可提前关闭。测试账号只用于这个隔离库，见脚本输出，不是业务账号。

2026-10-15 验证证据：

- 后端 79 项测试通过，打包成功，其中已有 A02 服务测试 14 项、关系保护测试 5 项。
- 前端修正后 23 项流程测试通过，生产构建成功；新增教师搜索 50/51 字符边界及旧响应失效回归测试。构建仍有既有依赖包超过 500 kB 的提示。
- 独立 MySQL 8.0.26 与真实后端完成 38 项检查：旧库迁移、新旧表结构一致、外键、重复迁移、权限、分页、特殊字符搜索、角色与启停联动、并发移班、审计失败回滚、历史数据保留均通过。
- 接口结果保存在 `backend/target/class-management-verification/20261015-204721/result.json`。
- 实际浏览器已验证创建、必填校验、编辑回填、重名失败保留表单、修改保存、成员列表、取消移班与确认移班后的归属和人数刷新；重新构建后确认长教师搜索出现明确提示。浏览器仅操作独立测试库，最终截图为 `backend/target/class-management-verification/20261015-204721/class-members.jpg`。
- 首次沙箱内验收因本机端口连接被拒绝而中止；随后在获准的沙箱外完成上述隔离检查。前端构建与 Mockito 测试也需要沙箱外执行，未修改项目来绕开环境权限。

自动测试和单一浏览器检查不能代表所有分辨率、浏览器兼容性或全部后续用例已经完成。

2026-10-16 后续更新：[教师筛查任务](screening-tasks.md)已实施，删除学生自主筛查，新增任务／名单迁移与服务端截止检查；本文原模块验证数量保留当时记录。

2026-10-16 后续更新：[初筛与版本化报告](screening-report.md)已补充可选信息、逐任务摘要授权与 2.0 同意，新增 `20261016_screening_report.sql`；学生分类及独立安全提示已实施，教师新摘要和按任务分类统计仍待后续模块。本文原模块数量保留历史记录。
