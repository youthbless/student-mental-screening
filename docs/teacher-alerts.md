# T04 教师查看预警与触发依据

> 2026-10-22：[T05 复核与处理建议](teacher-review.md)已完成，新增四个教师投影字段和必填写入合同；下文保留 T04 当时验收，最新验证见 T05。

2026-10-18 实施。负责学生预警页增加分页、姓名／学号搜索、复核状态筛选和独立依据详情；症状程度与安全／处理提示分开展示。本模块不新增数据库迁移，不修改规则参数，也未操作现有业务数据库。

## 授权与交接

用户确认学生移班后，由新负责教师接手尚未复核的历史预警及必要触发依据，原教师失去访问权。延续 T01 按学生当前负责关系查看预警记录的规则（含既有已复核记录），每次列表、计数、详情都在 SQL 关联当前学生班级及其教师；客户端不能指定教师身份。移出班级后不再出现在任何教师范围中；停用学生仍保留班级关系及预警记录。

T03 的任务结果仍要求任务班级、学生当前班级和发布名单同时匹配。新教师接手预警不意味着能打开原任务结果页或学生完整报告。关系变更提交后的新查询使用新范围；已经开始的读取可能按事务快照完成，不支持远程撤回已返回数据。

## 依据与隐私

- 详情只解释本条 `risk_record.assessment_id` 指向的报告，校验同一学生、任务名单固定批次及报告的完整来源集合；不取该学生或该批次的最新报告替代。错误的第二来源不能降级为正常单份依据。
- 待复核记录可随同轮后续提交更新报告指向；已经复核的记录保留原指向，后续触发另建待办。页面分别显示首次触发时间和依据生成时间。
- 仅在预警与报告都为受支持的 `screening-demo-20261016-v1`、来源有效且安全／复核标记一致时，解释该版本的 10 分提示界值，展示量表分数、原存程度、文本版本、提交时间和独立安全标记；不读取原始答案重新评分。
- 没有 PHQ-9 来源显示“尚无 PHQ-9 安全项依据”；没有提交的另一份显示“当时未提交”。零分、未达到界值、缺失和已复核均不表达已确认安全。
- 不读取或返回 `risk_record.reason`、报告 `risk_reason/review_reasons/intake_snapshot`、自述、求助选择、原始答案、AI 或聊天。一般复核使用固定提示，不泄露由生活影响或求助意愿触发的私人原因；无论共享是否开启都遵守此投影。持续时间／影响的授权摘要仍由 T03 独立读取。
- 返回对象显式白名单复制，不返回内部来源校验字段、报告 ID 或个人批次 ID。姓名与复核人姓名脱敏；既有人工复核备注按原权限保留，不复制到通用操作日志。

| evidenceStatus | 页面处理 |
| --- | --- |
| AVAILABLE | 展示本条有效来源及对应版本解释 |
| LEGACY | 保留旧等级；说明参数未完整记录，不按现行界值补算 |
| UNSUPPORTED_VERSION | 保留处理提示及版本号，不借用当前规则解释 |
| UNAVAILABLE | 来源缺失、错人／错轮、重复类型或标记不一致时隐藏详细依据，提示人工核实 |

旧库中原始原因、报告结论和来源不被改写。旧版页面不再直接展示原始 `reason`，这是隐私投影收敛，不是历史数据删除。

## 接口与页面

全部接口仅允许当前登录教师 `COUNSELOR`；匿名 401，其他角色 403。详情不在当前范围与不存在均为 404。

| 接口 | 行为 |
| --- | --- |
| `GET /api/risk/page` | `page` 默认 1，`size` 默认 10、最多 50；可按 `status=PENDING/REVIEWED`、正整数 `taskId`、最多 80 字姓名／学号 `keyword` 过滤；搜索转义 `%/_/\\`；返回分页对象 |
| `GET /api/risk/{id}/evidence` | 重新授权，返回本条预警最小依据 |
| `GET /api/risk/list` | 保留数组形式的旧兼容入口，使用相同安全投影；新页面使用分页接口 |
| `POST /api/risk/{id}/review` | T04 当时为可选备注；现按 [T05](teacher-review.md)必填版本、建议和说明，继续锁定后授权及事务审计 |

前端刷新、切页、关闭详情、请求被拒或卸载时清理旧数据并使迟到响应失效；加载时隐藏分页组件，避免清空总数将第二页误重置为第一页。复核失败保留备注，不因重复点击发起多次提交。

## 验证

2026-10-18 全量后端 **146 项**、前端 **48 项**测试通过，前后端构建成功。新增 12 项后端、4 项前端测试，覆盖版本及来源白名单、范围与参数、未知／零分区分、详情切换和迟到响应。前端原有资源包体积提示仍存在。

隔离脚本：[verify-teacher-alerts.py](../backend/src/test/scripts/verify-teacher-alerts.py)。独立 MySQL、虚构账号、Mock 模型运行 **42 项检查**，覆盖真实 SQL 分页和搜索、错角色／错教师、错人错轮及不完整双来源、旧版与未知版本、共享与总同意变化、移班／改派／移出、复核重新授权及防重复、历史数据不变。

结果：[42 项检查记录](../backend/target/teacher-alerts-verification/20261018-204042/result.json)。浏览器核对真实第二页、搜索和已复核筛选、已复核单份快照、仅 GAD-7、低分私人触发的一般提示、双份来源的两个时间、旧版及来源异常提示。截图：

- [完整依据](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-complete.jpg)
- [已复核快照](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-reviewed-snapshot.jpg)
- [GAD-7 单份](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-gad-only.jpg)
- [私人原因的一般提示](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-private-prompt.jpg)
- [第二页](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-page2.jpg)、[筛选](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-filter.jpg)、[旧版](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-legacy.jpg)、[来源异常](../backend/target/teacher-alerts-verification/20261018-204042/teacher-alerts-unavailable.jpg)

首次运行在 41 项后因恢复虚构停用学生的班级关系失败；按现有规则先启用、恢复关系再停用后，重新运行全部 42 项通过。临时服务已停止。`target` 为本机证据目录，清理后需重新生成。软件检查不证明医学有效性。

## 后续边界

T04 当时只保留既有复核写入；2026-10-22 的 [T05](teacher-review.md)已补齐待核实保存和处理建议。[T06 任务分类统计](task-statistics.md)已于 2026-10-22 实施，范围与未知值口径见该模块。决策见 [ADR-015](adr.md)，每个模块完成后先询问用户是否继续。
