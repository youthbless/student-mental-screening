# 技术架构分析报告（Technical Architecture Review）

> **项目名称：** 学生心理状态辅助筛查与预警系统
> **分析日期：** 2026-09-29
> **分析方法：** grill-with-docs 方法论，对技术架构进行逐层拆解与拷问

---

## 一、架构总览

### 1.1 系统定位

本系统是一个**辅助筛查**工具，不构成医学诊断。采用「双轨筛查 + AI 辅助交互 + 规则风险分级 + 人工审核」的机制，用于学生心理状态的初步筛查与预警处置。

### 1.2 技术栈概览

| 层级 | 技术选型 | 版本 |
|------|----------|------|
| **前端框架** | Vue | 3.5.13 |
| **构建工具** | Vite | 5.4.10 |
| **UI 组件库** | Element Plus | 2.8.4 |
| **状态管理** | Pinia | 2.2.4 |
| **路由** | Vue Router | 4.4.5 |
| **HTTP 客户端** | Axios | 1.7.7 |
| **图表** | ECharts | 5.5.1 |
| **后端框架** | Spring Boot | 3.2.5 |
| **语言** | Java | 17 (LTS) |
| **ORM** | MyBatis-Plus | 3.5.5 (Spring Boot 3 starter) |
| **数据库** | MySQL | 8.x |
| **认证** | JJWT | 0.12.5 |
| **密码加密** | BCrypt (spring-security-crypto) | - |
| **数据加密** | AES-256-GCM (自实现) | - |
| **工具库** | Hutool | 5.8.27 |
| **AI 服务** | 豆包（火山方舟）API + Mock 回退 | - |

### 1.3 项目结构

`
student-mental-screening/
├── pom.xml                          # 聚合父工程 (Spring Boot 3.2.5)
├── backend/                         # 后端模块
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/sms/
│       │   ├── SmsApplication.java  # 启动类
│       │   ├── common/              # 通用（异常、结果封装、枚举、工具）
│       │   ├── config/              # 配置类（Web、JWT、LLM、风险阈值等）
│       │   ├── controller/          # REST 控制器
│       │   ├── dto/                 # 数据传输对象
│       │   ├── entity/              # 数据库实体
│       │   ├── mapper/              # MyBatis-Plus Mapper
│       │   ├── security/            # 安全（JWT、拦截器、上下文、限流）
│       │   ├── service/             # 业务服务
│       │   │   └── llm/             # LLM 服务抽象与实现
│       │   └── vo/                  # 视图对象
│       └── resources/
│           ├── application.yml      # 主配置
│           ├── db/schema.sql        # 数据库初始化脚本
│           └── META-INF/spring.factories
├── frontend/                        # 前端模块 (Vue 3 + Vite)
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/                     # API 调用封装
│       ├── layout/                  # 布局组件
│       ├── router/                  # 路由配置
│       ├── store/                   # Pinia 状态管理
│       ├── utils/                   # 工具函数
│       ├── views/                   # 页面视图
│       ├── App.vue
│       └── main.js
├── docs/                            # 文档
│   ├── adr.md                       # 架构决策记录
│   ├── domain-model.md              # 领域模型
│   ├── grill-report.md              # 设计拷问报告
│   └── ...
├── .env.example                     # 环境变量模板
└── .gitignore
`

---

## 二、分层架构

### 2.1 后端分层

`
┌─────────────────────────────────────────────────────┐
│                  Controller 层                        │
│  Auth / Assessment / Chat / Consent / Dashboard /    │
│  RiskRecord / Scale                                  │
│  → 接收请求、调用 Service、返回 Result 包装            │
├─────────────────────────────────────────────────────┤
│                   Service 层                         │
│  Auth / Assessment / Chat / Consent / Dashboard /    │
│  RiskEngine / RiskRecord / Scale / LlmService        │
│  → 业务逻辑、事务管理、@Transactional                 │
├─────────────────────────────────────────────────────┤
│                   Mapper 层                          │
│  MyBatis-Plus BaseMapper<T>                          │
│  → 数据库 CRUD、分页                                 │
├─────────────────────────────────────────────────────┤
│                  数据库 (MySQL 8)                     │
└─────────────────────────────────────────────────────┘
`

### 2.2 前端分层

`
┌─────────────────────────────────────────────────────┐
│                   Views 层                           │
│  Login / Register / Student(Scale/Report/Chat/Crisis)│
│  Admin(Dashboard/RiskList)                           │
├─────────────────────────────────────────────────────┤
│                  Layout 层                           │
│  StudentLayout / AdminLayout                         │
│  → 侧边栏导航 + 顶栏用户菜单                         │
├─────────────────────────────────────────────────────┤
│                  Router 层                           │
│  Vue Router + beforeEach 守卫                        │
│  → 角色校验 + 知情同意强制跳转                       │
├─────────────────────────────────────────────────────┤
│                  Store 层                            │
│  Pinia userStore                                     │
│  → 用户状态、登录/注册/登出                          │
├─────────────────────────────────────────────────────┤
│                  API 层                              │
│  Axios 封装 + 拦截器                                 │
│  → 统一错误处理、401 跳转                            │
└─────────────────────────────────────────────────────┘
`

---

## 三、安全架构

### 3.1 认证与授权流程

`
                    ┌──────────────┐
                    │   客户端      │
                    └──────┬───────┘
                           │ 1. POST /api/auth/login
                           │    {username, password}
                           ▼
                    ┌──────────────┐
                    │ AuthController│
                    └──────┬───────┘
                           │ 2. AuthService.login()
                           │    查询用户 → BCrypt 校验
                           ▼
                    ┌──────────────┐
                    │   JwtUtil     │
                    │  生成 JWT     │
                    └──────┬───────┘
                           │ 3. 返回 token + 设置 HttpOnly Cookie
                           │    (SameSite=Lax, Secure 可配)
                           ▼
┌──────────────────────────────────────────────────────────┐
│  后续请求：Cookie 自动携带 sms_token                       │
│                                                          │
│  AuthInterceptor.preHandle()                             │
│    → 从 Cookie 或 Authorization Header 提取 token         │
│    → JwtUtil.parseToken() 解析                            │
│    → UserContext.set() 写入 ThreadLocal                   │
│    → @RequireRole 角色校验                                │
│    → UserContext.clear() 清理                             │
└──────────────────────────────────────────────────────────┘
`

### 3.2 安全措施清单

| 措施 | 实现方式 | 位置 |
|------|----------|------|
| **密码加密** | BCrypt (强度 10) | AuthService.BCRYPT |
| **JWT 签名** | HMAC-SHA256 | JwtUtil |
| **Cookie 安全** | HttpOnly + SameSite=Lax + Secure(可配) | AuthController.setAuthCookie() |
| **XSS 防护** | HttpOnly Cookie 防 JS 读取 | 全局认证策略 |
| **CSRF 防护** | SameSite=Lax 限制跨站 Cookie | 全局认证策略 |
| **接口限流** | 内存令牌桶（用户级 20次/分，IP 级 5次/分注册） | RateLimiter |
| **数据加密** | AES-256-GCM（聊天记录） | EncryptionUtil + ChatService |
| **参数校验** | Jakarta Validation (@NotBlank 等) | DTO 层 |
| **全局异常** | @RestControllerAdvice 统一处理 | GlobalExceptionHandler |
| **审计日志** | AOP 切面 (@AuditLogAnnotation) | AuditLogAspect |
| **密钥分离** | JWT_SECRET ≠ ENCRYPTION_KEY，启动校验 | StartupConfigValidator |
| **环境变量注入** | .env 文件 + EnvironmentPostProcessor | DotenvEnvironmentPostProcessor |
| **CORS 配置** | 可配 llowedOriginPatterns | WebConfig |
| **SQL 注入防护** | MyBatis-Plus 参数化查询 | 全局 |

### 3.3 角色权限模型 (RBAC)

| 角色 | 标识 | 权限范围 |
|------|------|----------|
| 学生 | STUDENT | 量表作答、查看报告、AI 对话、危机资源 |
| 心理咨询师 | COUNSELOR | 管理看板、风险审核 |
| 管理员 | ADMIN | 管理看板、风险审核 |

权限控制通过 @RequireRole 注解 + AuthInterceptor 实现。

---

## 四、数据流架构

### 4.1 核心业务流程：量表作答

`
学生 → 前端 Scale.vue
  → POST /api/scale/submit {scaleType, answers}
    → AuthInterceptor: JWT 校验 + 角色校验
    → ScaleService.submit() [@Transactional]
      → 1. ConsentService.hasAgreed() — 检查知情同意
      → 2. 计算总分 + 严重度
      → 3. ScaleRecord 入库
      → 4. RiskEngine.evaluate() — 纯规则风险分级
      → 5. 综合另一量表结果 (取较高风险)
      → 6. LlmService.analyze() — AI 生成摘要与建议
      → 7. Assessment 入库
      → 8. 非绿级 → RiskRecord 预警记录
    → 返回 AssessmentVO
`

### 4.2 核心业务流程：AI 对话

`
学生 → 前端 Chat.vue
  → POST /api/chat/send {content}
    → AuthInterceptor: JWT 校验
    → ChatService.send()
      → 1. 加密存储用户消息 (AES-256-GCM)
      → 2. 查询历史 → 解密 → 排除当前消息
      → 3. LlmService.empathyReply() — 调用 LLM
      → 4. 加密存储 AI 回复
      → 5. 返回明文回复
`

### 4.3 LLM 服务切换

`
┌─────────────────────────────────────────┐
│          LlmService (接口)               │
│  ┌───────────────┐  ┌────────────────┐  │
│  │ MockLlmServiceImpl │ DoubaoLlmServiceImpl│ │
│  │ (模板回复)     │  │ (火山方舟 API)  │  │
│  └───────────────┘  └────────────────┘  │
│         ↑ llm.provider=mock/doubao       │
│         @ConditionalOnProperty            │
└─────────────────────────────────────────┘
`

---

## 五、数据库设计

### 5.1 实体关系图

`
sys_user (1) ──── (N) consent_record
    │
    │ (1:N)
    ▼
scale_record (1) ──── (1) assessment
                           │
                           │ (1:0..1)
                           ▼
                      risk_record

chat_message         — 独立于评估流程
config_item          — 可配置项（风险阈值等）
audit_log            — 审计日志
`

### 5.2 核心表

| 表名 | 用途 | 关键约束 |
|------|------|----------|
| sys_user | 用户 | username UNIQUE |
| consent_record | 知情同意 | 版本号 + 同意状态 |
| scale_record | 量表作答 | answers 存 JSON |
| ssessment | 评估报告 | AI 摘要 + 风险等级 |
| isk_record | 风险预警 | 处置状态 PENDING/REVIEWED |
| chat_message | 对话消息 | AES-256-GCM 加密存储 |
| config_item | 可配置项 | config_key UNIQUE |
| udit_log | 审计日志 | 操作 + IP + 时间 |

---

## 六、配置管理

### 6.1 环境变量

| 变量 | 用途 | 是否必须 |
|------|------|----------|
| DB_PASSWORD | 数据库密码 | ✅ |
| JWT_SECRET | JWT 签名密钥 (≥32字节) | ✅ |
| ENCRYPTION_KEY | AES-256 加密密钥 (≥32字节) | ✅ |
| LLM_PROVIDER | LLM 提供者 (mock/doubao) | 否 (默认 mock) |
| DOUBAO_API_KEY | 火山方舟 API Key | 仅 doubao 模式 |
| DOUBAO_MODEL | 模型名称 | 否 |
| DOUBAO_ENDPOINT | API 端点 | 否 |
| SMS_COOKIE_SECURE | Cookie Secure 标志 | 否 (默认 false) |
| CORS_ORIGINS | 跨域来源 | 否 (默认 *) |

### 6.2 启动校验

StartupConfigValidator 在启动时执行以下校验：
1. JWT_SECRET 不能为空，长度 ≥ 32 字节
2. ENCRYPTION_KEY 不能为空，长度 ≥ 32 字节
3. JWT_SECRET ≠ ENCRYPTION_KEY（密钥分离）
4. LLM_PROVIDER=doubao 时 DOUBAO_API_KEY 不能为空

校验失败则**拒绝启动**，防止使用弱默认值运行。

---

## 七、前后端交互

### 7.1 统一响应格式

`json
{
  "code": 200,
  "message": "ok",
  "data": { ... }
}
`

### 7.2 状态码

| 代码 | 含义 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 |
| 401 | 未登录或登录已过期 |
| 403 | 无权限访问 |
| 404 | 资源不存在 |
| 500 | 系统内部错误 |
| 1001 | 请先签署知情同意书 |
| 1002 | 已签署过知情同意书 |
| 1003 | 用户名或密码错误 |
| 1004 | AI 服务暂不可用 |
| 1005 | 请求过于频繁 |
| 1006 | 用户名已被注册 |
| 1007 | 该学号已注册 |

### 7.3 前端请求拦截器

- withCredentials: true — 自动携带 httpOnly Cookie
- 响应 code === 200 → 返回 es.data
- 响应 code === 401 → 清除本地用户 + 跳转登录页
- 其他非 200 → ElMessage.error(res.message) + Promise.reject

### 7.4 前端路由守卫

- /login 和 /register → 放行
- 其他路由 → 调用 getMe() 验证登录状态
- 角色不匹配 → 重定向到对应首页
- 学生未签知情同意 → 强制跳转 /student/consent

---

## 八、架构拷问（Grilling）

### 8.1 优势

| 维度 | 评价 | 说明 |
|------|------|------|
| **技术栈选型** | ✅ 优秀 | Spring Boot 3 + Java 17 + Vue 3，全部处于活跃维护期 |
| **安全设计** | ✅ 全面 | HttpOnly Cookie、BCrypt、AES-256-GCM、密钥分离、启动校验 |
| **AI 边界** | ✅ 清晰 | AI 不判风险，规则引擎独立计算，可解释可追溯 |
| **LLM 抽象** | ✅ 灵活 | 接口 + 双实现 + 自动回退，可切换可降级 |
| **知情同意** | ✅ 合规 | 强制签署、版本号、支持撤回 |
| **风险分级** | ✅ 简洁 | 三级模型 + 危机项直判 + 可配置阈值 |
| **代码组织** | ✅ 清晰 | 分层明确、职责单一、命名规范 |

### 8.2 风险与不足

| 维度 | 评级 | 问题 |
|------|------|------|
| **测试覆盖** | ❌ 缺失 | src/test 目录无测试代码，风险引擎和核心服务无单元测试 |
| **通知机制** | ❌ 缺失 | 风险预警无邮件/短信/站内通知，RED 级响应延迟 |
| **会话管理** | ⚠️ 简单 | 无 JWT 刷新机制，过期需重新登录；无并发登录控制 |
| **数据备份** | ⚠️ 缺失 | 无自动备份策略，心理健康数据一旦丢失后果严重 |
| **日志审计** | ⚠️ 部分 | 审计日志有表有切面，但仅记录登录/注册/登出，缺少数据访问审计 |
| **分页一致性** | ⚠️ 不一致 | Assessment 已分页，但风险记录、聊天记录未分页 |
| **前端缓存** | ⚠️ 简单 | uthCache 全局变量，刷新后丢失，无持久化 |
| **错误处理** | ⚠️ 粗糙 | 前端统一 ElMessage.error，无错误分类和用户友好提示 |
| **配置热更新** | ⚠️ 缺失 | 风险阈值修改后需重启服务才能生效 |
| **容器化** | ❌ 缺失 | 无 Dockerfile、docker-compose，部署依赖手动配置 |

### 8.3 改进建议优先级

| 优先级 | 建议 | 预计工时 |
|--------|------|----------|
| P0 | 添加核心服务单元测试（RiskEngine、ScaleService、AuthService） | 2-3d |
| P0 | 危机预警通知机制（站内信 → 邮件） | 1-2d |
| P1 | JWT 刷新机制（refresh token） | 1d |
| P1 | 风险记录和聊天记录分页 | 0.5d |
| P1 | 风险阈值热更新（定时 reload config_item） | 0.5d |
| P2 | 容器化部署（Dockerfile + docker-compose） | 1d |
| P2 | 前端错误分类和友好提示 | 0.5d |
| P3 | 数据访问审计日志 | 1d |
| P3 | 数据库自动备份脚本 | 0.5d |

---

## 九、技术术语表（Glossary）

### 业务术语

| 术语 | 英文标识 | 定义 |
|------|----------|------|
| 量表 | Scale | 标准化心理测评工具。本项目使用 PHQ-9 和 GAD-7 |
| PHQ-9 | Patient Health Questionnaire-9 | 患者健康问卷 9 题版，筛查抑郁症严重程度 |
| GAD-7 | Generalized Anxiety Disorder-7 | 广泛性焦虑量表 7 题版，筛查焦虑症严重程度 |
| 风险等级 | RiskLevel | 三级：GREEN / YELLOW / RED |
| 危机项 | Crisis Item | PHQ-9 第 9 题（自伤/自杀意念），≥2 分直接判 RED |
| 评估 | Assessment | 一次量表作答后生成的完整报告 |
| 风险记录 | RiskRecord | 风险等级非 GREEN 时生成的预警记录 |
| 知情同意 | Informed Consent | 学生首次使用前必须签署的数据使用同意书 |
| 共情对话 | Empathy Chat | 学生与 AI 的心理支持性对话 |
| 双轨筛查 | Dual-Track Screening | 量表自评 + AI 对话并行 |
| 严重程度 | Severity | 基于量表总分：NONE/MILD/MODERATE/SEVERE |
| 脱敏 | Desensitization | 对真实姓名/手机号进行掩码处理 |
| 人工审核 | Human Review | 管理员/咨询师对风险预警的确认和处置 |

### 技术术语

| 术语 | 英文标识 | 定义 |
|------|----------|------|
| 风险引擎 | RiskEngine | 纯规则计算组件，基于量表阈值判定风险等级 |
| 大模型服务 | LlmService | 抽象接口，支持 Doubao 和 Mock 两种实现 |
| 火山方舟 | Volcengine Ark | 字节跳动 AI 推理服务平台 |
| JWT | JSON Web Token | 无状态鉴权令牌 |
| RBAC | Role-Based Access Control | 基于角色的访问控制 |
| BCrypt | - | 自适应密码哈希函数 |
| AES-256-GCM | - | 对称加密算法，用于聊天记录加密 |
| HttpOnly Cookie | - | 防 JS 读取的 Cookie 安全标志 |
| ThreadLocal | - | 线程本地变量，用于存储当前用户上下文 |
| AOP | Aspect-Oriented Programming | 面向切面编程，用于审计日志 |
| EnvironmentPostProcessor | - | Spring Boot 启动前加载 .env 文件 |

---

## 十、总结

该项目的**技术架构设计合理且成熟**：

1. **技术栈现代化** — Spring Boot 3 + Java 17 + Vue 3，全部处于 LTS/活跃维护期
2. **安全设计到位** — 从密码加密到数据加密、从 HttpOnly Cookie 到密钥分离，安全意识贯穿全局
3. **AI 边界清晰** — 「AI 不判风险」的架构决策负责任且可审计
4. **分层清晰** — Controller → Service → Mapper → DB，职责单一
5. **可扩展性强** — LLM 抽象、可配置阈值、Mock 回退，面向变化设计

**最需补课的三个领域：**
1. **质量保障** — 核心服务缺少单元测试，尤其是风险引擎
2. **通知机制** — 危机预警无通知，RED 级响应存在延迟风险
3. **运维就绪** — 缺少容器化、自动备份、配置热更新等生产级能力
