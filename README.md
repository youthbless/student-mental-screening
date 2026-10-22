# 学生心理状态辅助筛查与预警系统

基于大语言模型的学生心理状态**辅助**筛查与预警系统。采用「双轨筛查 + AI 辅助交互 + 规则风险分级 + 人工审核」的机制，用于学生心理状态的初步筛查与预警处置。

> ⚠️ 重要定位：本系统仅用于**辅助筛查**，不构成医学诊断。AI（豆包）仅用于共情交流、摘要与建议生成，**不参与风险判断**；分数、关注方向、安全关注和复核需求由固定规则计算，最终处置由人工审核完成。

## 功能

- **学生端**：登录、知情同意、教师任务列表及任务内 PHQ-9 / GAD-7 作答、报告查看、共情对话（AI）、危机资源页。
- **LLM 分析**：豆包 API 生成共情回复、摘要、建议，输出结构化 JSON，采用简单提示词模板；未接入豆包时可切换内置 Mock。
- **筛查规则**：固定版本分别展示两项症状程度、关注方向、安全关注和人工复核需求；旧颜色评级只保留历史，不作为健康结论。
- **预警处置**：当前负责学生预警分页、按记录查看版本化触发依据、移班交接、必填核实说明和处理建议；待核实可保存，完成后锁定。
- **统计看板**：按任务、当前负责范围展示完成情况、两项症状程度、关注方向、安全关注和待复核条数／人数；旧历史记录看板单独保留。
- **系统管理**：固定角色（学生 / 教师 / 管理员）；管理员维护账号、班级关系及心理知识内容，教师查看当前负责的班级、学生名单、预警及历史统计。服务端按当前负责关系授权，学生完整报告与聊天仅开放学生本人入口。
- **合规安全**：知情同意、姓名脱敏、JWT 接口鉴权。

## 当前实施进度（2026-10-22）

附件中的 17 项用例是目标设计，不表示全部已经实现。项目按模块逐项修改，每次同步功能说明、接口、数据库迁移、验证证据与待办。

| 模块 | 当前状态 | 文档 |
| --- | --- | --- |
| A01 账号与角色管理 | 已实现；包含启停、密码重置、角色分配和登录会话撤销 | [账号管理](docs/account-management.md) |
| A02 班级与师生关系 | 已完成检查、修正及隔离验收；包含班级维护、负责教师和学生归属 | [班级关系](docs/class-management.md) |
| A03 心理知识内容管理 | 已实现；管理员维护纯文本内容、一次性专业审核登记、不可覆盖版本及显式启停 | [知识内容](docs/knowledge-management.md) |
| T01 教师名单与筛查数据范围 | 已实现；名单、预警及六项旧统计按负责关系过滤，审核前重新授权；管理员入口收敛 | [教师授权](docs/teacher-access.md) |
| S02/T02 教师筛查任务 | 已实现；教师单班发布、名单快照、固定轮次与服务器截止检查；删除自主筛查 | [筛查任务](docs/screening-tasks.md) |
| S03/S04 初筛与报告（补充 S01） | 已实现可选补充信息、每任务默认不共享、2.0 同意与独立维度报告；保留旧报告 | [初筛与报告](docs/screening-report.md) |
| T03 教师本次结果摘要 | 已实现；任务和学生当前范围双重授权、本轮来源匹配、逐任务共享及撤回 | [教师结果](docs/teacher-results.md) |
| T04 预警与触发依据 | 已实现；按当前负责关系交接、解释本条保存来源、区分症状与安全提示、隐藏私人原因 | [教师预警](docs/teacher-alerts.md) |
| T05 复核结果与处理建议 | 已实现；待核实保持待办，三类完成建议、必填说明、记录版本及并发保护 | [复核建议](docs/teacher-review.md) |
| T06 班级分类统计 | 已实现；任务及学生当前范围交集、完成与可归类分开、安全独立、待办条数和人数分开 | [任务统计](docs/task-statistics.md) |
| 其余目标功能 | S05 学生知识查询与 AI、A04 求助资源维护、A05 操作日志查询等仍待逐模块核对与实现 | 不能以已有基础页面视为完成目标用例；A03 内容尚未接入聊天检索 |

最近一次全量回归（2026-10-22）：后端 168 项、前端 68 项测试通过，前后端构建成功；A03 另完成 38 项隔离检查与列表页浏览器核对，证据见 [知识内容验证](docs/knowledge-management.md#验证)。T06 的 35 项、T05 的 39 项、T04 的 42 项、T03 的 36 项及初筛与报告的 43 项保留历史记录，A02/T01/S02/T02 的历史验收记录仍保留。所有隔离测试使用虚构数据和 Mock 模型，现有业务数据库未执行本轮迁移。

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
├── docs/                                 # 项目文档
│   ├── adr.md                            # 架构决策记录
│   ├── domain-model.md                   # 领域模型与术语表
│   ├── account-management.md             # A01 账号管理及验证
│   ├── class-management.md               # A02 班级关系及验证
│   ├── knowledge-management.md           # A03 知识内容、专业审核登记与版本
│   ├── teacher-access.md                 # T01 教师名单、数据授权及验证
│   ├── screening-tasks.md                # S02/T02 教师任务、截止和固定轮次
│   ├── screening-report.md               # S03/S04 信息采集、授权与版本化规则报告
│   ├── teacher-results.md                # T03 本轮最小摘要及逐任务共享读取
│   ├── teacher-alerts.md                 # T04 预警交接、版本化依据与隐私投影
│   ├── teacher-review.md                 # T05 待核实保存、处理建议及版本冲突保护
│   ├── task-statistics.md                # T06 本轮分类、未知分桶及范围内人数
│   ├── post-fix-review.md                # 历史审视记录与后续更新入口
│   └── fix-validation.md                 # 流程修复验证记录
└── README.md
```

## 快速启动

### 1. 初始化数据库

本地 MySQL 8 执行建表脚本：

```bash
mysql -uroot -p < backend/src/main/resources/db/schema.sql
```

修改 `.env` 文件中的数据库密码（或修改 `application.yml` 中的 `DB_PASSWORD` 环境变量引用）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/student_mental?...
    username: root
    password: "${DB_PASSWORD}"  # 在 .env 中填写实际密码
```

### 2. 启动后端

**已有旧版数据库时，先备份并执行一次增量迁移：**

```bash
mysql -uroot -p -e "source backend/src/main/resources/db/migrations/20261008_screening_batch.sql"
```

新数据库使用上面的 `schema.sql`，无需再执行此迁移。迁移保留旧记录，不推断其筛查批次、不重算旧报告。新增批次字段后，前后端需一同更新。

**启用 A01 账号管理的已有数据库，还需备份并执行一次** `backend/src/main/resources/db/migrations/20261014_account_management.sql`。执行前检查重复学号，停止旧版应用；升级后所有账号需重新登录。迁移步骤、接口和模块边界见 [账号管理说明](docs/account-management.md)。新库使用最新 `schema.sql` 即可。

**启用 A02 班级与师生关系的已有数据库，在完成 A01 后再备份、停止应用，并执行** `backend/src/main/resources/db/migrations/20261014_class_relationships.sql`。该脚本只添加两张关系表，不自动分班；升级后核对表结构。管理员从“班级与师生关系”进入。接口、隔离验收及本模块边界见 [班级关系说明](docs/class-management.md)。新库使用最新 `schema.sql`，无需执行这两份增量迁移。

**启用 S02/T02 教师任务的已有库，在上述前置迁移后执行** `backend/src/main/resources/db/migrations/20261016_screening_tasks.sql`。该脚本只添加任务与发布名单两张表，不认领历史轮次；学生自主筛查已取消。发布任务与填写量表的前后端需同时升级，现有业务库尚未执行本轮迁移。详见 [任务说明](docs/screening-tasks.md)。

**本轮初筛与报告还需追加** `backend/src/main/resources/db/migrations/20261016_screening_report.sql`。保留旧报告，新建补充信息表并增加规则快照字段；用户重新签署 2.0 同意，每任务共享默认关闭。现有业务库尚未执行，升级步骤见 [初筛与报告](docs/screening-report.md)。

**T05 复核流程还需追加一次** `backend/src/main/resources/db/migrations/20261022_teacher_review.sql`，在上述迁移完成、备份并停止旧应用后执行。它增加建议、修订号、说明依据版本和最近保存时间，保留旧复核记录；新前后端须同时升级，旧可选备注请求已不再满足写入合同。现有业务库未执行，详见 [复核建议](docs/teacher-review.md)。

**A03 知识内容管理还需追加一次** `backend/src/main/resources/db/migrations/20261022_knowledge_management.sql`，在 A01 账号迁移完成后执行。它只创建知识条目和不可覆盖版本表，不导入医学内容或虚构审核记录；执行前备份、停止旧应用并核对同名表结构。现有业务库未执行，详见 [知识内容说明](docs/knowledge-management.md)。

**T06 任务分类统计没有新增迁移**，复用上述表和字段；旧库仍需完成实际缺少的前置迁移。当前业务库尚未升级。统计口径和证据见 [任务统计](docs/task-statistics.md)。

用 IDEA 打开项目**根目录**（聚合 Maven 工程），运行 `backend` 模块下的 `com.sms.SmsApplication`；或命令行在根目录执行：

```bash
mvn -pl backend spring-boot:run
```

后端默认端口 `8080`。首次启动会自动初始化默认账号。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端默认端口 `5173`，已配置 `/api` 代理到后端 `8080`。浏览器访问 http://localhost:5173

### 默认账号

| 角色   | 用户名    | 密码         |
|--------|-----------|--------------|
| 管理员 | `admin`   | `admin123`   |
| 学生   | `student` | `student123` |
| 教师 | `counselor` | `counselor123` |

管理员登录后进入账号管理，教师进入负责班级列表。教师没有负责班级时显示空列表；需要管理员先创建班级、指定负责教师并分配学生。

> ⚠️ **安全提示**：首次登录后请立即修改默认密码。生产环境建议通过环境变量 `DEFAULT_ADMIN_PASSWORD`、`DEFAULT_STUDENT_PASSWORD`、`DEFAULT_COUNSELOR_PASSWORD` 设置强密码，避免使用默认值。


## 环境变量配置

敏感配置（数据库密码、API Key、JWT 密钥）通过环境变量注入，不再硬编码在 `application.yml` 中。

### 快速配置

1. 复制环境变量模板：

   ```powershell
   Copy-Item .env.example .env
   ```

2. 编辑 `.env` 文件，填写实际值；保留模板中的模型端点配置：

   ```dotenv
   DB_PASSWORD=你的数据库密码
   # 两个独立随机密钥，建议各不少于 32 字节
   JWT_SECRET=你的随机密钥
   ENCRYPTION_KEY=另一个随机密钥
   LLM_PROVIDER=mock
   # 本机 HTTP 调试时使用 false，HTTPS 部署使用 true
   SMS_COOKIE_SECURE=false
   ```

3. 后端通过项目内的 `DotenvEnvironmentPostProcessor` 从当前启动目录或其父目录读取 `.env`，系统环境变量优先。按前文从项目根目录启动即可。

`.gitignore` 已忽略 `.env`；提交前仍需确认敏感文件未被手动加入跟踪。

### 各环境变量说明

| 变量            | 必填                 | 默认值       | 说明                       |
|-----------------|----------------------|--------------|----------------------------|
| DB_PASSWORD     | **是**               | 无           | MySQL 连接密码，启动时检查非空 |
| JWT_SECRET      | **是**               | 无           | JWT 签名密钥，至少 32 字节 |
| ENCRYPTION_KEY  | **是**               | 无           | 聊天记录 AES-256 加密密钥，至少 32 字节，必须与 JWT_SECRET 不同 |
| LLM_PROVIDER    | 否                   | mock         | LLM 模式：mock 或 doubao   |
| DOUBAO_API_KEY  | 当 provider=doubao   | 无           | 火山方舟 API Key           |
| DOUBAO_MODEL    | 否                   | doubao-seed-evolving | 模型 ID              |
| DOUBAO_ENDPOINT | 否                   | 火山方舟端点 | API 端点 URL               |
| SMS_COOKIE_SECURE | 否                 | true         | Cookie Secure 标志（生产环境 true） |
| CORS_ORIGINS    | 否                   | http://localhost:* | 允许的跨域来源，逗号分隔 |

## 豆包（火山方舟）接入

默认使用内置 Mock（`LLM_PROVIDER=mock`），无需 Key 即可联调完整流程。接入真实豆包时：

1. 在 [火山方舟](https://console.volcengine.com/ark) 创建 API Key 与推理接入点。
2. 在 `.env` 文件中设置环境变量：

```env
LLM_PROVIDER=doubao
DOUBAO_API_KEY=你的 API Key
DOUBAO_MODEL=你的推理接入点 ID 或模型名
```

> ⚠️ **不要**将 API Key 直接写入 `application.yml` 并提交到 Git。

调用失败时会自动回退到兜底内容，不阻断业务流程。

## 当前初筛与报告规则

新版采用固定演示规则 `screening-demo-20261016-v1`：两份量表各自求分和症状程度，齐全后按各自是否达到 10 分输出关注方向；PHQ-9 第 9 题非零单列安全关注，不等待第二份。明显生活影响或明确主动求助即使低分也建议人工复核。单份显示“本轮未完成”，未提供的信息保持未知。

学生报告不再以单一颜色表示是否健康；安全关注不自动等同当前即刻危险，未触发也不保证安全。题目文本已标识演示版本，中文专业审核与本地人群验证仍待完成。规则、来源及边界见 [模块说明](docs/screening-report.md#当前规则与来源)。

旧报告不重算，旧颜色、原因及 AI 文字保留并标记历史版本；数据库旧颜色阈值不覆盖新版规则。

## 核心机制说明

每轮筛查使用同一个批次标识，PHQ-9 与 GAD-7 只在同一用户、同一批次内合并。每轮每种量表只能提交一次；第一份提交后可以查看标明“本轮未完成”的单份报告，第二份提交后生成综合报告。每轮必须由教师发布任务并为学生固定分配；学生只能在任务截止前提交，重新筛查需等待教师发布新任务。历史无任务轮次不能补交，已有报告保留。报告保存生成时使用的量表记录及规则依据，后续作答不会改变旧报告。

流程修复的接口、迁移和历史验证见 [修复验证说明](docs/fix-validation.md)；后续账号与班级改动分别见 [A01](docs/account-management.md)、[A02](docs/class-management.md)，设计决策见 [ADR](docs/adr.md)。[历史审视报告](docs/post-fix-review.md)保留当时的问题清单与结果，当前进度以本页和模块文档为准。

1. **AI 仅交互、不判风险**：`LlmService` 只产出共情回复与 `{summary, suggestion}`，各项症状程度、关注方向、安全与复核需求由固定版本 `RiskEngine` 计算；AI 补充不能覆盖规则。
2. **双轨筛查**：量表自评（客观分）+ AI 对话（辅助了解），风险以量表 + 规则为准。
3. **当前人工审核**：新版以 `SAFETY / REVIEW` 记录安全关注／普通复核，按本轮合并待办而非跨任务吞并；仅当前负责教师可审核；管理员无筛查数据权限。复核建议流程已由 T05 实施，已审核不代表确诊或风险解除。
4. **合规**：知情同意强制签署、管理端姓名脱敏、JWT 鉴权、HTTPS 部署建议（生产环境需配置）。
