# 文档目录

现行说明以仓库根目录 [README](../README.md) 和 [整体验收](overall-acceptance.md) 为准。架构、决策和类设计保持独立入口，不并入三份角色文档。

## 现行

| 文档 | 内容 |
| --- | --- |
| [README](../README.md) | 进度、启动、筛查规则与合规口径 |
| [总架构说明](architecture-overview.md) | 规则主路径与 AI 旁路；第 6 节为加密、密钥环与会话 |
| [架构决策](adr.md) | ADR；现行加密与 Cookie 会话见 [ADR-022](adr.md#adr-022-字段加密密钥环与-cookie-会话) |
| [领域模型](domain-model.md) | 术语与表关系 |
| [类设计](class-design.md) | 三个核心用例的类与方法规约 |
| [管理端模块](modules-admin.md) | A01 账号、A02 班级、A03 知识内容、A04/S06 求助资源、A05 日志 |
| [学生端路径](modules-student.md) | 初筛与报告、知识问答；S06 只指向管理端的学生读取节 |
| [教师端路径](modules-teacher.md) | T01 授权、S02/T02 任务、T03 摘要、T04 预警、T05 复核、T06 统计 |
| [整体验收](overall-acceptance.md) | 跨模块联调与证据 |
| [部署核对](deployment-readiness.md) | 本机演示和正式部署之间的差别 |
| [本机演示清单](../scripts/localhost-demo.md) | 仅 localhost：环境变量、前后端启动、Cookie 与初始密码 |
| [专业审核材料](professional-review-package.md) | 量表、规则和知识内容的审核待办 |
| [工作交接](agent.md) | 代理交接记录 |

## 历史

下列文件保留当时文字，不代表当前进度。2026-09 审查里的许多项已被 README、[ADR-022](adr.md#adr-022-字段加密密钥环与-cookie-会话) 和 [总架构说明第 6 节](architecture-overview.md#6-敏感字段、密钥环与会话) 取代。

| 文档 | 来源 |
| --- | --- |
| [早期修复](history/early-fixes.md) | 原 `docs/fix-validation.md`、`docs/post-fix-review.md` |
| [2026-09 审查](history/reviews-2026-09.md) | 原根目录 `FIX-REPORT.md`、`security-check.md`、`code-review-backend.md`、`code-review-frontend.md` |

## 代理约定

[问题跟踪](agents/issue-tracker.md)、[分诊标签](agents/triage-labels.md)、[领域文档入口](agents/domain.md) 仍在 `docs/agents/`，不并入上面的角色章节。
