# T05 复核结果并填写建议

2026-10-22 实施，流程由用户确认。每条预警选择一项建议，核实说明必填且最多 500 字；保存操作者、时间和版本。保持简单的待复核／已复核两种状态，不增加预约、随访或结案系统。

## 使用流程

| 处理建议 | 保存后的状态 |
| --- | --- |
| 信息待核实 `NEEDS_VERIFICATION` | PENDING；保留待办，可继续修改最新记录 |
| 建议校内专业评估 `CAMPUS_ASSESSMENT` | REVIEWED；完成后锁定 |
| 建议医疗专业评估 `MEDICAL_ASSESSMENT` | REVIEWED；完成后锁定 |
| 已提供支持与求助信息 `SUPPORT_PROVIDED` | REVIEWED；完成后锁定 |

教师从负责学生预警页打开“人工复核”，窗口重新读取当前依据、当前班级及任务；展示最近保存的说明，待核实说明可继续编辑。建议没有默认完成选项，必须填写说明并确认已查看当前可见依据，才能提交。信息尚未核实应选择“信息待核实”；完成复核只是记录教师动作，不代表确诊、确认健康或风险解除，建议转介也不代表已经完成转介。

每条待办保留**最近一次**处理建议及说明，后续待核实保存会替换前一说明；不提供逐次说明历史。操作日志保留保存／完成动作、记录 ID 和版本，不保存说明正文。需要完整逐次正文历史时应另行设计，不能将本模块当作随访档案。

持续时间和生活影响仍只在获授权且教师有访问权限的 T03 任务结果中显示。T05 不新增这些字段的读取，不因转介需要扩大完整报告、聊天、自述或求助选择的可见范围。未提供和未授权都不能推断成没有影响。安全标记、症状程度、规则版本、原触发原因和报告来源不被复核动作修改。

## 并发、权限与失败

`review_version` 是预警依据和处理记录共用的修订号。新预警从 0 开始；同轮后续量表更新待办依据、保存待核实或完成复核均递增。客户端提交打开窗口时读取的 `expectedVersion`，禁止旧空请求自动采用最新版本。

写入仍按学生账号、当前归属、班级顺序加锁并重新授权，最后条件 UPDATE 同时检查当前负责教师、PENDING 和版本号。条件写入使用数据库当前值，不能被先前的事务快照绕过。依据变化、别的窗口已保存或已经复核均返回 409，不覆盖内容、不增加成功审计；移班／移出／改派失去范围返回 404，与不存在一致。新负责教师可接手待办，T03 的任务／学生双重范围不变。学生、管理员、未登录者不能写入。

保存失败时窗口保留建议和说明，清除旧依据和确认勾选，要求“重新读取依据（保留输入）”；重新读取后同时展示服务器最近说明，教师再次核对并确认才可提交。切换、关闭、卸载使旧读取失效。提交中禁止重复提交或改动表单；完成导致当前末页无记录时返回有效页。

`review_basis_version` 记录最近说明对应的修订号。后来量表更新会使 `reviewEvidenceChanged=true`，页面提示旧说明针对先前依据，不能作为新依据已核实的证明。待核实的 `review_updated_at` 是保存时间，`reviewed_at` 保持 NULL；完成时才写完成复核时间。两类时间不混用。

## 接口

`POST /api/risk/{id}/review` 仅允许当前教师；请求示例：

```json
{
  "expectedVersion": 2,
  "reviewSuggestion": "NEEDS_VERIFICATION",
  "reviewRemark": "演示说明：尚待联系核实，保留安全关注。"
}
```

成功仍返回 `Result<Void>`，页面随后重新查询。缺少版本、非法建议、空白说明或超长说明返回 400；空请求及无法解析的 JSON 统一返回参数错误，不返回 500 或回显请求正文。旧 `{reviewRemark}` 请求不再满足写入合同，前后端须同时升级。

T04 列表、兼容数组列表及依据详情在原最小投影上增加 `reviewSuggestion/reviewVersion/reviewUpdatedAt/reviewEvidenceChanged`，不公开内部报告 ID 或 `review_basis_version`。姓名继续脱敏。人工说明属于当前负责教师可见的业务记录，不复制到通用审计日志。

## 数据库升级

新库使用最新 [schema.sql](../backend/src/main/resources/db/schema.sql)。旧库在完成批次、A01、A02、任务及初筛／报告前置迁移后，备份、停止旧应用，再执行一次 [20261022_teacher_review.sql](../backend/src/main/resources/db/migrations/20261022_teacher_review.sql)，增加四个字段；此脚本不能重复执行。核对连接和表结构后同时部署新前后端。

历史已复核状态、说明、操作者和时间保持原值，新增建议及保存时间为 NULL、版本为 0；页面说明“未记录”，禁止由旧自由文本推断建议。旧待复核记录可由教师明确填写新建议，旧版规则依据仍不补算。**现有业务数据库未执行本次迁移**；仅新建隔离库验证。

## 验证

2026-10-22 后端 **151 项**、前端 **54 项**回归通过，前后端构建成功。新增 5 项后端和 6 项前端测试，另调整既有测试覆盖修订号、必填校验、待核实／完成区别、失败保留、迟到响应及分页。

[verify-teacher-review.py](../backend/src/test/scripts/verify-teacher-review.py) 使用独立 MySQL、虚构账号、Mock 模型完成 **39 项检查**：旧库迁移保留和新库结构一致、三类完成建议、待核实更新、旧请求拒绝、角色和范围、真实补交后旧表单冲突、并发暂存／完成只成功一次、等待账号锁后的版本和移班重验、审计失败整笔回滚、隐私白名单。

首次隔离运行发现空请求被框架异常兜底为 500，修复请求体解析错误映射后重新执行全部检查通过。未将首次失败计为通过。既有前端资源包体积提示仍存在。

结果：[39 项记录](../backend/target/teacher-review-verification/20261022-140233/result.json)。真实浏览器核对必填禁用、保存待核实、建议及时间、双窗口冲突后保留输入、重新读取再完成、安全标记保留、历史缺少建议及最终构建显示最近说明：

- [填写表单](../backend/target/teacher-review-verification/20261022-140233/teacher-review-form.jpg)
- [待核实结果](../backend/target/teacher-review-verification/20261022-140233/teacher-review-pending.jpg)
- [双窗口冲突](../backend/target/teacher-review-verification/20261022-140233/teacher-review-conflict.jpg)
- [完成复核](../backend/target/teacher-review-verification/20261022-140233/teacher-review-completed.jpg)
- [旧记录兼容](../backend/target/teacher-review-verification/20261022-140233/teacher-review-legacy.jpg)
- [最近保存说明](../backend/target/teacher-review-verification/20261022-140233/teacher-review-latest-note.jpg)

临时浏览器和服务均已关闭。`target` 是本机验证产物，清理后需重跑。T04 隔离脚本已适配新版写入合同及字段白名单，42 项历史结果仍对应 2026-10-18 当时版本；本次没有重跑该脚本。软件测试不证明医学有效性。后续 [T06 任务分类统计](task-statistics.md)已于同日实施，见 [ADR-016](adr.md)。
