# 总架构说明（答辩 / 论文用）

核对日期：2026-11-02。本文描述当前单体实现的主路径与旁路边界，供答辩和论文画总图时引用。它不引入新的部署单元，也不改变 `RiskEngine` 或 `ScaleService` 的规则。

筛查结论由固定版本规则给出。大模型只生成文字。历史红黄绿三级见 [ADR-004](adr.md)（已标明被取代，原文保留）；现行维度见 [ADR-013](adr.md) 与 `RiskEngine`（版本 `screening-demo-20261016-v1`）。

## 1 两条路径

规则主路径决定是否形成报告和预警，并交给当前负责教师复核。AI 旁路只产生说明文字，不进入预警，也不覆盖规则。

```mermaid
flowchart TB
  subgraph rulePath [规则主路径]
    direction TB
    publish[教师发布筛查任务]
    consent[学生同意并进入任务内量表]
    engine[RiskEngine 固定版本规则]
    stored["assessment 与 risk_record"]
    review[当前负责教师复核]
    publish --> consent --> engine --> stored --> review
  end

  subgraph aiPath [AI 旁路]
    direction TB
    llm[LlmService]
    reportCopy[报告文案]
    chat[共情聊天]
    qa[知识问答]
    llm --> reportCopy
    llm --> chat
    llm --> qa
  end

  stored -.->|事务提交后才补写摘要与建议| reportCopy
  reportCopy -.->|不改规则字段、不新建预警| boundary[不覆盖规则且不进入预警]
  chat -.-> boundary
  qa -.-> boundary
```

读图时抓住三件事：

1. 教师发任务之后，学生在同意有效、任务未截止时提交 PHQ-9 / GAD-7。`ScaleService` 在事务内调用 `RiskEngine`，写入 `scale_record` 和 `assessment`；需要人工复核时写入或更新 `risk_record`。
2. `RiskEngine` 的输出是四块独立结果：关注方向、安全关注、人工复核需求、解释文本。它们不合并成「红 / 黄 / 绿」或「低 / 中 / 高风险」健康结论。新报告不写旧颜色等级。
3. `LlmService` 有三种调用，都在规则落库之外：报告摘要与建议（事务提交后补写，失败则保留兜底模板）、共情聊天、已审核知识条目上的问答。聊天和问答不写 `risk_record`。报告文案只更新摘要与建议字段。出现安全关注时，报告使用固定安全文案，不把模型输出当成预警依据。

管理员不走这条处置链。按 [ADR-011](adr.md)，管理员维护账号、班级关系、知识内容和求助资源，并只读查询管理与认证日志；教师在当前负责范围内查看预警、填写核实说明和处理建议。

## 2 主路径上的数据

| 步骤 | 谁 | 落到哪里 | 规则是否参与 |
| --- | --- | --- | --- |
| 发布任务 | 教师 | `screening_task` 与名单快照 | 不评分；只确定谁可以作答、批次和截止 |
| 同意与作答 | 学生 | 同意记录、`scale_record` | 未同意或已截止不能新提交 |
| 规则判定 | `RiskEngine` | 内存中的筛查决定，再写入报告 | 唯一决定关注方向、安全关注和复核需求 |
| 保存报告 | `ScaleService` | `assessment` | 保存当时规则版本和来源；旧报告不重算 |
| 形成预警 | `ScaleService` | `risk_record`（新记录为 SAFETY / REVIEW） | 仅当规则给出复核需求 |
| 复核 | 当前负责教师 | 更新该条预警的建议、说明和版本 | 已复核不能被覆盖；复核不能消除安全关注 |

`/teacher/risks` 对应教师复核页，`/teacher/statistics` 按任务统计当前范围内的完成情况与上述维度。`/teacher/dashboard` 是历史记录统计，颜色分布只含仍带旧颜色等级的报告，不能当成现行健康结论。

## 3 旁路不进预警

| 调用 | 入口 | 写入 | 明确不做 |
| --- | --- | --- | --- |
| `analyze` | 量表提交成功之后 | `assessment` 的摘要与建议 | 不改分数、程度、关注方向、安全关注、复核需求，不创建预警 |
| `empathyReply` | 学生共情聊天 | 聊天记录 | 不读取为预警，不参与 `RiskEngine` |
| `knowledgeAnswer` | 学生知识问答 | 不入库为筛查记录 | 只解释本次检索到的已审核条目；不覆盖规则 |

实现可在 Mock 与豆包之间切换。切换的是文案来源，不是判定来源。外部模型失败时，筛查数据保持已提交状态，页面显示兜底文字。

## 4 页面目录与角色

前端仍是一个 Vue 应用，后端仍是一个 Spring Boot 进程。本次只把教师实际打开的页面放到教师目录，与 ADR-011 的「管理员收敛、教师处置」一致。

| 角色 | 路由 | 页面目录 |
| --- | --- | --- |
| 学生 | `/student/...` | `frontend/src/views/student/` |
| 教师 | `/teacher/classes`、`/teacher/tasks`、`/teacher/dashboard`、`/teacher/statistics`、`/teacher/risks` | `frontend/src/views/teacher/` |
| 管理员 | `/admin/users`、`/admin/classes`、`/admin/knowledge`、`/admin/resources`、`/admin/audit-logs` | `frontend/src/views/admin/` |

旧地址 `/admin/dashboard`、`/admin/risks` 仍重定向到对应教师路由，权限不变：管理员进不了教师处置页，教师进不了管理员页。

## 5 论文里建议怎么写

可以用上面的图作为「系统总架构」或「规则与模型边界」。正文用一两句话即可：预警由固定版本规则产生，模型只生成学生可读的说明和对话；教师复核发生在规则落库之后。不要把 ADR-004 的绿 / 黄 / 红表当作当前结论。症状程度（NONE 至 SEVERE）是单份量表的分数分层，也不是全轮健康结论。

本系统是课程演示，不构成医学诊断，也不证明规则的临床有效性。
