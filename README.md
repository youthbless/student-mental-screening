# 学生心理状态辅助筛查与预警系统

基于大语言模型的学生心理状态**辅助**筛查与预警系统。采用「规则主路径 + AI 旁路 + 人工复核」的机制，用于学生心理状态的初步筛查与预警处置。红黄绿三级是 [ADR-004](docs/adr.md) 的历史分级，现行维度见 ADR-013 与 [总架构说明](docs/architecture-overview.md)，不把颜色写成健康结论。

> ⚠️ 重要定位：本系统仅用于**辅助筛查**，不构成医学诊断。AI（豆包）仅用于共情交流、摘要与建议生成，**不参与风险判断**；分数、关注方向、安全关注和复核需求由固定规则计算，最终处置由人工审核完成。

## 功能

- **学生端**：登录、知情同意、教师任务列表及任务内 PHQ-9 / GAD-7 作答、报告查看、共情对话（AI）、知识问答（仅引用已审核条目并展示来源）、危机资源页。
- **LLM 分析**：豆包 API 生成共情回复、摘要、建议，输出结构化 JSON，采用简单提示词模板；未接入豆包时可切换内置 Mock。
- **筛查规则**：固定版本分别展示两项症状程度、关注方向、安全关注和人工复核需求；旧颜色评级只保留历史，不作为健康结论。历史红黄绿见 ADR-004，现行口径见 ADR-013。
- **预警处置**：当前负责学生预警分页、按记录查看版本化触发依据、移班交接、必填核实说明和处理建议；待核实可保存，完成后锁定。
- **统计看板**：按任务、当前负责范围展示完成情况、两项症状程度、关注方向、安全关注和待复核条数／人数；旧历史记录看板单独保留。
- **系统管理**：固定角色（学生 / 教师 / 管理员）；管理员维护账号、班级关系、心理知识内容及求助资源，并只读查询管理与认证日志，教师查看当前负责的班级、学生名单、预警及历史统计。服务端按当前负责关系授权，学生完整报告与聊天仅开放学生本人入口。
- **合规安全**：知情同意、姓名脱敏。JWT 不放进登录 JSON，只写入 httpOnly Cookie；登出清除该 Cookie 并递增 `tokenVersion`。量表作答与 AI 摘要/建议用 AES-GCM 加密，并以用户 ID 作为附加认证数据。共情聊天在调用模型前做危机关键词拦截，命中则返回固定安全提示，不向教师告警，也不进入筛查主路径。学生自助注册默认关闭。

## 当前实施进度（2026-10-27）

附件中的 17 项软件用例现均有实现与模块验证记录，内容真实性、医学有效性和部署升级另行核对。项目按模块逐项修改，每次同步功能说明、接口、数据库迁移、验证证据与待办。

量表、规则及知识条目的专业审核待办和记录模板见 [专业审核材料](docs/professional-review-package.md)；该材料尚无专业审核结论。

当前用于本机毕业答辩演示，正式部署环境尚未指定；状态、限制及待办见 [部署核对清单](docs/deployment-readiness.md)。

模块说明按角色收在 [管理端](docs/modules-admin.md)、[学生端](docs/modules-student.md) 和 [教师端](docs/modules-teacher.md)，总目录见 [文档索引](docs/README.md)。

| 模块 | 当前状态 | 文档 |
| --- | --- | --- |
| A01 账号与角色管理 | 已实现；包含启停、密码重置、角色分配和登录会话撤销 | [账号管理](docs/modules-admin.md#account-management) |
| A02 班级与师生关系 | 已完成检查、修正及隔离验收；包含班级维护、负责教师和学生归属 | [班级关系](docs/modules-admin.md#class-management) |
| A03 心理知识内容管理 | 已实现；管理员维护纯文本内容、一次性专业审核登记、不可覆盖版本及显式启停 | [知识内容](docs/modules-admin.md#knowledge-management) |
| A04 求助资源管理 | 已实现；新增／修改默认停用，重新登记核对依据和日期后启用，修订号保护及同事务审计 | [求助资源](docs/modules-admin.md#help-resources) |
| S05 心理知识查询与 AI 交流 | 已实现；同一聊天入口切换知识问答，只检索已审核启用版本，强制来源引用、固定危机提示与模型故障兜底 | [知识问答](docs/modules-student.md#knowledge-query) |
| T01 教师名单与筛查数据范围 | 已实现；名单、预警及六项旧统计按负责关系过滤，审核前重新授权；管理员入口收敛 | [教师授权](docs/modules-teacher.md#teacher-access) |
| S02/T02 教师筛查任务 | 已实现；教师单班发布、名单快照、固定轮次与服务器截止检查；删除自主筛查 | [筛查任务](docs/modules-teacher.md#screening-tasks) |
| S03/S04 初筛与报告（补充 S01） | 已实现可选补充信息、每任务默认不共享、2.0 同意与独立维度报告；保留旧报告 | [初筛与报告](docs/modules-student.md#screening-report) |
| T03 教师本次结果摘要 | 已实现；任务和学生当前范围双重授权、本轮来源匹配、逐任务共享及撤回 | [教师结果](docs/modules-teacher.md#teacher-results) |
| T04 预警与触发依据 | 已实现；按当前负责关系交接、解释本条保存来源、区分症状与安全提示、隐藏私人原因 | [教师预警](docs/modules-teacher.md#teacher-alerts) |
| T05 复核结果与处理建议 | 已实现；待核实保持待办，三类完成建议、必填说明、记录版本及并发保护 | [复核建议](docs/modules-teacher.md#teacher-review) |
| T06 班级分类统计 | 已实现；任务及学生当前范围交集、完成与可归类分开、安全独立、待办条数和人数分开 | [任务统计](docs/modules-teacher.md#task-statistics) |
| S06 查看求助资源 | 已实现目录联动；只展示启用且核对完整资源，未同意仍可读取，空／错误时保留固定紧急提示 | [学生目录](docs/modules-student.md#s06) |
| A05 操作日志查询 | 已实现；管理与认证动作白名单、按人／类型／日期分页、安全摘要及旧身份区分，只读 | [操作日志](docs/modules-admin.md#audit-logs) |

最近一次整体联调（2026-10-26 至 10-27）：后端 207 项、前端 86 项测试及构建通过；13 份模块脚本共 505 项、同一环境跨模块 45 项通过，并完成三角色浏览器核对。修复了学生任务多页跳回首页与加载失败误显示无任务的问题，详见 [整体联调验收](docs/overall-acceptance.md)。测试使用虚构数据与 Mock／假模型端点；本轮未连接或修改业务库。2026-10-27 随后核查并完成本机业务库 A04 迁移；结果和备份记录见 [求助资源](docs/modules-admin.md#help-resources--数据库与升级)。

2026-10-28 账号与启动修正后，后端全量测试 221 项、前端测试 87 项通过；独立数据库重跑 13 个模块共 505 项、跨模块接口 45 项及教师统计 35 项通过。此重跑未覆盖全部浏览器流程、真实模型或医学有效性，详见 [验收记录](docs/overall-acceptance.md)。

2026-11-12 演示准备与文档核对后，后端全量测试 244 项通过（含豆包请求关闭深度思考的回归）；前端测试最近一次 2026-11-02 全量 89 项通过。本机浏览器已走通三角色演示流程（登录/登出、发布任务、两份量表作答、教师复核、聊天与知识问答的危机拦截），属演示验证，不构成临床有效性或完整回归结论。

按原附件的 17 项用例核对：A01–A05、T01–T06、S01–S06 共 17 项已有软件实现或已完成模块补充。此计数表示软件功能进度，不表示真实知识与联系方式已核实或医学规则已获有效性验证。

T06 统计所选任务发布名单与当前负责范围的交集，发布人数与当前人数分开展示，未知依据不算未达界值。旧 `/teacher/dashboard` 现标为“历史记录统计”，其六项接口口径保持原样；新入口 `/teacher/statistics` 按任务统计，不混合历史报告。

## 技术栈

- 前端：Vue 3.5 + Vite 5.4 + Element Plus 2.8 + Pinia 2.2 + Vue Router 4.4 + Axios 1.7 + ECharts 5.5
- 后端：Spring Boot 3.2 + MyBatis-Plus 3.5 + MySQL 8 + JWT 0.12 + 豆包（火山方舟）API
- Java 版本：17

## 目录结构

```
student-mental-screening/                 # 聚合父工程（Maven）
├── pom.xml                               # 父 POM（继承 spring-boot-starter-parent）
├── backend/                              # Spring Boot 后端（子模块）
│   └── src/main/resources/db/schema.sql  # 建表脚本
├── frontend/                             # Vue3 前端
├── scripts/localhost-demo.md             # 仅 localhost 的演示清单（环境变量、Cookie、初始密码）
├── docs/                                 # 项目文档（索引见 docs/README.md）
│   ├── README.md                         # 文档目录
│   ├── architecture-overview.md          # 答辩用总架构：规则主路径与 AI 旁路
│   ├── adr.md                            # 架构决策记录
│   ├── domain-model.md                   # 领域模型与术语表
│   ├── class-design.md                   # 三个核心用例的类设计
│   ├── modules-admin.md                  # A01–A05；A04 节含 S06 学生目录
│   ├── modules-student.md                # 初筛报告、知识问答；S06 指向管理端
│   ├── modules-teacher.md                # T01、S02/T02、T03–T06
│   ├── overall-acceptance.md             # 三角色跨模块联调、修复和证据
│   ├── deployment-readiness.md           # 部署核对清单
│   ├── professional-review-package.md    # 专业审核材料
│   ├── agent.md                          # 工作交接
│   ├── agents/                           # 问题跟踪、分诊标签、领域文档入口
│   └── history/                          # 历史记录，不代表当前进度
│       ├── early-fixes.md                # 流程修复验证与修复后审视
│       └── reviews-2026-09.md            # 2026-09 修复报告、安全检查与代码审查
└── README.md
```

### 后端包结构（com.sms）

| 包 | 职责 |
|---|---|
| `config` | 跨域、拦截器注册、MyBatis-Plus、模型与启动配置 |
| `controller` | REST 接口层：接收请求、校验参数，不直接访问 Mapper |
| `service` | 业务逻辑：任务、报告、预警、管理等（`llm` 子包为 LLM 接口与豆包/Mock 实现） |
| `mapper` | MyBatis-Plus 数据访问与 SQL（`projection` 子包为只读查询投影） |
| `entity` | 数据库实体 |
| `dto` | 请求参数及内部数据传输对象 |
| `vo` | 面向前端的响应与展示对象 |
| `common` | 项目契约：统一返回、异常、错误码、枚举、领域口径常量（`ScaleCatalog` 等）、AOP 审计 |
| `security` | 鉴权与限流：拦截器、JWT、`@RequireRole` 角色注解、用户上下文 |
| `utils` | 与业务无关的通用工具：LIKE 转义（`SqlLike`）、分页校验（`PageParams`）、脱敏（`DesensitizeUtil`）、AES-GCM（`EncryptionUtil`）。`EncryptionKeys` 是 Spring `@Component`，用标了 `@Autowired` 的配置构造器装入 v1/v2 密钥环；`forTests` 仍走私有构造器 |

`common` 与 `utils` 的分工：`common` 中的类型是前后端或跨层契约，改动即改变接口行为；`utils` 中的是删掉业务上下文仍成立的通用零件，可原样搬到其他项目。

## 快速启动

### 1. 初始化数据库

本地 MySQL 8 执行建表脚本：

```bash
mysql -uroot -p < backend/src/main/resources/db/schema.sql
```

在 `.env` 中填写数据库密码。默认 JDBC 地址要求 SSL。本机 MySQL 没有 SSL 时，不要改仓库里的 `application.yml`，用 `DB_URL` 整段覆盖，见下方快速配置和 [本机演示清单](scripts/localhost-demo.md)。

```yaml
spring:
  datasource:
    url: "${DB_URL:jdbc:mysql://localhost:3306/student_mental?...&useSSL=true&requireSSL=true}"
    username: root
    password: "${DB_PASSWORD}"  # 在 .env 中填写实际密码
```

### 2. 启动后端

**本机业务库状态（2026-10-22 迁移记录，2026-10-23 补充边界）：** `student_mental` 已完成 A01、A02、S02/T02、初筛与报告、T05、A03 的增量迁移；迁移前备份为 `D:/study/idea project/student-mental-screening-backups/student_mental_20261022-153216.sql`，SHA256 `693a58fba01053f7df46f84715ec151227e3dc44fd560ca28422059e48fcf78c`。迁移后既有表行数及结构与当时不含 A04 的脚本核对通过，登录及核心接口冒烟通过。**不要重复执行已完成的前置迁移；2026-10-27 已备份并完成本机业务库 A04 迁移，验证见 [求助资源](docs/modules-admin.md#help-resources--数据库与升级)。**全新数据库直接使用最新 `schema.sql`；各模块历史表述按原验收时间理解。

以下步骤保留给需要从更旧版本升级的数据库，执行前仍须备份并核对实际结构：

**已有旧版数据库时，先备份并执行一次增量迁移：**

```bash
mysql -uroot -p -e "source backend/src/main/resources/db/migrations/20261008_screening_batch.sql"
```

新数据库使用上面的 `schema.sql`，无需再执行此迁移。迁移保留旧记录，不推断其筛查批次、不重算旧报告。新增批次字段后，前后端需一同更新。

**启用 A01 账号管理的已有数据库，还需备份并执行一次** `backend/src/main/resources/db/migrations/20261014_account_management.sql`。执行前检查重复学号，停止旧版应用；升级后所有账号需重新登录。迁移步骤、接口和模块边界见 [账号管理说明](docs/modules-admin.md#account-management)。新库使用最新 `schema.sql` 即可。

**启用 A02 班级与师生关系的已有数据库，在完成 A01 后再备份、停止应用，并执行** `backend/src/main/resources/db/migrations/20261014_class_relationships.sql`。该脚本只添加两张关系表，不自动分班；升级后核对表结构。管理员从“班级与师生关系”进入。接口、隔离验收及本模块边界见 [班级关系说明](docs/modules-admin.md#class-management)。新库使用最新 `schema.sql`，无需执行这两份增量迁移。

**启用 S02/T02 教师任务的已有库，在上述前置迁移后执行** `backend/src/main/resources/db/migrations/20261016_screening_tasks.sql`。该脚本只添加任务与发布名单两张表，不认领历史轮次；学生自主筛查已取消。发布任务与填写量表的前后端需同时升级；本机业务库已按上方历史记录完成前置迁移，其他旧库状态需各自核查。详见 [任务说明](docs/modules-teacher.md#screening-tasks)。

**本轮初筛与报告还需追加** `backend/src/main/resources/db/migrations/20261016_screening_report.sql`。保留旧报告，新建补充信息表并增加规则快照字段；用户重新签署 2.0 同意，每任务共享默认关闭。升级步骤见 [初筛与报告](docs/modules-student.md#screening-report)。

**T05 复核流程还需追加一次** `backend/src/main/resources/db/migrations/20261022_teacher_review.sql`，在上述迁移完成、备份并停止旧应用后执行。它增加建议、修订号、说明依据版本和最近保存时间，保留旧复核记录；新前后端须同时升级，旧可选备注请求已不再满足写入合同。详见 [复核建议](docs/modules-teacher.md#teacher-review)。

**A03 知识内容管理还需追加一次** `backend/src/main/resources/db/migrations/20261022_knowledge_management.sql`，在 A01 账号迁移完成后执行。它只创建知识条目和不可覆盖版本表，不导入医学内容或虚构审核记录；执行前备份、停止旧应用并核对同名表结构。详见 [知识内容说明](docs/modules-admin.md#knowledge-management)。

**S05 学生知识问答没有新增迁移**，复用 A03 的知识条目与版本表；只增加学生读取接口和引用校验。详见 [知识问答](docs/modules-student.md#knowledge-query)。

**启用 A04/S06 资源目录需追加一次** `backend/src/main/resources/db/migrations/20261023_help_resources.sql`，在 A01 完成后备份、停止旧应用并核对实际连接再执行；只建空的 `help_resource` 表，不导入旧静态联系方式。本机业务库已于 2026-10-27 执行该迁移，学生及管理员空目录和学生权限限制已作有限冒烟；2026-10-28 在独立数据库重跑资源维护接口检查，40 项通过。对其他旧库仍需先核查并按上述步骤升级。升级后由管理员核实、录入并启用真实资源；前后端需同步更新，见 [求助资源](docs/modules-admin.md#help-resources--数据库与升级)。

2026-10-28 按用户要求在本机资源目录启用一项四川地区公共心理援助资源，核对记录保存公开信息来源；学生页面已核对显示，未进行电话接通测试，详见 [求助资源](docs/modules-admin.md#help-resources--数据库与升级)。

2026-10-28 迁移前备份已在独立临时 MySQL 做有限恢复演练，导入成功并核对表数量等基本状态；未逐条比对或测试应用连接，详见 [恢复记录](docs/modules-admin.md#help-resources--数据库与升级)。

**T06 任务分类统计没有新增迁移**，复用其前置表和字段；本机业务库已完成 T06 所需前置升级及 A04 新表迁移。统计口径和证据见 [任务统计](docs/modules-teacher.md#task-statistics)。

用 IDEA 打开项目**根目录**（聚合 Maven 工程），运行 `backend` 模块下的 `com.sms.SmsApplication`；或命令行在根目录执行：

```bash
mvn -pl backend spring-boot:run
```

后端默认端口 `8080`。账号表为空时，须先配置三个演示账号初始密码，才会初始化账号；仓库里没有密码默认值。已有账号表不会重置账号或密码。本机 HTTP 演示的环境变量、Cookie 和启动顺序见 [本机演示清单](scripts/localhost-demo.md)。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端默认端口 `5173`，已配置 `/api` 代理到后端 `8080`。浏览器访问 http://localhost:5173

### 空账号库的演示账号

| 角色   | 用户名      | 初始密码配置                 |
|--------|-------------|------------------------------|
| 管理员 | `admin`     | `DEFAULT_ADMIN_PASSWORD`     |
| 学生   | `student`   | `DEFAULT_STUDENT_PASSWORD`   |
| 教师   | `counselor` | `DEFAULT_COUNSELOR_PASSWORD` |

管理员登录后进入账号管理，教师进入负责班级列表。教师没有负责班级时显示空列表；需要管理员先创建班级、指定负责教师并分配学生。

三个配置均需为 8–64 个字符，且 UTF-8 编码不超过 72 字节；未配置或长度不符时，空账号库不会创建任何账号。可在本地 `.env` 或环境变量中分别设置，不要将密码提交到版本库；长度校验不代表密码强度已被验证。已有账号的密码需要通过已有账号管理流程另行维护，变更初始密码配置不会修改它们。

登录时也会拒绝 UTF-8 编码超过 72 字节的密码，避免 BCrypt 忽略超出部分导致错误输入通过。若历史账号曾使用超限密码，升级后该完整密码无法登录，应通过已有账号管理流程安全重置；本次未检查或修改现有账号密码。

学生自助注册默认关闭（`SMS_REGISTRATION_ENABLED` 未设置或为 false）。本机演示需要注册页时，在 `.env` 中设为 `true` 后重启后端；登录页只在接口返回开放时显示注册入口。管理员创建学生账号不受此开关影响。注册限流默认按直接连接地址计算，不直接信任客户端传来的转发 IP；相同代理后面的用户可能共享额度。当前计数只在单个进程内有效，重启后清空，详见 [账号管理](docs/modules-admin.md#account-management)。

登录同样按直接连接地址限流，每分钟最多 30 次，成功和失败均计数；超限后等待窗口结束。该规则供本地演示使用，代理共享地址、多实例和进程重启时的限制见账号管理文档。


## 环境变量配置

敏感配置（数据库密码、API Key、JWT 密钥）通过环境变量注入，不再硬编码在 `application.yml` 中。

### 快速配置

1. 复制环境变量模板：

   ```powershell
   Copy-Item .env.example .env
   ```

2. 编辑 `.env` 文件，填写实际值。`DOUBAO_ENDPOINT` 可以不写，未设置时使用 `https://ark.cn-beijing.volces.com/api/v3/chat/completions`。

   ```dotenv
   DB_PASSWORD=你的数据库密码
   # 本机 MySQL 没有 SSL 时取消注释。默认地址要求 useSSL=true&requireSSL=true
   # DB_URL=jdbc:mysql://localhost:3306/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
   # 两个独立随机密钥，建议各不少于 32 字节
   JWT_SECRET=你的随机密钥
   ENCRYPTION_KEY=另一个随机密钥
   LLM_PROVIDER=mock
   # 仅 http://localhost 演示。HTTPS 保持 true 或不设置
   SMS_COOKIE_SECURE=false
   # 仅账号表为空时使用。用户名是 admin、student、counselor，不要把真实密码提交到仓库
   DEFAULT_ADMIN_PASSWORD=请换成管理员演示密码
   DEFAULT_STUDENT_PASSWORD=请换成学生演示密码
   DEFAULT_COUNSELOR_PASSWORD=请换成教师演示密码
   ```

3. 后端通过项目内的 `DotenvEnvironmentPostProcessor` 从当前启动目录或其父目录读取 `.env`，系统环境变量优先。按前文从项目根目录启动即可。只在本机浏览器里演示时，按 [本机演示清单](scripts/localhost-demo.md) 核对上述变量、前后端命令和 Cookie。

`.gitignore` 已忽略 `.env`；提交前仍需确认敏感文件未被手动加入跟踪。

### 各环境变量说明

| 变量            | 必填                 | 默认值       | 说明                       |
|-----------------|----------------------|--------------|----------------------------|
| DB_PASSWORD     | **是**               | 无           | MySQL 连接密码，启动时检查非空 |
| DB_URL          | 否                   | `jdbc:mysql://localhost:3306/student_mental?...&useSSL=true&requireSSL=true&allowPublicKeyRetrieval=false` | 整段覆盖数据源 URL。本机 MySQL 未启用 SSL 时改为 `useSSL=false&allowPublicKeyRetrieval=true` |
| JWT_SECRET      | **是**               | 无           | JWT 签名密钥，非空白且 UTF-8 编码不少于 32 字节 |
| ENCRYPTION_KEY  | **是**               | 无           | 密文版本 v1 的派生种子。聊天、补充信息，以及新写入的量表作答和 AI 摘要/建议都用它解密历史 `v1:` 数据；这些新密文是 AES-GCM，附加认证数据为用户 ID。非空白且 UTF-8 不少于 32 字节，必须与 JWT_SECRET 不同。不要直接替换已有密文对应的值 |
| ENCRYPTION_KEY_V2 | 否                 | 空           | 可选的 v2 种子。轮换时填写新值，并保留 ENCRYPTION_KEY 作为 v1 |
| ENCRYPTION_ACTIVE_VERSION | 否        | v1           | 新密文使用的版本。设为 v2 前必须已配置 ENCRYPTION_KEY_V2 |
| SMS_REGISTRATION_ENABLED | 否         | false        | 是否开放学生自助注册。演示与生产保持关闭；本机需要注册页时设为 true |
| DEFAULT_ADMIN_PASSWORD | 账号表为空时 **是** | 无     | 演示管理员 `admin` 的初始密码。8–64 个字符，UTF-8 不超过 72 字节。仓库不设默认值；已有账号不会被重置 |
| DEFAULT_STUDENT_PASSWORD | 账号表为空时 **是** | 无   | 演示学生 `student`（学号 `20260001`）的初始密码。约束同上 |
| DEFAULT_COUNSELOR_PASSWORD | 账号表为空时 **是** | 无 | 演示教师 `counselor` 的初始密码。约束同上 |
| LLM_PROVIDER    | 否                   | mock         | LLM 模式：mock 或 doubao   |
| DOUBAO_API_KEY  | 当 provider=doubao   | 无           | 火山方舟 API Key           |
| DOUBAO_MODEL    | 否                   | doubao-seed-evolving | 模型 ID              |
| DOUBAO_ENDPOINT | 否                   | `https://ark.cn-beijing.volces.com/api/v3/chat/completions` | 未设置时使用该地址，不会仅因缺少端点而无法启动 |
| SMS_COOKIE_SECURE | 否                 | true         | Cookie 的 Secure 标志。true 时浏览器只在 HTTPS 发送。`http://localhost` 演示设为 false |
| CORS_ORIGINS    | 否                   | http://localhost:5173,http://127.0.0.1:5173 | 允许的跨域来源，逗号分隔；部署时按实际前端地址配置，不使用任意来源 |

本机默认只允许上述两个 5173 端口来源；已有环境变量或 `.env` 中的 `CORS_ORIGINS` 会覆盖默认值。使用其他端口时应明确配置实际来源；后端重新构建并重启后生效。

启动密钥校验已改为拒绝全空白或 UTF-8 长度不足 32 字节的密钥，并在演示账号初始化前执行；长度合格不代表随机性或强度已验证。**已有加密数据依赖原加密密钥，不能为了通过新校验直接替换密钥**。`ENCRYPTION_KEY` 是版本 `v1`。轮换时保留它，把新种子放到 `ENCRYPTION_KEY_V2` 并将 `ENCRYPTION_ACTIVE_VERSION` 设为 `v2`，然后重启。旧 `v1:` 密文和新写入的 `v2:` 密文可以同时解开。直接改掉 `ENCRYPTION_KEY` 会使已有聊天和补充信息无法解密。没有 `vN:` 前缀的历史量表作答和 AI 文本仍按明文读取，新提交才会加密。代码不会自动重写旧行，也不会把密钥写进仓库。

`EncryptionKeys` 用公开构造器读取 `sms.encryption.key`、`sms.encryption.active-version` 和 `sms.encryption.keys.v2`，该构造器标了 `@Autowired`。类里另有私有构造器，只给 `forTests` 使用，没有改成无参构造器。两个构造器并存时，若不标明注入入口，Spring 会去找不存在的无参构造器。`EncryptionKeysContextTest` 只装载这个类：仅配置 v1 时新密文为 `v1:`；把活跃版本设为 v2 且配置了 v2 种子时，新密文为 `v2:`。新写入的量表作答 JSON、评估 AI 摘要与建议、聊天正文和补充信息自述把用户 ID 当作 AES-GCM 的附加认证数据。更早的聊天和自述密文没有这层绑定，读取时仍可按无附加数据的历史密文解开。规则说明、补充信息里的选项码和教师复核备注仍是明文。

登录和注册成功后，响应 JSON 不含 JWT，令牌只写入名为 `sms_token` 的 httpOnly Cookie（`Path=/`、`SameSite=Lax`，`Secure` 由 `SMS_COOKIE_SECURE` 决定，默认 true）。带 Secure 的 Cookie 只在 HTTPS 下被浏览器保存和发送；用 `http://localhost:5173` 演示时必须设 `SMS_COOKIE_SECURE=false`，否则登录看起来成功，随后请求仍是未登录。HTTPS 演示保持 true。登出用同一组属性把该 Cookie 清掉，并只把该账号的 `token_version` 加一，不回写密码、角色或启停，使已发出的令牌失效。拦截器优先读这枚 Cookie，仍接受 `Authorization: Bearer`，供非浏览器客户端使用。共情聊天在调用模型之前做危机关键词匹配，命中则保存固定安全提示并跳过模型，不创建教师预警；量表提交仍只按 `RiskEngine` 计分，这条拦截不进入筛查主路径。

启动检查和初始化完成前，API 返回 HTTP 503，前端提示服务暂不可用；初始化完成后恢复正常。此机制不持续监测启动后的数据库连接或其他依赖，验收与部署注意事项见 [部署核对清单](docs/deployment-readiness.md)。

## 豆包（火山方舟）接入

默认使用内置 Mock（`LLM_PROVIDER=mock`），无需 Key 即可联调完整流程。接入真实豆包时：

1. 在 [火山方舟](https://console.volcengine.com/ark) 创建 API Key 与推理接入点。
2. 在 `.env` 文件中设置环境变量：

```env
LLM_PROVIDER=doubao
DOUBAO_API_KEY=你的 API Key
DOUBAO_MODEL=你的推理接入点 ID 或模型名
# 可省略。省略时使用 https://ark.cn-beijing.volces.com/api/v3/chat/completions
# DOUBAO_ENDPOINT=https://ark.cn-beijing.volces.com/api/v3/chat/completions
```

> ⚠️ **不要**将 API Key 直接写入 `application.yml` 并提交到 Git。

调用失败时会自动回退到兜底内容，不阻断业务流程。

## 当前初筛与报告规则

新版采用固定演示规则 `screening-demo-20261016-v1`：两份量表各自求分和症状程度，齐全后按各自是否达到 10 分输出关注方向；PHQ-9 第 9 题非零单列安全关注，不等待第二份。明显生活影响或明确主动求助即使低分也建议人工复核。单份显示“本轮未完成”，未提供的信息保持未知。

学生报告不再以单一颜色表示是否健康；安全关注不自动等同当前即刻危险，未触发也不保证安全。题目文本已标识演示版本，中文专业审核与本地人群验证仍待完成。规则、来源及边界见 [模块说明](docs/modules-student.md#screening-report--当前规则与来源)。

旧报告不重算，旧颜色、原因及 AI 文字保留并标记历史版本；数据库旧颜色阈值不覆盖新版规则。

## 核心机制说明

每轮筛查使用同一个批次标识，PHQ-9 与 GAD-7 只在同一用户、同一批次内合并。每轮每种量表只能提交一次；第一份提交后可以查看标明“本轮未完成”的单份报告，第二份提交后生成综合报告。每轮必须由教师发布任务并为学生固定分配；学生只能在任务截止前提交，重新筛查需等待教师发布新任务。历史无任务轮次不能补交，已有报告保留。报告保存生成时使用的量表记录及规则依据，后续作答不会改变旧报告。

流程修复的接口、迁移和历史验证见 [修复验证说明](docs/history/early-fixes.md#fix-validation)；后续账号与班级改动分别见 [A01](docs/modules-admin.md#account-management)、[A02](docs/modules-admin.md#class-management)，设计决策见 [ADR](docs/adr.md)。[历史审视报告](docs/history/early-fixes.md#post-fix-review)保留当时的问题清单与结果，当前进度以本页和 [整体验收](docs/overall-acceptance.md) 为准。

1. **AI 仅交互、不判风险**：`LlmService` 只产出共情回复与 `{summary, suggestion}`，各项症状程度、关注方向、安全与复核需求由固定版本 `RiskEngine` 计算；AI 补充不能覆盖规则。
2. **双轨筛查**：量表自评（客观分）+ AI 对话（辅助了解），风险以量表 + 规则为准。
3. **当前人工审核**：新版以 `SAFETY / REVIEW` 记录安全关注／普通复核，按本轮合并待办而非跨任务吞并；仅当前负责教师可审核；管理员无筛查数据权限。复核建议流程已由 T05 实施，已审核不代表确诊或风险解除。
4. **合规**：知情同意强制签署、管理端姓名脱敏；JWT 只经 httpOnly Cookie 交给浏览器，登出清 Cookie 并递增 `tokenVersion`；量表作答与 AI 摘要/建议 AES-GCM 且绑定用户 ID；`SMS_REGISTRATION_ENABLED` 默认 false。HTTPS 仍是部署时的建议（生产环境需配置）。GitHub Actions（`.github/workflows/ci.yml`）在推送和拉取请求上跑后端测试，以及前端测试和生产构建。
