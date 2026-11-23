# 正式使用前核对

当前目标是本机毕业答辩。正式部署环境、实际运营方和专业审核结论尚未确定。历史结果见[整体验收](overall-acceptance.md)，本机配置见[演示清单](../scripts/localhost-demo.md)。

## 部署与运行

- [ ] 确定服务对象、服务器、访问范围、前后端版本、数据库和负责人。
- [ ] 配置独立数据库账号、JWT 密钥、加密种子及必要模型密钥。保存对应历史密文的密钥，验证恢复。
- [ ] 使用 HTTPS，核对 Secure Cookie、CORS 来源、反向代理、访问日志和数据库网络范围。停用多余演示账号，自助注册保持关闭。
- [ ] 核实登录与注册限流。当前按连接对端 IP、单个应用进程计数。
- [ ] 使用真实模型前，核对外发数据、权限、费用和降级。先让相关人员查看[数据范围](architecture-overview.md#3-模型调用)。

## 数据库升级

新库运行 [schema.sql](../backend/src/main/resources/db/schema.sql)。已有库先确认目标、检查结构、备份并停止应用。脚本内写有 `USE student_mental`，库名不同时先核对脚本目标。按顺序只执行缺少的迁移。

| 顺序 | 脚本 | 用途 |
| --- | --- | --- |
| 1 | [20261008_screening_batch.sql](../backend/src/main/resources/db/migrations/20261008_screening_batch.sql) | 量表批次和报告来源 |
| 2 | [20261014_account_management.sql](../backend/src/main/resources/db/migrations/20261014_account_management.sql) | 启停、会话版本和唯一学号，先检查重复学号 |
| 3 | [20261014_class_relationships.sql](../backend/src/main/resources/db/migrations/20261014_class_relationships.sql) | 班级和师生关系 |
| 4 | [20261016_screening_tasks.sql](../backend/src/main/resources/db/migrations/20261016_screening_tasks.sql) | 任务、发布名单和批次 |
| 5 | [20261016_screening_report.sql](../backend/src/main/resources/db/migrations/20261016_screening_report.sql) | 补充信息和规则报告 |
| 6 | [20261022_teacher_review.sql](../backend/src/main/resources/db/migrations/20261022_teacher_review.sql) | 复核建议和修订 |
| 7 | [20261022_knowledge_management.sql](../backend/src/main/resources/db/migrations/20261022_knowledge_management.sql) | 知识条目和版本 |
| 8 | [20261023_help_resources.sql](../backend/src/main/resources/db/migrations/20261023_help_resources.sql) | 求助目录 |
| 9 | [20261029_list_indexes.sql](../backend/src/main/resources/db/migrations/20261029_list_indexes.sql) | 日志和预警列表索引，先按脚本核对现有索引 |

升级后核对表、列、索引和数据，前后端一起发布。在独立环境演练恢复，再决定回退方案。本机记录只能证明当时检查的库，[A04 记录](modules-admin.md#help-resources--数据库与升级)可供参考。

## 责任和验收

- [ ] 完成[专业审核](professional-review-package.md)，确定学生同意、数据留存和删除方案。
- [ ] 核实求助渠道、责任人、响应时限、转介和失联处理。
- [ ] 用隔离账号走完发任务、作答、报告、授权、复核、统计和越权检查。
- [ ] 验证 HTTPS、会话、权限、资源可用性、模型失败、日志范围和备份恢复。API 启动就绪检查只覆盖初始化。
- [ ] 记录验证日期、环境、版本、负责人和证据。上线决定由实际运营方作出。
