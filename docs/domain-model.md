# 领域模型

## 常用术语

| 术语 | 含义 |
| --- | --- |
| 当前归属 | 学生现在所在的班级及该班当前负责教师 |
| 发布名单 | 发任务时保存的学生快照，后续分班不重写 |
| 个人批次 | 一个任务为一名学生分配的固定 `batchId` |
| 症状程度 | 单份量表的症状分层 |
| 关注方向 | 两份量表齐全后，按各自分数给出的方向 |
| 安全关注 | PHQ-9 第 9 题非零后的单独提示 |
| 人工复核 | 负责教师查看预警，保存核实说明和建议 |
| 共享摘要 | 学生按任务授权给教师的持续时间和生活影响 |
| 知识版本 | 一份独立保存的条目内容，审核登记绑定到该版本 |
| 求助目录 | 管理员核对并启用的求助资源 |

## 数据关系

```mermaid
flowchart LR
  T["负责教师"] --> C["school_class 当前班级"]
  C --> M["class_student 当前成员"]
  C --> S["screening_task 任务"]
  S --> P["screening_task_student 发布名单与批次"]
  P --> I["screening_intake 补充信息"]
  P -.->|按批次关联| R["scale_record 已提交量表"]
  R -.->|按记录 ID 取来源| A["assessment 报告"]
  A -.->|必要时形成| W["risk_record 预警"]
```

## 主要表

| 表 | 保存内容和约束 |
| --- | --- |
| `sys_user` | 账号、唯一学号、角色、启停和会话版本 |
| `school_class`、`class_student` | 一班一名负责教师，学生最多一个当前班级 |
| `screening_task`、`screening_task_student` | 任务、截止、发布名单及每人固定批次 |
| `screening_intake` | 批次补充信息、成年声明、共享状态。自述加密 |
| `consent_record` | 同意或撤回、版本和时间。最新记录决定当前同意 |
| `scale_record` | 用户、批次、量表类型、作答、分数、程度和题目版本。同人同批次同量表唯一 |
| `assessment` | 规则结果和当时的量表来源。AI 摘要及建议新写入时加密 |
| `risk_record` | 预警依据、教师建议、说明、复核状态和修订号 |
| `chat_message` | 本人陪伴聊天，正文加密 |
| `knowledge_article`、`knowledge_version` | 当前指针、版本、审核登记和启用状态 |
| `help_resource` | 资源内容、核对信息、修订号和启停 |
| `audit_log` | 操作人、动作和安全摘要所需信息 |
| `config_item` | 历史配置。新版筛查使用固定规则 |

班级、任务、补充信息、知识版本和求助资源有物理外键。作答、报告和预警用 ID 关联，查询时由业务校验。完整字段、索引和外键见 [schema.sql](../backend/src/main/resources/db/schema.sql)。

## 状态规则

- 新预警分为 `SAFETY` 和 `REVIEW`。待核实仍是 `PENDING`，完成后为 `REVIEWED`。
- 共享摘要同时检查任务授权、当前知情同意和教师范围。
- 条目修订后，新版本须重新登记审核才能启用。资源修订后须重新核对。
