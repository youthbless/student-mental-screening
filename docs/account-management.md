# A01 账号与角色管理

**2026-10-28 登录边界修正：**登录前拒绝 UTF-8 超过 72 字节的密码，避免 BCrypt 忽略超长部分；错误仍使用统一登录失败响应。真实密码不被记录或检查。历史上若存在超限密码，其完整密码升级后不能登录，需要通过账号管理流程安全重置；不自动修改已有账号或密码。相关单元测试及[独立数据库验收](../backend/target/initial-account-verification/20261028-101133/result.json)通过，验证 72 字节密码可登录、在其后添加字符被拒绝。

**2026-10-28 注册限流修正：**注册默认按 servlet 提供的直接连接地址计数，不直接信任客户端提交的 `X-Forwarded-For`／`X-Real-IP`；无法获取地址时拒绝注册。独立数据库测试从同一连接变换转发头，前 5 次虚构注册成功，第 6 次返回限流，见[10 项结果](../backend/target/initial-account-verification/20261028-101457/result.json)；修正前该断言未通过。本机制是单进程内存计数，进程重启后清空，多实例不共享。经反向代理时多个用户可能共享代理地址和额度；如需识别真实客户端，须在目标环境配置和验证可信代理边界，不应盲目信任转发头。本次未修改业务库。

**2026-10-28 登录限流：**按直接连接地址实施固定窗口，每分钟最多 30 次登录请求，成功、失败和不存在账号均计数，超过时返回 `1005`；不按用户名锁定账号。并发计数由单元测试验证；[独立数据库验收](../backend/target/initial-account-verification/20261028-101941/result.json)覆盖正常登录、变换转发头、超过额度及正确密码同样受限。限制是单进程内存状态，重启清空、多实例不共享；同一代理或共享网络上的用户可能相互影响。实际部署需要结合可信代理、共享限流和现场负载另行设计，不应将本地演示规则当作完整防护。本次未修改业务库。

本轮后端全量测试 221 项通过；[跨模块联调](../backend/target/end-to-end-verification/20261028-102130/result.json) 45 项和[教师统计](../backend/target/task-statistics-verification/20261028-102128/result.json) 35 项通过，使用独立数据库、虚构账号和 Mock。首次全量测试因审计测试反射引用旧登录方法签名而失败，更新测试签名后重跑通过；未将首轮失败计为通过。

> 2026-10-22 后续状态：[T05 复核建议](teacher-review.md)与 [T06 任务分类统计](task-statistics.md)已实施并完成隔离验收；统计沿用 T03 当前范围，未知依据及未完成单列，旧日期及数量保持当时记录。

> 2026-10-18 后续状态：[T03 教师本次结果摘要](teacher-results.md)和 [T04 预警与触发依据](teacher-alerts.md)已实施并通过隔离验收；T04 按学生当前负责关系交接预警，T03 保留任务与学生双重范围。本文下方保留原模块日期及当时验证口径，当时 T05 完整复核和 T06 分类统计仍待完成，T05 后续进展见页首。

> 后续状态：同日 [初筛与报告模块](screening-report.md)已补充新版学生规则、2.0 同意与任务共享；本文原模块范围和验证数量保留当时记录。

本模块于 2026-10-14 实施，对应设计文档 A01。用户要求一次改一个模块，本轮只实现账号维护及必要鉴权、审计和迁移。决策见 [ADR-009](adr.md)。

## 使用与行为

管理员登录后进入“账号管理”，可按用户名、姓名、学号、角色和启停状态分页查询，创建账号、分配角色、启停账号或重置密码。每页默认 10 条，上限 50 条。

- 固定角色为学生、教师和管理员；内部值为 `STUDENT / COUNSELOR / ADMIN`。学生自助注册默认关闭，仅当 `SMS_REGISTRATION_ENABLED=true` 时开放，且不能指定教师或管理员角色。管理员创建账号不受该开关影响。
- 创建账号时设置初始密码，新账号默认启用；学生必须填写唯一学号。密码为 8–64 个字符，UTF-8 不超过 BCrypt 支持的 72 字节。
- 用户 ID、既有学号和历史数据不因角色变更而重建或删除。首次转成学生时须补录学号。
- 停用、重新启用、密码重置或实际角色变更使该账号既有登录失效；重新启用需要重新登录，旧会话不会恢复。无变化的启停或角色保存不撤销登录。用户自行登出也会把 `tokenVersion` 加一，并清除 httpOnly Cookie；登录 JSON 不返回 JWT。拦截器仍接受已有的 `Authorization: Bearer`。
- 管理员变更自己的身份或密码后返回登录页。至少保留一个启用的管理员，包括并发操作场景。
- 创建、角色、启停及密码重置均记录操作者、目标 ID、动作和时间。日志不保存密码或令牌，日志写入失败时账号变更一同回滚。
- 账号列表不返回密码哈希、会话版本、报告或聊天。教师和学生直接请求账号管理接口也会被拒绝。

2026-10-16 更新：班级与师生关系已由 [A02](class-management.md) 补充；[教师名单与数据授权](teacher-access.md)已限制当前教师负责范围，管理员不能访问教师名单、预警、审核和统计。负责班级的教师停用或转角色前须先改派全部班级；在班学生改角色前须先移出，停用学生保留归属。任务已由 [S02/T02](screening-tasks.md) 实施；目标分类和完整复核流程仍待实现。账号删除、个人密码自助修改、强制首次修改密码也不在本模块范围。

## 接口

所有接口均需当前启用的管理员身份，使用现有 Cookie 或 Bearer 认证，返回既有 `{code,message,data}` 结构。

| 方法与路径 | 参数 | 结果 |
| --- | --- | --- |
| `GET /api/admin/users` | `page=1`、`size=10`、可选 `keyword/role/enabled` | 分页对象 `records/current/size/total` |
| `POST /api/admin/users` | `username/password/realName/role`；学生必填 `studentNo`，可选 `phone` | 安全账号信息 |
| `PUT /api/admin/users/{id}/status` | `{ "enabled": false }` | 更新后的安全账号信息 |
| `PUT /api/admin/users/{id}/role` | `{ "role": "COUNSELOR" }`；首次转学生时附 `studentNo` | 更新后的安全账号信息 |
| `POST /api/admin/users/{id}/password` | `{ "password": "新的密码" }` | `data=null` |

无有效会话为业务码 401，无角色权限为 403；参数不合法或破坏最后管理员约束为 400，目标不存在为 404，用户名或学号重复分别为 1006/1007。数据库唯一索引竞争导致的创建冲突返回 400。停用账号登录沿用 1003，不区分账号不存在或密码错误。

## 数据库升级

新数据库执行最新 `backend/src/main/resources/db/schema.sql`。已有库先备份，停止旧应用，确认实际连接的数据库，查询：

```sql
SELECT student_no, COUNT(*)
FROM sys_user
WHERE student_no IS NOT NULL
GROUP BY student_no HAVING COUNT(*) > 1;
```

查询应返回空集；如有重复，先核实账号归属后人工修正，不自动删除。随后执行一次：

```powershell
mysql -uroot -p -e "source backend/src/main/resources/db/migrations/20261014_account_management.sql"
```

该脚本以单条 MySQL 8 原子 DDL 添加 `enabled`、`token_version` 和学号唯一索引。重复学号导致失败时不会只添加部分字段。它不是重复执行脚本，应用也不会自动执行。先前筛查批次迁移如尚未执行，仍需按原说明处理；本脚本不替代该迁移。

迁移保留账号、密码、角色和历史数据，已有账号默认为启用、会话版本 0。新后端读取新增字段，必须迁移后再启动；升级前的 JWT 不包含版本，所有用户需要重新登录。本次只操作独立测试数据库，尚未迁移现有业务库。

当前后端还包含 A02 的账号关系保护；完成 A01 迁移后，还必须按 [班级关系数据库升级](class-management.md#数据库升级)补建两张关系表，再启动当前版本。A01 迁移本身不包含班级表。

## 验证

自动检查命令：

```powershell
mvn -o -pl backend package
cd frontend
npm test
npm run build
```

隔离接口与迁移验证脚本为 `backend/src/test/scripts/verify-account-management.py`。它需要 Python bcrypt、本机 MySQL 8 和 JDK 17，支持 `SMS_TEST_MYSQL_HOME` 与 `SMS_TEST_JAVA_HOME` 覆盖工具路径；先打包后执行：

```powershell
python -X utf8 backend/src/test/scripts/verify-account-management.py
```

脚本只在 `backend/target/account-management-verification/<运行时间>/mysql-data` 新建测试库，使用端口 13316/18081，写库前验证 `@@datadir`，使用虚构账号、独立测试密钥和 Mock 模型，结束时关闭本次服务。结果及日志保留在同一目录。它不会读取项目 `.env` 或连接既有业务库。

2026-10-14 A01 首次验收结果（保留历史记录）：

- 后端 60 项测试通过，其中 A01 新增 22 项，`package` 成功。
- 前端 16 项状态测试通过，其中 A01 新增 6 项；生产构建成功。仍有现有资源包超过 500 kB 的提示。
- MySQL 8.0.26 与真实后端完成 41 项隔离检查：新旧结构、数据保留、重复学号阻止迁移、固定角色授权、唯一约束、启停和密码及角色变更后的旧登录失效、并发最后管理员保护、审计均通过。
- 实际浏览器完成虚构管理员登录、账号管理入口与列表、账号搜索、创建对话框及空表单必填校验。截图保存为 `backend/target/account-management-verification/account-management.jpg`；未用浏览器提交真实账号变更，写入流程由状态测试和隔离接口验证覆盖。
- 独立验证结果为 `backend/target/account-management-verification/20261014-110502/result.json`。初次测试环境因空数据库密码被启动检查拒绝，随后以独立测试密码完成联调；浏览器环境另外显式配置测试来源的 CORS 白名单。

前端状态测试执行真实组件脚本，替换 API、路由和提示边界。上述测试不等于所有分辨率和浏览器兼容性测试。未迁移或写入现有业务库。

2026-10-15 随 A02 完成的全量回归：后端 79 项、前端 23 项测试通过，前后端构建成功；另有 38 项 A02 隔离检查，其中包括上述账号与班级联动。详细证据见 [A02 验证记录](class-management.md#验证与复现)，本次未重新执行 A01 的 41 项独立接口验收。

2026-10-16 后续更新：[教师筛查任务](screening-tasks.md)已实施，删除学生自主筛查，新增任务／名单迁移与服务端截止检查；本文原模块验证数量保留当时记录。

2026-10-16 后续更新：[初筛与版本化报告](screening-report.md)已补充可选信息、逐任务摘要授权与 2.0 同意，新增 `20261016_screening_report.sql`；学生分类及独立安全提示已实施，教师新摘要和按任务分类统计仍待后续模块。本文原模块数量保留历史记录。
