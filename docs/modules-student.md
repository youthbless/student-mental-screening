# 学生端

学生从“我的筛查任务”开始，完成两份量表并查看报告。陪伴聊天、知识问答与求助资源各有自己的入口和权限。

<a name="screening-report"></a>

## S01、S03、S04 同意、作答和报告

1. 签署 2.0 知情同意。旧版 1.0 记录需要重新签署。
2. 打开教师分配且未截止的任务。保存补充信息并声明已满 18 岁。自述可留空，选项可不愿回答。
3. 依次填写 PHQ-9 和 GAD-7。服务器给每名学生分配固定批次，每份量表在同一批次只能提交一次。
4. 从任务打开本轮报告。任务链接按 `batchId` 定位该轮最新报告，历史详情按 `assessmentId` 定位所选报告，刷新后保留选择。重新进入任务可以恢复已提交的进度和安全提醒，未提交答案不保存。只完成 GAD-7 时，安全项显示尚未评估。

持续时间和生活影响默认不共享。学生可按任务授权或撤回，截止后仍可管理。单独授权时共享页面列出的已保存摘要，未保存的修改保留在表单中。撤回总同意会关闭全部任务共享，重新同意需要再次授权。历史记录会保留。

<a name="screening-report--当前规则与来源"></a>

### 固定规则

| 指标 | 规则 |
| --- | --- |
| 得分 | 每题 0–3 分。PHQ-9 为 0–27，GAD-7 为 0–21，两份分开计算 |
| PHQ-9 程度 | 0–4 无或极轻，5–9 轻度，10–14 中度，15–19 中重度，20–27 重度 |
| GAD-7 程度 | 0–4 无或极轻，5–9 轻度，10–14 中度，15–21 重度 |
| 关注方向 | 两份都提交后，按各自是否达到 10 分给出关注方向 |
| 安全关注 | PHQ-9 第 9 题非零时单独提示，无需等待另一份完成 |
| 人工复核 | 任一量表达到 10 分、安全项触发、明显或严重生活影响、明确主动求助 |

规则版本为 `screening-demo-20261016-v1`。未提供、不愿回答和不确定各自保留。旧报告沿用当时的颜色和依据。专业依据和待审核项见[专业审核材料](professional-review-package.md)。

<a name="screening-report--报告与复核兼容"></a>

### 保存和数据范围

- 作答、规则报告和所需预警在同一事务保存。已复核预警保留，后续有复核需要时可产生新待办。
- 事务提交后，服务仍在同一 HTTP 请求内生成并补写 AI 文案。报告先保存兜底内容。慢模型可能让页面先报超时，重新进入任务可恢复进度。
- 真实模型生成量表文案时接收本份题目、逐题得分和总分。安全项触发时使用固定文案，跳过模型。自述和结构化补充信息留在系统内。
- 新写入的作答、自述和 AI 摘要与建议加密存储。完整报告、自述和聊天只开放给本人，教师按[授权范围](modules-teacher.md#teacher-results)读取摘要。

<a name="screening-report--表与接口"></a>

### 接口

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/consent/latest` | 查看当前同意状态 |
| `POST /api/consent/agree` · `POST /api/consent/withdraw` | 同意或撤回 |
| `GET /api/student/tasks/{id}/intake` | 读补充信息，截止后仍可查 |
| `PUT /api/student/tasks/{id}/intake` | 保存未截止任务的补充信息 |
| `PUT /api/student/tasks/{id}/sharing` | 用 `shareSummary` 管理本人任务共享 |
| `GET /api/scale/questions/{type}` | 读取指定量表题目 |
| `POST /api/scale/submit` | 提交 `batchId`、`scaleType` 和 `answers` |
| `GET /api/scale/batch/{batchId}` | 恢复本人已提交量表概要，返回本轮最新报告 `assessmentId` 和 `safetyConcern` |
| `GET /api/assessment/list` · `GET /api/assessment/latest` · `GET /api/assessment/{id}` | 读取本人报告 |

<a name="screening-report--升级与验证"></a>

升级见[数据库升级](deployment-readiness.md#数据库升级)。复现用 [初筛验证脚本](../backend/src/test/scripts/verify-screening-report.py)。

<a name="knowledge-query"></a>

## S05 陪伴聊天和知识问答

陪伴聊天在“心理陪伴”页。陪伴聊天发送当前消息和近期对话给模型，历史加密保存，可分页和清空。发送断线或超时时，页面会重新读取聊天历史并提示核对送达状态。知识问答在“已审核知识”页，与条目浏览同页，问答记录只在当前页面，刷新会清空。

1. 学生登录后可在“已审核知识”页浏览或搜索已启用的条目，未签署同意时只能浏览；生成知识回答需要有效同意，提问区仅在已同意时显示。
2. 命中危机关键词时返回固定安全提示，跳过检索和模型。陪伴聊天同样有该提示，两条路径都不建教师预警。
3. 服务器在最多 200 条可用知识中本地检索，最多选 3 条。无匹配时显示资料不足。真实模型收到学生问题和命中的审核资料。
4. 服务只接受本次检索结果内的引用。模型失败或引用不合格时显示资料原文。请求失败单独提示。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/knowledge/search` | 学生浏览或搜索已启用的当前版本。关键词最多 80 字，`limit` 为 1–50 |
| `POST /api/knowledge/ask` | 提交 `content`，1–500 字。返回 `answer`、`sources` 和三种状态标记 |
| `POST /api/chat/send` | 发送陪伴消息 |
| `GET /api/chat/history` · `DELETE /api/chat/history` | 读取或清空本人陪伴聊天历史 |

普通知识问答每用户每分钟 20 次，第 21 次返回业务码 1005。陪伴聊天使用独立额度。问答命中危机关键词时不占普通额度。返回的 `crisis`、`insufficient`、`degraded` 分别表示安全提示、资料不足和已降级。未同意或已撤回时，普通问答返回业务码 1001。

复现用 [知识问答验证脚本](../backend/src/test/scripts/verify-knowledge-query.py)。

<a name="s06"></a>

## S06 求助资源

已登录学生可查看启用且核对完整的目录，无需先同意筛查。目录为空或读取失败时，固定紧急提示仍显示。见[资源说明](modules-admin.md#help-resources--学生读取与固定提示)。
