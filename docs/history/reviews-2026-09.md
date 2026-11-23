# 2026 年 9 月审查存档

本页概括早期代码和安全审查。全文可用 `git show a416777:docs/history/reviews-2026-09.md` 查看。当前做法见 [README](../../README.md) 和[部署核对](../deployment-readiness.md)。

<a name="fix-report"></a>

## 当时的修复

配置移出源码，调整 SQL 日志、Cookie、CORS 和审计记录。报告独立加载，聊天历史缩短，登录失效时清理页面状态。记录中的检查结论仅适用于当时版本。

<a name="security-check"></a>

## 安全审查

主要检查密钥、数据库连接、认证授权、输入、日志和敏感字段。之后陆续加入版本化加密、会话撤销、默认关闭学生注册及更小的教师数据范围。现行设计见 [ADR-022](../adr.md#adr-022-字段加密密钥环与-cookie-会话)。

<a name="code-review-backend"></a>

## 后端审查

重点是日志暴露、访问范围、聊天上下文、并发写入和事务边界。现行量表事务先保存规则结果，再等待模型补写文案。详见[总架构](../architecture-overview.md#3-模型调用)。

<a name="code-review-frontend"></a>

## 前端审查

重点是报告并行加载、列表标识、会话清理、分页和失败提示。后续跨角色与浏览器复验见[整体验收](../overall-acceptance.md)。
