# 领域模型与术语表（Domain Model & Glossary）

> **项目名称：** 学生心理状态辅助筛查与预警系统
> **更新日期：** 2026-09-24

---

## 一、领域术语表（Glossary）

### 核心业务术语

| 术语 | 英文标识 | 定义 |
|------|----------|------|
| 量表 | Scale | 标准化的心理测评工具。本项目使用 PHQ-9 和 GAD-7 两种量表 |
| PHQ-9 | Patient Health Questionnaire-9 | 患者健康问卷 9 题版，用于筛查抑郁症严重程度 |
| GAD-7 | Generalized Anxiety Disorder-7 | 广泛性焦虑量表 7 题版，用于筛查焦虑症严重程度 |
| 风险等级 | RiskLevel | 三级分类：GREEN（安全）/ YELLOW（关注）/ RED（危机） |
| 危机项 | Crisis Item | PHQ-9 第 9 题（自伤/自杀意念），得分大于等于2直接判定为RED |
| 评估 | Assessment | 一次量表作答后生成的完整评估报告，包含 AI 摘要、建议和风险等级 |
| 风险记录 | RiskRecord | 当风险等级非 GREEN 时生成的预警记录，等待人工审核处置 |
| 知情同意 | Informed Consent | 学生首次使用前必须签署的数据使用与隐私同意书 |
| 共情对话 | Empathy Chat | 学生与 AI 进行的心理支持性对话，AI 仅提供共情不参与诊断 |
| 双轨筛查 | Dual-Track Screening | 量表自评（客观数据）加 AI 对话（辅助了解）的双重筛查机制 |
| 严重程度 | Severity | 基于量表总分的严重度分级：NONE / MILD / MODERATE / SEVERE |
| 脱敏 | Desensitization | 对真实姓名进行掩码处理以保护隐私 |
| 人工审核 | Human Review | 管理员或咨询师对风险预警记录进行确认、干预和标记处置 |
| 作答记录 | ScaleRecord | 学生一次量表作答的原始数据，包含各题得分 JSON |
| 审计日志 | AuditLog | 系统操作记录（当前预留，尚未实现） |

### 技术术语

| 术语 | 英文标识 | 定义 |
|------|----------|------|
| 风险引擎 | RiskEngine | 纯规则计算组件，基于量表阈值判定风险等级，不依赖 LLM |
| 大模型服务 | LLM Service | 抽象接口，当前支持 Doubao（火山方舟）和 Mock 两种实现 |
| 火山方舟 | Volcengine Ark | 字节跳动旗下的 AI 推理服务平台，提供豆包大模型 API |
| JWT | JSON Web Token | 用于接口鉴权的无状态令牌 |
| RBAC | Role-Based Access Control | 基于角色的访问控制，本项目角色：STUDENT / ADMIN |

---

## 二、领域实体关系

`
sys_user (1) --- (N) consent_record
   |
   | (1:N)
   v
scale_record (1) --- (1) assessment
                         |
                         | (1:0..1)
                         v
                    risk_record

chat_message         — 独立于评估流程
config_item          — 可配置项（风险阈值等）
audit_log            — 审计日志（预留未使用）
`

### 实体属性详情

#### sys_user（用户）
- id: BIGINT 主键
- username: VARCHAR(50) 登录名
- password: VARCHAR(100) BCrypt 加密
- real_name: VARCHAR(50) 真实姓名（可脱敏）
- role: VARCHAR(20) STUDENT / ADMIN
- student_no: VARCHAR(50) 学号
- phone: VARCHAR(20) 手机号
- created_at: DATETIME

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
- risk_level: VARCHAR(20) GREEN/YELLOW/RED
- created_at: DATETIME

#### risk_record（风险预警记录）
- id: BIGINT 主键
- user_id: BIGINT 外键
- assessment_id: BIGINT 外键
- level: VARCHAR(20) RED/YELLOW
- reason: VARCHAR(500) 触发原因
- status: VARCHAR(20) PENDING/REVIEWED
- reviewer_id: BIGINT 审核人 ID
- review_remark: VARCHAR(500) 审核备注
- reviewed_at: DATETIME 审核时间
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

#### audit_log（审计日志）
- id: BIGINT 主键
- user_id: BIGINT 外键
- action: VARCHAR(100)
- detail: VARCHAR(500)
- ip: VARCHAR(50)
- created_at: DATETIME
