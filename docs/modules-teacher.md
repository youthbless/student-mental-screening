# 教师端

教师用 `COUNSELOR` 账号查看班级、发布任务、复核预警和统计。服务端以登录身份和当前归属定范围。

<a name="teacher-access"></a>

## T01 负责班级

教师查看当前负责班级和最小学生名单。预警和历史统计同样按当前负责关系查询。越范围与不存在都返回 404。学生完整报告和聊天由学生本人读取。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/teacher/classes` | 班级列表及学生数 |
| `GET /api/teacher/classes/{id}/students` | 当前班级成员，可搜姓名或学号 |
| `GET /api/dashboard/overview` | 历史记录统计，保留旧六项口径 |

<a name="teacher-access--升级与验证"></a>

复现用 [教师授权脚本](../backend/src/test/scripts/verify-teacher-access.py)。

<a name="screening-tasks"></a>

## S02、T02 发布筛查任务

1. 选自己负责且有学生的班级，填标题和截止时间。
2. 发布时保存当前班级中学生角色的名单，每人获得一个固定作答批次。停用但仍在班的学生也在名单中。
3. 新入班学生不会补进旧任务。移班后，原任务仍在学生列表。截止后可读结果，不能新交量表。

截止按数据库时间判断。教师任务列表按任务班级当前负责人授权，完成数按发布名单统计。

| 方法和路径 | 用途 |
| --- | --- |
| `POST /api/teacher/tasks` | 发布，传 `classId`、`title` 和 `deadline`，返回任务 ID |
| `GET /api/teacher/tasks` | 查负责班级任务，可按 `classId` 筛选 |
| `GET /api/student/tasks` · `GET /api/student/tasks/{id}` | 学生查本人任务及固定批次 |

`deadline` 格式为 `yyyy-MM-dd HH:mm:ss`。教师按浏览器所在时区选择截止时间，页面提交前自动转为北京时间。任务列表按北京时间显示。

<a name="screening-tasks--升级与验证"></a>

复现用 [任务脚本](../backend/src/test/scripts/verify-screening-tasks.py)。

<a name="teacher-results"></a>

## T03 本轮结果摘要

`GET /api/teacher/tasks/{id}/results` 按页返回任务名单中的当前可见学生。任务班级和学生当前班级都须由该教师负责。移到同一教师的另一班仍可见，移出负责范围后隐藏。停用且仍在班的学生保留。

能看到姓名、学号、班级、作答进度、两份量表分数和程度、关注方向、安全与复核标记。有当前总同意和任务共享授权时，可看持续时间与生活影响。自述、求助选择、逐题答案、AI 文本、聊天及完整报告留在学生侧。无依据时显示未记录，如尚未提交 PHQ-9 时的安全标记。

<a name="teacher-results--验证"></a>

复现用 [结果摘要脚本](../backend/src/test/scripts/verify-teacher-results.py)。

<a name="teacher-alerts"></a>

## T04 预警与依据

预警随学生当前负责教师交接。列表和详情中的姓名做掩码。详情展示该条预警对应的量表分数、版本、提交时间和安全标记，缺少来源时保留缺失状态。一般复核使用固定提示，私人触发理由留在原记录。

| 方法和路径 | 用途 |
| --- | --- |
| `GET /api/risk/page` | 按状态、任务或姓名／学号分页筛选 |
| `GET /api/risk/{id}/evidence` | 读取当前可见的本条依据 |
| `GET /api/risk/list` | 保留数组格式供旧页面兼容 |

<a name="teacher-alerts--验证"></a>

复现用 [预警脚本](../backend/src/test/scripts/verify-teacher-alerts.py)。

<a name="teacher-review"></a>

## T05 复核和建议

打开复核后先读最新依据，再选建议、填写 1–500 字核实说明，确认后保存。每条记录保留最新说明。复核完成后锁定记录，安全关注继续保留。

| 建议值 | 保存后 |
| --- | --- |
| `NEEDS_VERIFICATION` 信息待核实 | 保留待办 |
| `CAMPUS_ASSESSMENT` 建议校内专业评估 | 标记已复核 |
| `MEDICAL_ASSESSMENT` 建议医疗专业评估 | 标记已复核 |
| `SUPPORT_PROVIDED` 已提供支持与求助信息 | 标记已复核 |

`POST /api/risk/{id}/review` 接收 `expectedVersion`、`reviewSuggestion` 和 `reviewRemark`。失去范围返回 404。依据变了、别的窗口已保存或记录已复核时返回 409。页面保留输入，教师重新读取依据并确认。日志只记动作、记录 ID 和版本。

<a name="teacher-review--验证"></a>

复现用 [复核脚本](../backend/src/test/scripts/verify-teacher-review.py)。

<a name="task-statistics"></a>

## T06 任务统计

`GET /api/teacher/tasks/{id}/statistics` 统计当前可见、且在发布名单里的学生。发布人数和当前可见人数分别显示。按人汇总作答进度、症状程度、关注方向、安全关注和待复核。缺少依据单独统计。

新页面为 `/teacher/statistics`。旧 `/teacher/dashboard` 继续只看历史口径，旧颜色分布仅统计仍带颜色的报告。

<a name="task-statistics--数据库与验证"></a>

复现用 [统计脚本](../backend/src/test/scripts/verify-task-statistics.py)。所需表见[数据库升级](deployment-readiness.md#数据库升级)。
