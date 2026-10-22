# 领域模型与术语表（Domain Model & Glossary）

> **项目名称：** 学生心理状态辅助筛查与预警系统
> **更新日期：** 2026-10-22（补充 A03 知识版本与专业审核登记、T05 建议与修订号、T06 当前范围任务统计）

---

## 一、领域术语表（Glossary）

### 核心业务术语

| 术语 | 英文标识 | 定义 |
|------|----------|------|
| 量表 | Scale | 标准化的心理测评工具。本项目使用 PHQ-9 和 GAD-7 两种量表 |
| PHQ-9 | Patient Health Questionnaire-9 | 患者健康问卷 9 题版，用于初筛抑郁症状程度 |
| GAD-7 | Generalized Anxiety Disorder-7 | 广泛性焦虑量表 7 题版，用于初筛焦虑症状程度 |
| 风险等级 | RiskLevel | GREEN / YELLOW / RED 仅作为历史记录保留；新版分别表达关注方向、安全关注及复核需求，不写旧颜色等级 |
| 危机项 | Crisis Item | PHQ-9 第 9 题（自伤/自杀意念），新版非零单列安全关注，需进一步专业评估，不直接认定当前即刻危险 |
| 评估 | Assessment | 一次量表作答后生成的完整评估报告，保存来源、规则版本、各项筛查维度和补充信息快照；AI 说明仅作为单份补充 |
| 风险记录 | RiskRecord | 新版本轮需要人工复核时产生的 SAFETY/REVIEW 待办；旧颜色记录保留，已复核不消除安全关注 |
| 知情同意 | Informed Consent | 学生新版用途需有效 2.0 同意，逐任务摘要共享另选且默认关闭；撤回总同意同时关闭全部共享 |
| 共情对话 | Empathy Chat | 学生与 AI 进行的心理支持性对话，AI 仅提供共情不参与诊断 |
| 双轨筛查 | Dual-Track Screening | 量表自评（客观数据）加 AI 对话（辅助了解）的双重筛查机制 |
| 严重程度 | Severity | 基于量表总分的严重度分级：NONE / MILD / MODERATE / SEVERE |
| 脱敏 | Desensitization | 对真实姓名进行掩码处理以保护隐私 |
| 人工审核 | Human Review | 仅当前负责教师可审核预警；写入前重新核对学生与班级归属，建议与必填说明已由 T05 实施，待核实保持 PENDING，完成后锁定 |
| 作答记录 | ScaleRecord | 学生一次量表作答的原始数据，包含各题得分 JSON |
| 班级 | SchoolClass | 单层班级；每班一名启用的负责教师，同一教师可负责多班 |
| 学生当前归属 | ClassStudent | 学生最多归属一个班级，移班覆盖当前关系；不作为任务发布时的历史名单 |
| 筛查任务 | ScreeningTask | 教师面向一个负责班级立即发布的双量表任务，截止后不接受新提交 |
| 任务名单 | ScreeningTaskStudent | 发布时快照；每项任务的每名学生固定绑定一轮，移班不改写名单 |
| 知识条目 | KnowledgeArticle | 管理员维护的心理知识当前版本指针、启用状态和并发修订号；仅启用已登记完整专业审核的版本 |
| 知识版本 | KnowledgeVersion | 不可覆盖的正文与来源快照；正文修订新增版本，旧版本及审核只读保留 |
| 专业审核登记 | Professional Review Registration | 管理员为当前知识版本登记一次外部审核人、日期和依据；与录入管理员分开，不自动启用 |
| 审计日志 | AuditLog | 登录等操作由 AOP 记录；账号、班级及知识内容维护由服务在业务事务内记录，失败时一起回滚 |

### 技术术语

| 术语 | 英文标识 | 定义 |
|------|----------|------|
| 风险引擎 | RiskEngine | 纯规则计算组件，基于量表阈值判定风险等级，不依赖 LLM |
| 大模型服务 | LLM Service | 抽象接口，当前支持 Doubao（火山方舟）和 Mock 两种实现 |
| 火山方舟 | Volcengine Ark | 字节跳动旗下的 AI 推理服务平台，提供豆包大模型 API |
| JWT | JSON Web Token | 带会话版本的签名令牌；每次请求与数据库中的启用状态、角色和会话版本核对 |
| RBAC | Role-Based Access Control | 固定角色：STUDENT 访问本人学生端；COUNSELOR 访问当前负责班级、预警和统计；ADMIN 管理账号、班级关系及知识内容 |

---

## 二、领域实体关系

```text
sys_user (1) --- (N) consent_record
   |
   | (1:N)
   v
scale_record (1) --- (1) assessment
                         |
                         | (1:0..1)
                         v
                    risk_record

sys_user (COUNSELOR, 1) --- (N) school_class
school_class (1) --- (N) class_student
sys_user (STUDENT, 1) --- (0..1) class_student

knowledge_article (1) --- (N) knowledge_version
sys_user (ADMIN, 1) --- (N) knowledge_version   — 录入管理员及审核登记管理员

chat_message         — 独立于评估流程
config_item          — 保留历史配置；新版规则不读取旧颜色阈值
audit_log            — AOP 及账号、班级、知识内容维护事务中的审计
```

### 实体属性详情

#### sys_user（用户）
- id: BIGINT 主键
- username: VARCHAR(50) 登录名
- password: VARCHAR(100) BCrypt 加密
- real_name: VARCHAR(50) 真实姓名（可脱敏）
- role: VARCHAR(20) STUDENT / COUNSELOR / ADMIN
- enabled: TINYINT(1)，是否启用，默认 1
- token_version: BIGINT，会话版本，默认 0；启停、密码重置和角色变更时递增
- student_no: VARCHAR(50) 学号，可空唯一索引；学生必须填写，角色变更保留已有值
- phone: VARCHAR(20) 手机号
- created_at: DATETIME

#### school_class（班级）
- id: BIGINT 主键
- class_name: VARCHAR(80)，非空、唯一；可修改而不更换班级 ID
- teacher_id: BIGINT，非空外键，指向 sys_user；角色与启用状态由维护事务校验
- created_at / updated_at: DATETIME
- 负责班级的教师停用或转角色前须改派教师；只允许删除没有学生且未被其他业务引用的班级

#### class_student（学生当前归属）
- student_id: BIGINT 主键、外键，指向 sys_user；约束每名学生最多一个当前班级
- class_id: BIGINT 非空外键，指向 school_class
- assigned_at: DATETIME，最近一次分配或移班时间
- 停用学生保留归属，仍可移出；在班学生改为其他角色前须先移出
- 移班提交 expectedClassId 与当前归属核对；不一致返回 409，不覆盖其他管理员的变更
- 教师名单、预警和统计按当前关系授权；任务名单快照已独立实现，不用当前归属替代历史任务名单

#### consent_record（知情同意记录）
- id: BIGINT 主键
- user_id: BIGINT 外键
- version: VARCHAR(20) 同意书版本
- agreed: TINYINT(1) 是否同意
- agreed_at: DATETIME 同意时间
- created_at: DATETIME

#### scale_record（量表作答记录）
- id: BIGINT 主键
- user_id: BIGINT 外键
- questionnaire_version: VARCHAR(60)，新作答的演示题目文本版本；旧记录未记录
- scale_type: VARCHAR(20) PHQ9 / GAD7
- answers: TEXT JSON 数组
- total_score: INT
- severity: VARCHAR(20) NONE/MILD/MODERATE/SEVERE
- created_at: DATETIME

#### assessment（评估报告）
- id: BIGINT 主键
- user_id: BIGINT 外键
- scale_record_id: BIGINT 外键
- ai_summary: TEXT AI 摘要
- ai_suggestion: TEXT AI 建议
- rule_version / focus_direction / safety_concern / review_required / review_reasons / intake_snapshot：新版报告的固定规则和结构化快照
- risk_level: VARCHAR(20)，仅历史 GREEN/YELLOW/RED；新版为空
- created_at: DATETIME

#### risk_record（风险预警记录）

T04 按记录的 `assessment_id` 精确读取来源，同一学生、任务固定批次与全部来源必须匹配；已复核记录不替换为后来报告，待复核可随同轮提交更新依据。当前班级教师接手预警，包括尚未复核的历史预警必要依据，原教师的新查询失权；T03 仍独立要求任务与学生双重范围。详情不读取原始原因、私密补充信息、AI 或答案；旧版／未知版本／来源不完整不按当前界值补算。见 [教师预警](teacher-alerts.md)与 ADR-015。
- id: BIGINT 主键
- user_id: BIGINT 外键
- assessment_id: BIGINT 外键
- batch_id / task_id / rule_version：新版所属轮次、任务和规则
- level: VARCHAR(20)，新版 SAFETY/REVIEW；历史 RED/YELLOW 保留
- reason: VARCHAR(500) 原始触发原因，历史原值保留；T04 教师查询不读取此字段，改为固定安全／一般／依据缺失提示
- status: VARCHAR(20) PENDING/REVIEWED
- reviewer_id: BIGINT 最近保存／完成记录的教师 ID
- review_remark: VARCHAR(500) 最近核实说明，新保存必填，旧文本原值保留
- review_suggestion: VARCHAR(40) 四类显式处理建议，旧记录为 NULL
- review_version: BIGINT NOT NULL DEFAULT 0，依据或处理记录更新时递增
- review_basis_version: BIGINT 最近说明保存时的版本，后续依据改变则标记说明已过时
- review_updated_at: DATETIME 最近保存时间；待核实也记录此时间
- reviewed_at: DATETIME 完成复核时间；待核实保持 NULL。T05 迁移及并发语义见 [复核建议](teacher-review.md)与 ADR-016
- created_at: DATETIME

#### chat_message（共情对话消息）
- id: BIGINT 主键
- user_id: BIGINT 外键
- role: VARCHAR(20) USER / ASSISTANT
- content: TEXT 消息内容
- created_at: DATETIME

#### config_item（可配置项）
- id: BIGINT 主键
- config_key: VARCHAR(100) UNIQUE
- config_value: VARCHAR(200)
- description: VARCHAR(255)

#### knowledge_article（知识条目）
- id: BIGINT 主键
- current_version: INT，当前版本指针，指向 knowledge_version.version
- revision: BIGINT，正文、审核及启停共用的并发修订号，条件更新时递增
- enabled: TINYINT(1)，仅当前版本已登记完整专业审核时可启用；正文修订后自动停用
- created_at / updated_at: DATETIME

#### knowledge_version（知识版本与专业审核登记）
- id: BIGINT 主键
- article_id: BIGINT 外键，指向 knowledge_article；不级联删除
- version: INT，与 article_id 组成唯一键；历史版本只读
- title / category / manifestations / assessment_guide / applicability：正文纯文本及适用范围
- source_name / source_url：来源名称与不含账号密码的 HTTP(S) 网址
- created_by: BIGINT 外键，录入管理员，与专业审核人分开
- created_at: DATETIME
- reviewer_name / reviewed_on / review_evidence：外部专业审核人、审核日期及依据，仅登记一次
- review_recorded_by / review_recorded_at：登记审核的管理员及时间，管理员角色由写入事务复核

#### audit_log（审计日志）
- id: BIGINT 主键
- user_id: BIGINT 外键
- action: VARCHAR(100)
- detail: VARCHAR(500)
- ip: VARCHAR(50)
- created_at: DATETIME

## 教师任务与个人轮次（2026-10-16）

`school_class (1) → (N) screening_task (1) → (N) screening_task_student`。任务属于发布班级，发布者留档；任务列表按班级当前负责人授权。名单以 `(task_id, student_id)` 为主键，个人 `batch_id` 全局唯一，原 `scale_record` 继续用用户、批次和量表类型唯一约束。完成状态从该学生同一批次的两份量表推导；历史无任务记录不补任务、不补交。学生不能自行创建轮次。发布快照及截止并发边界见 [筛查任务](screening-tasks.md)，决策见 ADR-012。

## 版本化初筛与授权（2026-10-16）

`screening_intake` 与个人任务批次对应，保存自述密文、可选结构化信息、成人自我声明和逐任务共享状态。未提供／不愿回答／不确定不推成无影响或不需帮助。首次量表提交后内容固定，共享可单独撤回；总同意撤回关闭全部共享。新报告保存当时规则、字段和来源；原旧报告不重算。教师摘要读取已由 2026-10-18 的 [T03](teacher-results.md)实现：任务班级与学生当前班级的负责人双重匹配，独立最小投影，不返回报告／答案／自述／AI／聊天／求助选择；持续时间和影响需当前任务共享及最新 2.0 同意，SQL 未授权投影 NULL。旧颜色看板排除新版报告，按任务分类统计已由 [T06](task-statistics.md)补充：当前范围每人本轮计数，完整分布仅计受支持且有效的保存依据，未完成与旧版／未知／缺失单列，安全独立、待办条数与人数分开。具体定义与迁移见 [初筛与报告](screening-report.md)，决策见 ADR-013。

## 知识版本与专业审核（2026-10-22）

`knowledge_article (1) → (N) knowledge_version`。条目通过 `current_version` 指向唯一当前正文，`revision` 统一保护正文、审核和启停；任何正文修订都新增不可覆盖版本并自动停用，旧审核不能授权新正文。审核只对当前版本登记一次，外部审核人与录入管理员分别保存，登记后仍需显式启用。模块只提供管理员维护，启用内容尚未接入学生查询或 AI 检索。表结构、接口与验证见 [知识内容](knowledge-management.md)，决策见 ADR-018。
