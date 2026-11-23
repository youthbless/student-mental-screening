# 三个核心用例的类设计

页面通过 HTTP 调用 Controller。Controller 把输入交给 Service，Service 调用 Mapper 持久化。DTO 是请求数据，VO 是返回数据。

## UC-1 完成初筛

```mermaid
classDiagram
    ScaleController ..> ScaleService
    ScaleService ..> RiskEngine
    ScaleService ..> ScaleRecordMapper
    ScaleService ..> AssessmentMapper
    ScaleService ..> RiskRecordMapper
    ScaleService ..> LlmService
```

| 类或方法 | 职责 |
| --- | --- |
| `ScaleController.submit` | 接收 `ScaleSubmitRequest`，取当前登录学生 |
| `ScaleService.submit` | 核对同意、归属、截止和批次，评分后保存作答、报告与必要预警，返回 `AssessmentVO` |
| `RiskEngine.evaluate` | 从同轮作答与补充信息计算规则结果 |
| `ScaleService.batch` | 返回本人已提交量表和完成状态 |

报告关联一条或两条来源作答。服务先在事务里写入兜底报告。事务提交后同步等待模型并补写 AI 字段。安全项触发时用固定文案。

## UC-2 复核并填写建议

```mermaid
classDiagram
    RiskRecordController ..> RiskRecordService
    RiskRecordService ..> TeacherDataScope
    RiskRecordService ..> RiskRecordMapper
    RiskRecordService ..> TeacherAlertViewFactory
```

| 类或方法 | 职责 |
| --- | --- |
| `RiskRecordController` | 提供分页、依据详情和复核接口 |
| `RiskRecordService.evidence` | 核对当前负责范围，返回脱敏的 `RiskRecordVO` |
| `RiskRecordService.review` | 处理 `ReviewRequest`，保存建议、说明和状态 |
| `RiskRecordMapper.reviewForTeacher` | 按负责范围、待办状态和修订号更新 |

失去范围返回 404，状态或版本冲突返回 409。审计与复核一起提交，只记录动作、记录 ID 和版本。

## UC-3 发布筛查任务

```mermaid
classDiagram
    TeacherTaskController ..> ScreeningTaskService
    ScreeningTaskService ..> SchoolClassMapper
    ScreeningTaskService ..> ScreeningTaskMapper
    ScreeningTaskMapper ..> ScreeningTask
```

| 类或方法 | 职责 |
| --- | --- |
| `TeacherTaskController.publish` | 接收 `ScreeningTaskPublishRequest`，返回任务 ID |
| `ScreeningTaskService.publish` | 检查教师权限、班级和截止时间，保存任务及固定名单 |
| `ScreeningTaskMapper.databaseNow` | 读取数据库时间 |
| `ScreeningTaskMapper.snapshot` | 写入名单和个人批次 |

Mapper 把发布名单直接写入 `screening_task_student` 表。

## 查看源码

- [控制器](../backend/src/main/java/com/sms/controller)
- [服务](../backend/src/main/java/com/sms/service)
- [Mapper](../backend/src/main/java/com/sms/mapper)
- [请求对象](../backend/src/main/java/com/sms/dto)与[返回对象](../backend/src/main/java/com/sms/vo)
- [表关系和外键](domain-model.md#数据关系)
