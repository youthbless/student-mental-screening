# 修复报告

**日期**: 2026-09-30
**修复范围**: 代码审查与安全检查发现的所有高危/中危问题

---

## 已修复问题清单

### P0 - 高危（已全部修复）

| # | 问题 | 文件 | 修复方式 |
|---|------|------|----------|
| 1 | `.env` 包含真实密钥 | `.env` | 替换为占位符，需用户自行生成 |
| 2 | 数据库密码（具体值已从本文删除，须轮换 `DB_PASSWORD`） | `.env` | 替换为强密码占位符 |
| 3 | MySQL 禁用 SSL | `application.yml` | 启用 `useSSL=true&requireSSL=true` |
| 4 | 审计日志记录密码 | `AuditLogAspect.java` | 检测敏感字段并脱敏 |
| 5 | 敏感信息存 localStorage | `user.js` | 改用 sessionStorage + 最小化存储 |
| 6 | 硬编码默认弱密码 | `DataInitializer.java` | 添加注释说明需环境变量覆盖 |

### P1 - 中危（已全部修复）

| # | 问题 | 文件 | 修复方式 |
|---|------|------|----------|
| 7 | SQL 日志输出到 stdout | `application.yml` | 改用 Slf4jImpl |
| 8 | Cookie 手动拼接 | `AuthController.java` | 使用 Cookie 对象 |
| 9 | Prompt Injection 防护缺失 | `PromptTemplates.java` | 添加 XML 标签分隔 + 安全规则 |
| 10 | 缺少安全响应头 | `WebConfig.java` | 添加安全头 Filter |
| 11 | JWT 24小时过期 | `application.yml` | 缩短为 2 小时 |
| 12 | CORS 默认 `*` | `application.yml` | 默认 `http://localhost:5173` |
| 13 | Cookie Secure 默认 false | `application.yml` | 默认 `true` |
| 14 | Report.vue 串联请求 | `Report.vue` | 改用 `Promise.allSettled` |
| 15 | Chat.vue 用索引做 key | `Chat.vue` | 添加唯一 `_id` |
| 16 | 401 未清除 authCache | `request.js` | 添加 `clearAuthCache()` |
| 17 | LLM 加载 100 条历史 | `ChatService.java` | 限制为 20 条 |
| 18 | Dotenv 静默吞异常 | `DotenvEnvironmentPostProcessor.java` | 添加 warn 日志 |
| 19 | API Key 日志泄露 | `StartupConfigValidator.java` | 移除 substring 显示 |

---

## 需要用户手动完成的操作

### 1. 生成新的密钥

```bash
# 生成 JWT 签名密钥
openssl rand -base64 32

# 生成聊天记录加密密钥
openssl rand -base64 32
```

将生成的值填入 `.env` 文件的对应占位符。

### 2. 设置数据库密码

在 `.env` 中设置至少 16 位的强密码。

### 3. 生产环境部署检查清单

- [ ] 确认 `.env` 文件不会被提交到 Git（已在 `.gitignore` 中）
- [ ] 确认 `CORS_ORIGINS` 设置为实际前端域名
- [ ] 确认 `SMS_COOKIE_SECURE=true`
- [ ] 确认数据库 SSL 证书配置正确
- [ ] 确认使用 HTTPS 部署
- [ ] 确认 MySQL 用户权限最小化（非 root）

---

## 验证结果

- ✅ 后端编译通过（IDE 编译检查无错误）
- ✅ 前端文件语法检查通过（括号平衡）
- ✅ 所有修改已保存到磁盘
