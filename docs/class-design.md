# 三个核心用例的类设计

核对日期：2026-10-29。依据当前工作区源码整理，描述代码的静态结构，不表示本机已运行该版本或已完成部署。

三个核心用例取自需求附件，沿用其编号与名称：

| 编号 | 用例名 | 主参与者 | 本次设计的核心行为 |
| --- | --- | --- | --- |
| UC-1 | 完成心理状态初筛 | 学生 | 读取题目、提交整份量表、生成报告、必要时产生待复核预警 |
| UC-2 | 复核结果并填写建议 | 教师 | 查看预警列表与依据、提交处理建议与核实说明 |
| UC-3 | 发布筛查任务 | 教师 | 选择班级、设定截止时间、生成名单快照 |

本文回答三个问题：从用例里识别出哪些类、每类承担什么职责、类之间怎么关联。第 3 节的类表采用“类名纵向合并、属性逐行展开”的形式，可直接复制进 Word 并保留合并单元格；第 7 节按用例给三张模块类图，再按实体给一张。

<style>
.cls { border-collapse: collapse; width: 100%; margin: 12px 0; font-size: 14px; }
.cls th { background: #4F81BD; color: #FFFFFF; font-weight: 700; text-align: center; padding: 7px 8px; border: 1px solid #FFFFFF; }
.cls td { border: 1px solid #C9D5E6; padding: 6px 8px; background: #FFFFFF; vertical-align: middle; }
.cls td.c { background: #5B9BD5; color: #FFFFFF; font-weight: 700; text-align: center; }
.cls tr:nth-child(even) td:not(.c) { background: #F3F7FC; }
</style>

## 1 设计方法

采用「用例驱动 + 三层归类」。先按每个用例的场景叙述抽名词与动词，得到候选类；再用三层职责筛一遍：边界类负责界面与请求承接，控制类负责用例流程编排，实体类负责需要长期保存的数据。传输对象（DTO／VO）不属于三层，单列一类。最后按「一个用例一条主控制链」确定关联关系。

判断依据只有两条：用例里必须发生的行为，以及代码里真实存在并能对应上文件的类。代码中没有的类不补画，改用注释说明该概念落在哪张表或哪个静态方法上。

## 2 类识别与取舍

### 2.1 从用例抽取候选类

| 用例 | 场景中的名词 | 场景中的动词 |
| --- | --- | --- |
| UC-1 | 学生、任务、补充信息、量表、题目、作答、总分、程度、报告、关注方向、安全关注、复核需求、待复核预警 | 进入作答、加载题目、提交、校验、计分、分级、生成摘要、写报告、建预警 |
| UC-2 | 教师、预警、依据、量表分数、处理建议、核实说明、版本 | 分页查询、查看依据、判断可见性、提交复核、写审计 |
| UC-3 | 教师、班级、学生、任务、截止时间、名单快照、批次 | 选择班级、设定截止、校验时间、保存任务、写快照、写审计 |

### 2.2 取舍结论

| 候选概念 | 处理 | 理由 |
| --- | --- | --- |
| 量表方案／量表模板 | 不建类，由 `ScaleCatalog` 静态目录承担 | 题目固定为 PHQ-9／GAD-7 两套，无可配置方案；版本只记在作答记录上 |
| 筛查轮次／批次 | 不建类，用 `batch_id` 字符串 | 除标识外无独立属性；`screening_intake` 直接以 `batch_id` 作主键 |
| 名单快照 | 不建 Java 类 | `screening_task_student` 由 `ScreeningTaskMapper.snapshot` 直接 `INSERT…SELECT`，没有实体 |
| 复核记录（历史） | 不建类，`RiskRecord` 只保留最近一次 | 需求是「结果与建议」，没有逐次复核正文的留存要求 |
| 风险分级 | 独立控制—领域类 `RiskEngine` | 规则要有固定版本号，且不能与提交事务的编排混在一处。现行输出是关注方向、安全关注、复核需求等独立维度（ADR-013），历史红黄绿不作为健康结论 |
| 报告装配 | 静态工厂 `AssessmentViewFactory` | 只做实体到 VO 的映射，无状态、无需注入 |
| 教师数据范围 | 独立组件 `TeacherDataScope` | 三个查询入口共用同一段可见性判断，避免各写一遍 |
| 题目 | 值对象 `dto.Question` | 题干、选项、序号一起传输，没有标识与生命周期 |

## 3 类表

### 3.1 边界类

表 3-1　边界类的属性

<table class="cls">
<thead><tr><th style="width:20%">类</th><th style="width:22%">属性</th><th style="width:20%">类型</th><th>说明</th></tr></thead>
<tbody>
<tr><td class="c" rowspan="5">ScaleVue</td><td>type</td><td>string</td><td>当前选择的量表类型，已提交的类型禁选</td></tr>
<tr><td>questions</td><td>数组</td><td>当前量表的题目列表，由后端返回</td></tr>
<tr><td>batchId</td><td>string</td><td>本任务下该学生的筛查批次标识</td></tr>
<tr><td>answers</td><td>数组</td><td>逐题得分，初始为 null，提交前须填满</td></tr>
<tr><td>completedTypes</td><td>数组</td><td>本批次已提交的量表类型，用来禁用选项</td></tr>
<tr><td class="c" rowspan="4">RiskListVue</td><td>reviewContext</td><td>RiskRecordVO</td><td>当前复核依据，提交时取其中的版本号</td></tr>
<tr><td>reviewSuggestion</td><td>string</td><td>四类处理建议之一，必选</td></tr>
<tr><td>reviewRemark</td><td>string</td><td>核实说明，必填且不超过 500 字</td></tr>
<tr><td>reviewAcknowledged</td><td>boolean</td><td>已阅读依据的勾选项，未勾选不可提交</td></tr>
<tr><td class="c" rowspan="4">TasksVue</td><td>form</td><td>对象</td><td>发布表单：班级、标题、截止时间</td></tr>
<tr><td>classes</td><td>数组</td><td>可选班级，含各班学生数</td></tr>
<tr><td>tasks</td><td>数组</td><td>任务分页列表，含完成数量</td></tr>
<tr><td>results</td><td>数组</td><td>任务结果抽屉的数据</td></tr>
</tbody>
</table>

### 3.2 控制类

表 3-2　控制类的属性（注入引用）

<table class="cls">
<thead><tr><th style="width:20%">类</th><th style="width:22%">属性</th><th style="width:20%">类型</th><th>说明</th></tr></thead>
<tbody>
<tr><td class="c" rowspan="1">ScaleController</td><td>scaleService</td><td>ScaleService</td><td>量表业务对象，构造器注入</td></tr>
<tr><td class="c">RiskRecordController</td><td>riskRecordService</td><td>RiskRecordService</td><td>复核业务对象，构造器注入</td></tr>
<tr><td class="c" rowspan="2">TeacherTaskController</td><td>service</td><td>ScreeningTaskService</td><td>任务业务对象</td></tr>
<tr><td>results</td><td>TeacherTaskResultService</td><td>结果查询对象，与发布分离</td></tr>
<tr><td class="c" rowspan="9">ScaleService</td><td>scaleRecordMapper</td><td>ScaleRecordMapper</td><td>作答记录访问对象</td></tr>
<tr><td>assessmentMapper</td><td>AssessmentMapper</td><td>报告访问对象</td></tr>
<tr><td>riskRecordMapper</td><td>RiskRecordMapper</td><td>预警访问对象</td></tr>
<tr><td>consentService</td><td>ConsentService</td><td>知情同意校验对象</td></tr>
<tr><td>riskEngine</td><td>RiskEngine</td><td>规则引擎对象，决定分级</td></tr>
<tr><td>llmService</td><td>LlmService</td><td>模型服务接口，只出摘要与建议</td></tr>
<tr><td>userMapper</td><td>UserMapper</td><td>账号行锁的访问对象</td></tr>
<tr><td>taskService</td><td>ScreeningTaskService</td><td>任务可作答状态校验对象</td></tr>
<tr><td>intakeService</td><td>ScreeningIntakeService</td><td>补充信息读取对象</td></tr>
<tr><td class="c" rowspan="6">RiskRecordService</td><td>risks</td><td>RiskRecordMapper</td><td>预警访问对象</td></tr>
<tr><td>users</td><td>UserMapper</td><td>学生账号行锁对象</td></tr>
<tr><td>classes</td><td>SchoolClassMapper</td><td>班级行锁对象</td></tr>
<tr><td>students</td><td>ClassStudentMapper</td><td>班级关系行锁对象</td></tr>
<tr><td>logs</td><td>AuditLogMapper</td><td>审计写入对象</td></tr>
<tr><td>scope</td><td>TeacherDataScope</td><td>教师可见范围判定对象</td></tr>
<tr><td class="c" rowspan="5">ScreeningTaskService</td><td>tasks</td><td>ScreeningTaskMapper</td><td>任务与名单快照访问对象</td></tr>
<tr><td>classes</td><td>SchoolClassMapper</td><td>班级行锁对象</td></tr>
<tr><td>users</td><td>UserMapper</td><td>管理员集合与教师账号锁对象</td></tr>
<tr><td>audits</td><td>AuditLogMapper</td><td>审计写入对象</td></tr>
<tr><td>scope</td><td>TeacherDataScope</td><td>教师可见范围判定对象</td></tr>
<tr><td class="c" rowspan="3">TeacherClassService</td><td>classes</td><td>SchoolClassMapper</td><td>班级分页对象</td></tr>
<tr><td>students</td><td>ClassStudentMapper</td><td>班级学生分页对象</td></tr>
<tr><td>scope</td><td>TeacherDataScope</td><td>教师可见范围判定对象</td></tr>
</tbody>
</table>

表 3-3　控制类的主要方法

<table class="cls">
<thead><tr><th style="width:20%">类</th><th style="width:26%">方法</th><th style="width:20%">返回类型</th><th>说明</th></tr></thead>
<tbody>
<tr><td class="c" rowspan="3">ScaleController</td><td>questions(type)</td><td>Result</td><td>返回指定量表的题目列表</td></tr>
<tr><td>submit(req)</td><td>Result</td><td>提交整份作答，返回报告视图</td></tr>
<tr><td>batch(batchId)</td><td>Result</td><td>返回本批次已提交类型与完成标记</td></tr>
<tr><td class="c" rowspan="4">RiskRecordController</td><td>list(status)</td><td>Result</td><td>不分页的预警列表</td></tr>
<tr><td>page(...)</td><td>Result</td><td>分页查询，支持状态、任务、关键词</td></tr>
<tr><td>evidence(id)</td><td>Result</td><td>读取单条预警依据</td></tr>
<tr><td>review(id, req)</td><td>Result</td><td>提交复核，带版本号</td></tr>
<tr><td class="c" rowspan="2">TeacherTaskController</td><td>publish(req)</td><td>Result</td><td>发布任务，返回任务 ID</td></tr>
<tr><td>list(page, size, classId)</td><td>Result</td><td>教师任务分页与完成统计</td></tr>
<tr><td class="c" rowspan="2">ScaleService</td><td>submit(userId, req)</td><td>AssessmentVO</td><td>编排校验、保存、分级与报告</td></tr>
<tr><td>batch(userId, batchId)</td><td>ScreeningBatchVO</td><td>只读批次进度</td></tr>
<tr><td class="c" rowspan="3">RiskRecordService</td><td>page(...)</td><td>Page</td><td>按负责范围分页，转换后返回</td></tr>
<tr><td>evidence(id)</td><td>RiskRecordVO</td><td>判定证据状态后返回</td></tr>
<tr><td>review(id, req)</td><td>void</td><td>带版本更新并写审计</td></tr>
<tr><td class="c" rowspan="2">ScreeningTaskService</td><td>publish(req)</td><td>Long</td><td>锁账号与班级后保存任务与快照</td></tr>
<tr><td>requireOpen(userId, batchId)</td><td>void</td><td>未截止才放行提交</td></tr>
</tbody>
</table>

### 3.3 实体类

表 3-4　实体类的属性

<table class="cls">
<thead><tr><th style="width:20%">类</th><th style="width:24%">属性</th><th style="width:18%">类型</th><th>说明</th></tr></thead>
<tbody>
<tr><td class="c" rowspan="4">User</td><td>id</td><td>Long</td><td>用户标识</td></tr>
<tr><td>role</td><td>string</td><td>STUDENT／COUNSELOR／ADMIN</td></tr>
<tr><td>enabled</td><td>boolean</td><td>是否启用，停用后请求一律拒绝</td></tr>
<tr><td>tokenVersion</td><td>Long</td><td>令牌版本；登出、改密、启停或角色变更时递增</td></tr>
<tr><td class="c" rowspan="3">SchoolClass</td><td>id</td><td>Long</td><td>班级标识</td></tr>
<tr><td>className</td><td>string</td><td>班级名称，全库唯一</td></tr>
<tr><td>teacherId</td><td>Long</td><td>负责教师，一名教师可带多个班</td></tr>
<tr><td class="c" rowspan="3">ClassStudent</td><td>studentId</td><td>Long</td><td>学生标识，同时是主键</td></tr>
<tr><td>classId</td><td>Long</td><td>所属班级，一名学生最多一个班</td></tr>
<tr><td>assignedAt</td><td>LocalDateTime</td><td>入班时间</td></tr>
<tr><td class="c" rowspan="6">ScreeningTask</td><td>id</td><td>Long</td><td>任务标识</td></tr>
<tr><td>classId</td><td>Long</td><td>面向班级</td></tr>
<tr><td>publisherId</td><td>Long</td><td>发布教师</td></tr>
<tr><td>title</td><td>string</td><td>任务标题，最多 80 字</td></tr>
<tr><td>deadline</td><td>LocalDateTime</td><td>截止时间，与数据库时间比较</td></tr>
<tr><td>createdAt</td><td>LocalDateTime</td><td>发布时间，即生效时间</td></tr>
<tr><td class="c" rowspan="8">ScreeningIntake</td><td>batchId</td><td>string</td><td>主键，与名单快照一一对应</td></tr>
<tr><td>userId</td><td>Long</td><td>本人标识</td></tr>
<tr><td>taskId</td><td>Long</td><td>所属任务</td></tr>
<tr><td>narrative</td><td>string</td><td>自述正文，加密存储，不发送给模型</td></tr>
<tr><td>duration</td><td>string</td><td>持续时间选项</td></tr>
<tr><td>impact</td><td>string</td><td>生活影响选项，参与复核判定</td></tr>
<tr><td>helpSeeking</td><td>string</td><td>求助意愿选项，参与复核判定</td></tr>
<tr><td>shareSummary</td><td>boolean</td><td>是否授权共享摘要，默认关闭</td></tr>
<tr><td class="c" rowspan="7">ScaleRecord</td><td>id</td><td>Long</td><td>作答标识</td></tr>
<tr><td>userId</td><td>Long</td><td>作答学生</td></tr>
<tr><td>batchId</td><td>string</td><td>所属批次，与报告同源</td></tr>
<tr><td>scaleType</td><td>string</td><td>PHQ9／GAD7</td></tr>
<tr><td>questionnaireVersion</td><td>string</td><td>提交时的题目版本</td></tr>
<tr><td>answers</td><td>string</td><td>逐题得分的 JSON。新写入为 AES-GCM 密文，附加认证数据是用户 ID；无版本前缀的旧行仍是明文 JSON</td></tr>
<tr><td>totalScore</td><td>int</td><td>题目得分合计</td></tr>
<tr><td class="c" rowspan="9">Assessment</td><td>id</td><td>Long</td><td>报告标识</td></tr>
<tr><td>userId</td><td>Long</td><td>报告所属学生</td></tr>
<tr><td>scaleRecordId</td><td>Long</td><td>本次提交的作答</td></tr>
<tr><td>otherScaleRecordId</td><td>Long</td><td>当时合并的另一份作答，可为空</td></tr>
<tr><td>riskReason</td><td>string</td><td>规则给出的可解释文本</td></tr>
<tr><td>ruleVersion</td><td>string</td><td>生成报告时的规则版本</td></tr>
<tr><td>focusDirection</td><td>string</td><td>关注方向：抑郁／焦虑／两者／未达标／未完成</td></tr>
<tr><td>safetyConcern</td><td>boolean</td><td>PHQ-9 第 9 题是否非零</td></tr>
<tr><td>reviewRequired</td><td>boolean</td><td>是否需要人工复核</td></tr>
<tr><td class="c" rowspan="9">RiskRecord</td><td>id</td><td>Long</td><td>预警标识</td></tr>
<tr><td>userId</td><td>Long</td><td>涉及学生</td></tr>
<tr><td>assessmentId</td><td>Long</td><td>触发来源报告</td></tr>
<tr><td>level</td><td>string</td><td>SAFETY／REVIEW，旧值为历史红黄</td></tr>
<tr><td>status</td><td>string</td><td>PENDING／REVIEWED</td></tr>
<tr><td>reviewerId</td><td>Long</td><td>审核教师，未复核为空</td></tr>
<tr><td>reviewSuggestion</td><td>string</td><td>四类处理建议之一</td></tr>
<tr><td>reviewRemark</td><td>string</td><td>核实说明，最多 500 字</td></tr>
<tr><td>reviewVersion</td><td>Long</td><td>预警版本，依据变化时递增</td></tr>
<tr><td class="c" rowspan="4">AuditLog</td><td>id</td><td>Long</td><td>日志标识</td></tr>
<tr><td>userId</td><td>Long</td><td>操作人</td></tr>
<tr><td>action</td><td>string</td><td>操作名称</td></tr>
<tr><td>detail</td><td>string</td><td>操作明细，含受影响对象标识</td></tr>
</tbody>
</table>

上表按核心属性列出，`createdAt`、`updatedAt` 一类公共时间字段只保留有业务含义的几处；完整字段以 `schema.sql` 为准。

### 3.4 传输对象

表 3-5　传输对象的属性

<table class="cls">
<thead><tr><th style="width:26%">类</th><th style="width:24%">属性</th><th style="width:18%">类型</th><th>说明</th></tr></thead>
<tbody>
<tr><td class="c" rowspan="3">ScaleSubmitRequest</td><td>batchId</td><td>string</td><td>批次标识，须为 UUID 格式</td></tr>
<tr><td>scaleType</td><td>string</td><td>PHQ9／GAD7</td></tr>
<tr><td>answers</td><td>数组</td><td>逐题得分，长度须与题数一致</td></tr>
<tr><td class="c" rowspan="4">AssessmentVO</td><td>scaleType</td><td>string</td><td>本次提交的量表类型</td></tr>
<tr><td>totalScore</td><td>int</td><td>本次提交的合计分</td></tr>
<tr><td>sources</td><td>数组</td><td>参与合并的量表结果，页面据此刷新已完成类型</td></tr>
<tr><td>reviewRequired</td><td>boolean</td><td>是否需要人工复核</td></tr>
<tr><td class="c" rowspan="3">ScreeningBatchVO</td><td>batchId</td><td>string</td><td>批次标识</td></tr>
<tr><td>records</td><td>数组</td><td>已提交的量表结果</td></tr>
<tr><td>complete</td><td>boolean</td><td>是否两份都已完成</td></tr>
<tr><td class="c" rowspan="3">ReviewRequest</td><td>expectedVersion</td><td>Long</td><td>教师看到的预警版本，必填</td></tr>
<tr><td>reviewSuggestion</td><td>string</td><td>四类处理建议之一</td></tr>
<tr><td>reviewRemark</td><td>string</td><td>核实说明，1 至 500 字</td></tr>
<tr><td class="c" rowspan="3">RiskRecordVO</td><td>evidenceStatus</td><td>string</td><td>依据可用性：AVAILABLE／LEGACY／UNSUPPORTED_VERSION／UNAVAILABLE</td></tr>
<tr><td>phq9Score</td><td>int</td><td>触发时的 PHQ-9 得分，无依据时为空</td></tr>
<tr><td>reviewVersion</td><td>Long</td><td>提交复核时原样带回</td></tr>
<tr><td class="c" rowspan="3">ScreeningTaskPublishRequest</td><td>classId</td><td>Long</td><td>目标班级</td></tr>
<tr><td>title</td><td>string</td><td>任务标题，非空且最多 80 字</td></tr>
<tr><td>deadline</td><td>LocalDateTime</td><td>截止时间，须晚于当前时间</td></tr>
</tbody>
</table>

DTO 与 VO 分开的必要性：`ScaleRecord.answers` 在库中是文本，新写入为绑定用户 ID 的 AES-GCM 密文，`Assessment.reviewReasons` 是 JSON，直接对外会把存储格式暴露给前端；反过来，`AssessmentVO.sources` 是拼装出来的，实体里没有对应字段。评估报告里的 AI 摘要和建议同样按用户 ID 加密后入库，读出后再放进返回对象。

## 4 关键方法规约

只列每个用例里真正决定行为的 2–3 个方法。前置条件不满足时抛 `BizException`，由统一异常处理转成标准响应。

### 4.1 UC-1 完成心理状态初筛

| 方法 | 前置条件 | 后置条件 | 主要异常 |
| --- | --- | --- | --- |
| `ScaleService.submit(userId, req)` | 有效同意；任务未截止；补充信息已保存并确认成年；账号为启用状态的学生；本批次未提交过同类型量表 | 新增 1 条 `scale_record`、1 条 `assessment`；需要复核时新增或用新版本更新 1 条 `risk_record` | 400 参数或重复提交；401 未登录；403 角色不符；409 已截止 |
| `RiskEngine.evaluate(records, intake)` | 入参为同一批次的 1–2 条作答 | 返回关注方向、安全关注、是否需复核、原因列表、可解释文本；无写库副作用 | 不抛业务异常 |
| `ScaleService.batch(userId, batchId)` | 学生已被分配到该批次 | 返回已提交量表列表与完成标记 | 400 批次格式；404 未分配 |

`evaluate` 与 `severity` 是纯函数，这是刻意的：规则要能被单元测试直接覆盖，也不能被模型输出或历史颜色等级覆盖。

### 4.2 UC-2 复核结果并填写建议

| 方法 | 前置条件 | 后置条件 | 主要异常 |
| --- | --- | --- | --- |
| `RiskRecordService.page(...)` | 页码 ≥1；每页 1–50；状态为空或 PENDING／REVIEWED；关键词 ≤80 字 | 返回仅含本人负责班级学生的分页 VO，按创建时间倒序 | 400 参数不合法 |
| `RiskRecordService.evidence(id)` | `id` 为正整数，且该预警属于本人负责范围 | 返回四种证据状态之一的 VO，依据不全不补算 | 400 编号不合法；404 不可见 |
| `RiskRecordService.review(id, req)` | 预警为 PENDING；版本号非空；建议属于四类；说明 1–500 字；学生与班级关系有效 | 更新状态、审核人、建议、说明与版本；写 1 条审计 | 400 参数不合法；404 不可见；409 版本或依据已变化 |

「已复核不可覆盖」不是前端判断，而是写在更新的 `WHERE status='PENDING'` 里；受影响行数不为 1 时统一按 409 处理，对外不区分是哪一环变化。

### 4.3 UC-3 发布筛查任务

| 方法 | 前置条件 | 后置条件 | 主要异常 |
| --- | --- | --- | --- |
| `ScreeningTaskService.publish(req)` | 系统存在可用管理员；账号为启用状态的教师；班级归本人负责；截止时间晚于数据库当前时间；班级有学生 | 新增 1 条 `screening_task`、N 条名单快照、1 条审计 | 400 时间无效或空班级；403 角色不符；404 班级不可见；409 缺少可用管理员 |
| `ScreeningTaskMapper.snapshot(taskId, classId)` | 任务已入库，班级已确认 | 返回写入行数，只写角色为学生的当前成员 | 不抛业务异常 |
| `ScreeningTaskMapper.databaseNow()` | 无 | 返回数据库当前时间 | 不抛业务异常 |

时间比较用数据库时间而非应用服务器时间，避免两端时钟不一致导致的边界争议；这句可以直接写进论文的可靠性说明。

## 5 类间关系

| 关系 | 源 | 目标 | 多重性 | 实现方式 |
| --- | --- | --- | --- | --- |
| 依赖 | 边界类 | 对应 Controller | 3 : 4 | HTTP 调用，经统一请求封装 |
| 依赖 | Controller | Service | 1 : 1，另加辅助 Service | 构造器注入 |
| 依赖 | Service | 领域组件（规则／模型／范围／工厂） | 多对多 | 构造器注入或静态调用 |
| 依赖 | Service | Mapper 接口 | 1 : 多个 | 构造器注入 |
| 关联 | `Assessment` | `ScaleRecord` | 1 : 1..2 | `scale_record_id` 与 `other_scale_record_id` |
| 关联 | `RiskRecord` | `Assessment` | 0..* : 1 | `assessment_id` |
| 关联 | `SchoolClass` | `ClassStudent`、`User` | 1 : 0..*、1 : 1 | 外键 `fk_class_student_class`、`fk_class_teacher` |
| 关联 | `ScreeningTask` | `SchoolClass`、`User` | 0..* : 1 | 外键 `fk_task_class`、`fk_task_publisher` |

`User` 与 `ScaleRecord`、`Assessment`、`RiskRecord` 的关联在数据库里没有建外键，只在应用层校验；外键只加在班级、任务、名单快照、补充信息这几张结构表上。理由见第 6 节。

## 6 设计说明

| 取舍 | 做法 | 写进论文时的说法 |
| --- | --- | --- |
| 实体不做关联映射 | 实体只有外键值字段，联表查询写在 Mapper 的 SQL 里 | 采用「扁平实体 + 手写联查」，避免懒加载的 N+1 与序列化环路 |
| 规则独立成类 | `RiskEngine` 带版本与界值常量，方法为纯函数 | 规则与流程分离，规则可单独测试与换版 |
| 报告与预警不加外键 | 三张业务表只存来源 ID | 保留历史报告在来源清理后仍可读，一致性靠应用层与唯一索引 |
| 复核只留最近一次 | 不建复核历史实体 | 与「复核结果并填写建议」的需求边界一致，不扩展成审计子系统 |
| 工厂用静态方法 | `AssessmentViewFactory`、`TeacherAlertViewFactory` 无状态 | 视图装配不引入额外 Bean，便于单测 |
| 权限不建类 | 角色用注解锁在入口，教师范围用 `TeacherDataScope` | 简单访问控制，判定集中在拦截器与一个范围组件 |
| 密钥环单独注入 | `EncryptionKeys` 为 `@Component`。带 `@Value` 的公开构造器标 `@Autowired`；`forTests` 走私有构造器 | v1 固定为 `ENCRYPTION_KEY`，可选 v2。`EncryptionKeysContextTest` 只装载该类，确认容器能创建 Bean。不改变 `RiskEngine` 计分，也不改变 `ScaleService` 的事务边界 |

## 7 模块类图

四张图的分工：前三张各对应一个用例，只画该用例实际参与的类，用来支撑「详细设计」章节；第四张由实体类归纳，用来支撑「数据库设计」与实体关系的说明。

### 7.1 用例一：完成心理状态初筛

```mermaid
classDiagram
direction TB
namespace ui {
  class ScaleVue {
    <<VueComponent>>
    type
    questions
    answers
    completedTypes
    +initialize()
    +loadQuestions()
    +saveIntake()
    +onSubmit()
  }
}
namespace web {
  class ScaleController {
    +questions(type) Result
    +submit(req) Result
    +batch(batchId) Result
  }
}
namespace biz {
  class ScaleService {
    -ScaleRecordMapper scaleRecordMapper
    -AssessmentMapper assessmentMapper
    -RiskRecordMapper riskRecordMapper
    -ConsentService consentService
    -RiskEngine riskEngine
    -LlmService llmService
    +submit(userId, req) AssessmentVO
    +batch(userId, batchId) ScreeningBatchVO
  }
  class RiskEngine {
    +VERSION
    +REVIEW_CUTOFF
    +evaluate(records, intake) ScreeningDecision
    +severity(type, score) String
  }
  class LlmService {
    <<interface>>
    +analyze(...) AnalysisResult
  }
  class AssessmentViewFactory {
    +create(...) AssessmentVO
  }
}
namespace entity {
  class ScaleRecord
  class Assessment
  class RiskRecord
  class ScreeningIntake
}
namespace vo {
  class AssessmentVO
  class ScreeningBatchVO
}
ScaleVue ..> ScaleController : HTTP
ScaleController ..> ScaleService
ScaleService ..> RiskEngine
ScaleService ..> LlmService
ScaleService ..> AssessmentViewFactory
ScaleService ..> ScaleRecord
ScaleService ..> Assessment
ScaleService ..> RiskRecord
ScaleService ..> ScreeningIntake : 读取已存补充信息
ScaleService ..> AssessmentVO : 返回
ScaleService ..> ScreeningBatchVO : 返回
Assessment "1" --> "1..2" ScaleRecord : 合并依据
RiskRecord "0..*" --> "1" Assessment : 触发来源
```

### 7.2 用例二：复核结果并填写建议

```mermaid
classDiagram
direction TB
namespace ui {
  class RiskListVue {
    <<VueComponent>>
    reviewContext
    reviewSuggestion
    reviewRemark
    reviewAcknowledged
    +load(target)
    +openEvidence(row)
    +readReviewContext()
    +onConfirm()
  }
}
namespace web {
  class RiskRecordController {
    +page(...) Result
    +evidence(id) Result
    +review(id, req) Result
  }
}
namespace biz {
  class RiskRecordService {
    -RiskRecordMapper risks
    -TeacherDataScope scope
    -AuditLogMapper logs
    +page(...) Page
    +evidence(id) RiskRecordVO
    +review(id, req) void
  }
  class TeacherDataScope {
    +teacherId() Long
    +students(query, column, teacherId) QueryWrapper
  }
  class TeacherAlertViewFactory {
    +create(row) RiskRecordVO
  }
}
namespace mapper {
  class RiskRecordMapper {
    <<interface>>
    +selectTeacherPage(...) Page
    +selectTeacherEvidence(teacherId, id) RiskEvidenceRow
    +reviewForTeacher(...) int
  }
}
namespace data {
  class RiskEvidenceRow
  class RiskRecordVO
  class ReviewRequest
  class RiskRecord
}
RiskListVue ..> RiskRecordController : HTTP
RiskRecordController ..> RiskRecordService
RiskRecordService ..> TeacherDataScope
RiskRecordService ..> RiskRecordMapper
RiskRecordService ..> TeacherAlertViewFactory
RiskRecordService ..> RiskRecord
RiskRecordService ..> ReviewRequest
TeacherAlertViewFactory ..> RiskEvidenceRow : 读取
TeacherAlertViewFactory ..> RiskRecordVO : 返回
RiskRecordMapper ..> RiskEvidenceRow : 返回
RiskEvidenceRow --|> RiskRecordVO : 继承
```

### 7.3 用例三：发布筛查任务

```mermaid
classDiagram
direction TB
namespace ui {
  class TasksVue {
    <<VueComponent>>
    form
    classes
    tasks
    +loadTasks(target)
    +searchClasses(keyword)
    +onPublish()
  }
}
namespace web {
  class TeacherTaskController {
    +publish(req) Result
    +list(page, size, classId) Result
  }
  class TeacherClassController {
    +list(page, size, keyword) Result
  }
}
namespace biz {
  class ScreeningTaskService {
    -ScreeningTaskMapper tasks
    -SchoolClassMapper classes
    -UserMapper users
    -AuditLogMapper audits
    -TeacherDataScope scope
    +publish(req) Long
    +teacherList(page, size, classId) Page
  }
  class TeacherClassService {
    -SchoolClassMapper classes
    +list(page, size, keyword) Page
  }
}
namespace mapper {
  class ScreeningTaskMapper {
    <<interface>>
    +snapshot(taskId, classId) int
    +teacherPage(page, teacherId, classId) Page
    +databaseNow() LocalDateTime
  }
}
namespace entity {
  class ScreeningTask
  class SchoolClass
  class ClassStudent
  class AuditLog
}
namespace vo {
  class ScreeningTaskPublishRequest
  class ScreeningTaskVO
  class TeacherClassVO
}
TasksVue ..> TeacherTaskController : HTTP
TasksVue ..> TeacherClassController : HTTP
TeacherTaskController ..> ScreeningTaskService
TeacherClassController ..> TeacherClassService
ScreeningTaskService ..> ScreeningTaskMapper
ScreeningTaskService ..> TeacherDataScope
ScreeningTaskService ..> ScreeningTask
ScreeningTaskService ..> AuditLog
ScreeningTaskService ..> ScreeningTaskPublishRequest : 读取
ScreeningTaskService ..> ScreeningTaskVO : 返回
TeacherClassService ..> TeacherClassVO : 返回
SchoolClass "1" --> "0..*" ClassStudent : 班级成员
ScreeningTask "0..*" --> "1" SchoolClass : 面向班级
```

### 7.4 实体类模块类图

由实体归纳，按业务模块分成四组（图中 account 为账号与班级、screening 为任务与筛查、report 为报告与预警、audit 为审计）；多重性按代码中的实际取值标注。

```mermaid
classDiagram
direction TB
namespace account {
  class User {
    -Long id
    -String role
    -Boolean enabled
    -Long tokenVersion
  }
  class SchoolClass {
    -Long id
    -String className
    -Long teacherId
  }
  class ClassStudent {
    -Long studentId
    -Long classId
  }
}
namespace screening {
  class ScreeningTask {
    -Long id
    -Long classId
    -Long publisherId
    -LocalDateTime deadline
  }
  class ScreeningIntake {
    -String batchId
    -Long userId
    -Long taskId
    -Boolean shareSummary
  }
  class ScaleRecord {
    -Long id
    -Long userId
    -String batchId
    -String scaleType
    -Integer totalScore
  }
}
namespace report {
  class Assessment {
    -Long id
    -Long userId
    -Long scaleRecordId
    -Long otherScaleRecordId
    -String focusDirection
  }
  class RiskRecord {
    -Long id
    -Long userId
    -Long assessmentId
    -String level
    -String status
    -Long reviewVersion
  }
}
namespace audit {
  class AuditLog {
    -Long id
    -Long userId
    -String action
  }
}
SchoolClass "1" --> "0..*" ClassStudent : 班级成员
SchoolClass "1" --> "1" User : 负责教师
ClassStudent "0..*" --> "1" User : 对应学生
ScreeningTask "0..*" --> "1" SchoolClass : 面向班级
ScreeningTask "0..*" --> "1" User : 发布人
User "1" --> "0..*" ScreeningIntake : 补充信息
User "1" --> "0..*" ScaleRecord : 量表作答
User "1" --> "0..*" Assessment : 评估报告
User "1" --> "0..*" RiskRecord : 预警
Assessment "1" --> "1..2" ScaleRecord : 合并依据
Assessment "1" --> "0..*" RiskRecord : 触发来源
AuditLog "0..*" --> "1" User : 操作人
note for ScreeningIntake "以 batchId 与名单快照一一对应，快照表无实体类"
note for Assessment "riskLevel 列保留历史颜色等级，新记录不写"
```

## 8 类与源文件对应

| 类 | 文件 |
| --- | --- |
| `ScaleVue`、`RiskListVue`、`TasksVue` | `frontend/src/views/student/Scale.vue`、`views/teacher/RiskList.vue`、`views/teacher/Tasks.vue` |
| 四个 Controller | `backend/src/main/java/com/sms/controller/` 下同名文件 |
| `ScaleService`、`RiskRecordService`、`ScreeningTaskService`、`TeacherClassService` | `backend/src/main/java/com/sms/service/` 下同名文件 |
| `RiskEngine`、`TeacherDataScope`、两个工厂 | 同上 |
| `LlmService` 及实现 | `backend/src/main/java/com/sms/service/llm/` |
| `EncryptionKeys`、`EncryptionUtil` | `backend/src/main/java/com/sms/utils/`。配置构造器标 `@Autowired`；`EncryptionKeysContextTest` 在同包测试目录 |
| 九个实体 | `backend/src/main/java/com/sms/entity/` |
| Mapper 接口 | `backend/src/main/java/com/sms/mapper/` |
| 建表与外键 | `backend/src/main/resources/db/schema.sql` |

## 9 论文中的呈现建议

图号建议：7.1、7.2、7.3 合并为「图 4-x 各用例模块类图」的三联图或分别编号，7.4 作「图 4-y 实体关系类图」，放数据库设计章。

表号建议：表 3-1 至表 3-5 连续编号，表头写「表 x-y 类的属性定义」，正文只用一句话引出，不要把表内容再复述一遍。

正文示范段（两句，按学校格式改写）：

> 系统按边界类、控制类、实体类三层划分。边界类承接页面请求，控制类按用例编排校验与事务，实体类只负责持久化数据，类之间通过依赖注入建立联系，不直接实例化。

三个大概率被追问的点：

| 追问 | 回答要点 |
| --- | --- |
| 为什么实体之间没有对象关联？ | 扁平实体加手写 SQL 联查，避免懒加载与序列化环路；关系由外键和查询条件表达 |
| 筛查结论为什么不由模型给？ | 关注方向、安全关注和复核需求由固定版本规则计算（ADR-013），不是红黄绿健康结论；模型只生成摘要与建议，不能覆盖规则 |
| 为什么报告和预警表没有外键？ | 保留来源 ID 便于历史报告追溯，一致性由业务流程与唯一索引保证，不靠级联删除 |

## 10 未覆盖与需自行核实

| 项 | 现状 | 处理建议 |
| --- | --- | --- |
| `RiskLevel` 枚举 | 仍保留 GREEN／YELLOW／RED，仅历史看板沿用 | 论文别写「当前预警分级为红黄绿」；现行见 ADR-013 与 [总架构说明](architecture-overview.md) |
| `severity` 取值个数 | 代码与 `schema.sql` 注释均为 PHQ-9 五档（含 `MODERATELY_SEVERE`），GAD-7 四档 | 论文按量表分别写；程度分布和历史颜色饼图都是已有记录的汇总，不要写成新的独立数据 |
| 角色校验方式 | `Role` 枚举存在，鉴权实际用字符串比较 | 写「基于角色的访问控制」即可，别写「用枚举统一管理角色」 |
| 事务与锁 | 三处行锁顺序已在方法规约给出，未做并发压测 | 要写并发章节需自己跑测试取数，不能引用本文结论当实验结果 |

表 3-1 至表 3-5 为静态代码核对结果；第 7 节四张类图未用渲染器实际渲染，交图前请在自己环境预览一次。未启动应用、未连接业务数据库、未执行测试，运行时行为以实际部署验证为准。
