# 学生心理状态辅助筛查与预警系统 - 专项安全检查报告

**检查日期**: 2026-09-30  
**工作目录**: D:\study\idea project\student-mental-screening  
**检查范围**: 全量代码与配置文件

---

## 一、执行摘要

| 等级 | 数量 |
|------|------|
| 🔴 高危 | 4 |
| 🟠 中危 | 8 |
| 🟡 低危 | 6 |
| ✅ 安全项 | 12 |

**总体评价**: 项目在架构层面有较好的安全意识（密钥外部化、BCrypt哈希、AES-GCM加密、HttpOnly Cookie、启动校验等），但存在若干**高危**配置安全问题，主要集中在本机 `.env` 文件硬编码真实密钥/密码、默认弱密码、数据库连接未加密等。生产部署前必须修复全部高危和中危项。

---

## 二、检查项详情

### 2.1 硬编码密钥/密码 🔴

#### 🔴 [高危-1] .env 文件包含真实密钥和密码（database/sqlite 数据文件）

**文件**: `.env`
**行号**: L6, L10, L14, L21

```
DB_PASSWORD=<REDACTED>
JWT_SECRET=<REDACTED>
ENCRYPTION_KEY=<REDACTED>
DOUBAO_API_KEY=<REDACTED>
```

**泄露处理**: 2026-09-30 的检查曾在这里记下 `DB_PASSWORD`、`JWT_SECRET`、`ENCRYPTION_KEY`、`DOUBAO_API_KEY` 的真实取值。原文已全部删除，只保留环境变量名。这些值必须视为已经泄露并立即轮换。用旧 `ENCRYPTION_KEY` 加密的数据需要重新加密，或另行制定恢复方案。

**问题**: `.env` 文件虽然已加入 `.gitignore`，但检查当时的 `.env` 包含真实的 JWT 签名密钥、AES 加密密钥和火山方舟 API Key。若 `.gitignore` 规则曾被修改或仓库曾被 fork，这些密钥会直接泄露。此外，当时记录的 `DB_PASSWORD` 是极其简单的密码（原值已删除）。

**建议**:
1. 立即轮换所有已泄露的密钥（重新生成 JWT_SECRET、ENCRYPTION_KEY、DOUBAO_API_KEY）
2. 使用 `openssl rand -base64 32` 生成新的强随机密钥
3. 数据库密码应改为至少 16 位的强密码
4. 考虑使用密钥管理服务（如 Vault、AWS Secrets Manager、K8s Secrets）替代 `.env` 文件

---

#### 🔴 [高危-2] 数据库密码过于简单（原值已删除）

**文件**: `.env` (L6)
**值**: `DB_PASSWORD=<REDACTED>`

**问题**: 数据库使用 `root` 账户，且当时写入本文的密码极弱（原值已删除，须视为已泄露并轮换）。一旦数据库端口暴露，攻击者可轻易获取全部数据（含加密的聊天记录、学生心理数据等敏感信息）。

**建议**:
1. 立即更换为强密码（至少 16 位，含大小写字母、数字、特殊字符）
2. 创建专用数据库用户，仅授予必要权限（禁止 root 直连）
3. 限制数据库仅监听 localhost

---

#### 🟠 [中危-1] 默认账号使用内置弱密码常量

**文件**: `backend/src/main/java/com/sms/config/DataInitializer.java` (L25-27)

```java
private static final String DEFAULT_ADMIN_PASSWORD = "admin123";
private static final String DEFAULT_STUDENT_PASSWORD = "student123";
private static final String DEFAULT_COUNSELOR_PASSWORD = "counselor123";
```

**问题**: 当未设置环境变量 `DEFAULT_ADMIN_PASSWORD` 等时，系统会使用这些内置弱密码创建默认账号。虽然代码中有日志警告，但：
- 仍属于硬编码凭证
- 若运维人员忽视警告，系统将以弱密码运行
- `admin123` 等密码极易被爆破

**建议**:
1. 移除硬编码默认密码，改为启动时随机生成并打印到控制台
2. 或者强制要求环境变量配置，否则启动失败（与 JWT_SECRET 校验逻辑一致）
3. 首次登录强制修改密码

---

### 2.2 配置文件安全

#### 🔴 [高危-3] MySQL 连接未启用 SSL/TLS

**文件**: `backend/src/main/resources/application.yml` (L14)

```yaml
url: jdbc:mysql://localhost:3306/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
```

**问题**:
- `useSSL=false`: 数据库连接明文传输，可被中间人嗅探（含登录凭据和数据）
- `allowPublicKeyRetrieval=true`: 降低了对服务端身份验证的要求，增加了中间人攻击风险

**建议**:
1. 生产环境启用 SSL: `useSSL=true&requireSSL=true`
2. 移除 `allowPublicKeyRetrieval=true` 或设为 `false`
3. 内网环境也应考虑启用 SSL（防御内网横向移动）

---

#### 🟠 [中危-2] MyBatis SQL 日志输出到 stdout

**文件**: `backend/src/main/resources/application.yml` (L26)

```yaml
log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
```

**问题**: 开发模式下将 SQL 语句（含参数）输出到控制台/日志。生产环境中可能泄露：
- 数据库结构信息
- 敏感查询参数（如用户名、学生信息）

**建议**:
1. 生产环境使用 `Slf4jImpl` 并将日志级别设为 WARN
2. 或通过 Profile 区分 dev/prod 配置：`application-prod.yml` 中移除此配置

---

#### 🟡 [低危-1] CORS 来源配置为通配符 `*`

**文件**: `backend/src/main/resources/application.yml` (L51)

```yaml
sms:
  cookie:
    secure: ${SMS_COOKIE_SECURE:false}
  cors:
    origins: ${CORS_ORIGINS:*}
```

**问题**: 默认 CORS 允许任意来源 (`*`)，且配合 `allowCredentials: true`，虽然 `allowedOriginPatterns` 不支持 `*` + credentials 组合（浏览器会拦截），但若开发者将其改为反射 Origin 的模式，将导致 CSRF 风险。

**建议**:
1. 生产环境通过 `CORS_ORIGINS` 环境变量指定明确的域名白名单
2. 示例: `CORS_ORIGINS=https://yourdomain.com`

---

#### 🟡 [低危-2] Cookie Secure 标志默认为 false

**文件**: `backend/src/main/resources/application.yml` (L47)

```yaml
sms:
  cookie:
    secure: ${SMS_COOKIE_SECURE:false}
```

**问题**: 默认不设置 `Secure` 标志，意味着 JWT Cookie 可通过明文 HTTP 传输，易被中间人窃取。

**建议**:
1. 生产环境强制设置 `SMS_COOKIE_SECURE=true`
2. 配合 HTTPS 部署

---

### 2.3 依赖安全

#### ✅ 后端依赖版本合理

**文件**: `pom.xml`

| 依赖 | 版本 | 状态 |
|------|------|------|
| Spring Boot | 3.2.5 | ✅ 较新版本 |
| MyBatis-Plus | 3.5.5 | ✅ 兼容 Spring Boot 3 |
| JJWT | 0.12.5 | ✅ 最新稳定版 |
| Hutool | 5.8.27 | ✅ 较新版本 |
| spring-security-crypto | 随 Spring Boot | ✅ 仅引入 BCrypt 模块 |

**说明**: 未引入整个 Spring Security 堆栈，仅使用 `spring-security-crypto` 提供的 BCrypt 实现，降低了攻击面。

---

#### ✅ 前端依赖版本合理

**文件**: `package.json`

| 依赖 | 版本 | 状态 |
|------|------|------|
| Vue | 3.5.13 | ✅ 最新版 |
| Element Plus | 2.8.4 | ✅ |
| Axios | 1.7.7 | ✅ |
| Vite | 5.4.10 | ✅ |

**说明**: 前端依赖数量较少且均为常见库，无明显已知重大漏洞。

---

### 2.4 网络安全

#### 🔴 [高危-4] 审计日志可能记录敏感信息

**文件**: `backend/src/main/java/com/sms/common/aspect/AuditLogAspect.java` (L56-69)

```java
private String buildDetail(JoinPoint joinPoint) {
    Object[] args = joinPoint.getArgs();
    for (Object arg : args) {
        if (arg != null && !(arg instanceof HttpServletRequest) && !(arg instanceof HttpServletResponse)) {
            String s = arg.toString();
            if (s.length() > 200) s = s.substring(0, 200) + "...";
            sb.append(s);
        }
    }
}
```

**问题**: 审计日志记录了方法参数的 `toString()` 输出。如果被审计的方法（如 `login`、`register`）的参数对象包含密码字段，密码将以明文写入审计日志。

当前 `LoginRequest.toString()`（Lombok 生成）会输出 `LoginRequest(username=xxx, password=xxx)`。

**建议**:
1. 审计日志中排除敏感参数（如含 `password` 字段的对象）
2. 或在 `LoginRequest` 的 `password` 字段上添加 `@ToString(exclude = "password")`
3. 审计日志只记录操作元信息，不记录请求体内容

---

#### 🟠 [中危-3] 缺少安全响应头

**问题**: 未发现以下安全响应头的配置：
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY` (防点击劫持)
- `Content-Security-Policy`
- `Strict-Transport-Security` (HSTS)
- `X-XSS-Protection`
- `Referrer-Policy`

**建议**:
1. 通过 Spring Security 或自定义 Filter 添加安全响应头
2. 至少添加 `X-Content-Type-Options`、`X-Frame-Options`、`Content-Security-Policy`

---

#### 🟠 [中危-4] 缺少 CSRF 防护

**问题**: 虽然项目使用 JWT + HttpOnly Cookie 的认证方式（比 localStorage 安全），但没有显式的 CSRF 防护机制：
- 没有 CSRF Token
- `SameSite=Lax` 提供部分防护（已设置），但旧版浏览器不支持
- 关键操作（如修改密码、审核风险）无二次确认 token

**建议**:
1. 敏感操作（DELETE、重要 POST）增加 CSRF Token 校验
2. 或确保所有 API 仅接受 `application/json` Content-Type（配合 CORS 限制可防御简单 CSRF）

---

#### ✅ CORS 配置使用了 allowedOriginPatterns

**文件**: `WebConfig.java` (L36)

使用 `allowedOriginPatterns` 而非 `allowedOrigins("*")` 配合 credentials，相对更安全。

---

#### ✅ 限流机制

**文件**: `RateLimiter.java`

实现了内存令牌桶限流：
- 聊天接口: 每用户每分钟 20 次
- 注册接口: 每 IP 每分钟 5 次

**说明**: 基础防护已到位，但单点限流不适合集群部署。

---

### 2.5 认证授权

#### ✅ JWT 实现安全

**文件**: `JwtUtil.java`

| 检查项 | 状态 | 说明 |
|--------|------|------|
| 算法 | ✅ | HMAC-SHA (HS256)，密钥从配置读取 |
| 过期时间 | ✅ | 默认 24 小时 |
| 密钥长度校验 | ✅ | `StartupConfigValidator` 校验 ≥ 32 字节 |
| 密钥分离 | ✅ | JWT_SECRET ≠ ENCRYPTION_KEY，启动时校验 |
| 异常处理 | ✅ | 解析失败抛 UNAUTHORIZED |

---

#### ✅ 密码哈希安全

**文件**: `AuthService.java` (L22)

```java
private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();
```

- 使用 BCrypt 算法（自带盐值、可配置强度）
- 密码强度校验: `RegisterRequest` 要求最少 8 位
- `User实体` 的 password 字段标记 `@JsonIgnore`，不序列化到前端

---

#### ✅ 角色权限控制

**文件**: `AuthInterceptor.java`, `RequireRole.java`, `RiskRecordController.java`

- 拦截器校验 JWT 并提取角色
- `@RequireRole` 注解控制方法级权限
- `RiskRecordController` 标注 `@RequireRole({"ADMIN", "COUNSELOR"})`
- 路由鉴权: `AssessmentService.get()` 校验 `userId` 匹配（防止越权访问）

---

#### 🟠 [中危-5] JWT 过期时间过长且无刷新/撤销机制

**文件**: `application.yml` (L33)

```yaml
jwt:
  expire-hours: 24
```

**问题**:
- 24 小时有效期内，若 token 泄露可长期使用
- 无 token 黑名单/登出机制（`logout` 仅清除客户端 Cookie）
- 无 refresh token 机制

**建议**:
1. 缩短 access token 过期时间（如 1-2 小时）
2. 实现 refresh token 机制
3. 或实现基于 Redis 的 token 黑名单（登出时加入）

---

#### 🟡 [低危-3] 前端用户信息存储在 localStorage

**文件**: `frontend/src/store/user.js` (L7, L18)

```javascript
user: JSON.parse(localStorage.getItem('sms_user') || 'null')
localStorage.setItem('sms_user', JSON.stringify(data.user))
```

**问题**: 前端将用户信息（含 role、realName、studentNo）存储在 localStorage，若存在 XSS 漏洞可被窃取。

**建议**:
1. 当前 JWT 使用 HttpOnly Cookie，localStorage 仅存用户展示信息，风险可控
2. 但应避免在 localStorage 中存储任何敏感字段
3. 确保前端无 XSS 漏洞（当前未使用 `v-html`，较好）

---

### 2.6 数据安全

#### ✅ 聊天记录加密存储

**文件**: `EncryptionUtil.java`, `ChatService.java`

| 检查项 | 状态 | 说明 |
|--------|------|------|
| 算法 | ✅ | AES-256-GCM（认证加密，防篡改） |
| IV | ✅ | 每次加密随机生成 12 字节 IV |
| 密钥派生 | ✅ | SHA-256 派生（注意：非 PBKDF2，见下方） |
| 版本前缀 | ✅ | 支持未来密钥轮换 |
| 密文格式 | ✅ | `v1:Base64(IV + ciphertext + authTag)` |

---

#### 🟡 [低危-4] 密钥派生使用简单 SHA-256 而非 PBKDF2

**文件**: `EncryptionUtil.java` (L35-43)

```java
public static SecretKey deriveKey(String seed) {
    MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
    byte[] keyBytes = sha256.digest(seed.getBytes(StandardCharsets.UTF_8));
    return new SecretKeySpec(keyBytes, "AES");
}
```

**问题**: 使用单次 SHA-256 派生密钥，无盐值、无迭代。如果攻击者知道 seed 的低熵特征，可通过暴力破解获取密钥。当前 `ENCRYPTION_KEY` 是高熵 Base64 字符串，风险较低。

**建议**:
1. 当前实现对于高熵密钥足够安全
2. 如需派生用户密码等低熵输入，应改用 PBKDF2/Argon2/scrypt

---

#### ✅ 敏感数据脱敏

**文件**: `DesensitizeUtil.java`

实现了姓名和手机号脱敏工具：
- 姓名: 保留首字符，其余用 `*`
- 手机号: 保留前3后4，中间用 `****`

---

#### ✅ 审计日志

**文件**: `AuditLogAspect.java`, `AuditLogAnnotation.java`

- AOP 切面记录关键操作（登录、注册、登出、风险审核）
- 记录 userId、action、detail、IP、时间
- 异常不影响主流程（try-catch 包裹）

---

#### 🟠 [中危-6] 全局异常处理可能泄露堆栈信息

**文件**: `GlobalExceptionHandler.java` (L29-33)

```java
@ExceptionHandler(Exception.class)
public Result<Void> handleException(Exception e) {
    log.error("系统异常", e);
    return Result.fail(ResultCode.ERROR.getCode(), "系统内部错误，请稍后重试");
}
```

**说明**: 当前实现已返回通用错误信息，堆栈仅在服务端日志中记录，这是安全的。但需确保日志文件不会被外部访问。

---

### 2.7 输入验证

#### ✅ 参数校验

| 检查项 | 状态 | 说明 |
|--------|------|------|
| Bean Validation | ✅ | `LoginRequest`、`RegisterRequest`、`ChatSendRequest` 使用 `@NotBlank`、`@Size` |
| 控制器 `@Valid`** | ✅ | 登录、注册、聊天接口均使用 `@Valid` |
| 分页参数校验 | ✅ | `ChatController.history()` 校验 page/size 范围 |
| 业务校验 | ✅ | `ScaleService.validateAnswers()` 校验答案数量和范围 |

---

#### ✅ SQL 注入防护

| 检查项 | 状态 | 说明 |
|--------|------|------|
| MyBatis-Plus | ✅ | 全部使用 `LambdaQueryWrapper` 参数化查询 |
| `last()` 拼接 | 🟡 | ChatService/ScaleService 使用 `last("LIMIT " + n)`，但参数为整数计算结果，无注入风险 |
| 无原生 SQL | ✅ | 未发现 `@Select` 等注解编写的 SQL |

---

#### ✅ XSS 防护

| 检查项 | 状态 | 说明 |
|--------|------|------|
| v-html | ✅ | 未发现使用 `v-html` |
| innerHTML | ✅ | 未发现使用 `innerHTML` |
| 前端框架 | ✅ | Vue 3 默认转义插值表达式 `{{ }}` |

---

#### 🟡 [低危-5] 审计日志 IP 获取可被伪造

**文件**: `AuthController.java` (L89-102), `AuditLogAspect.java` (L73-83)

```java
String ip = request.getHeader("X-Forwarded-For");
```

**问题**: 直接信任 `X-Forwarded-For` 头，攻击者可伪造该头来篡改审计日志中的 IP 记录。

**建议**:
1. 仅在可信代理后使用该头
2. 使用 `RemoteIpUtils` 等库处理多级代理
3. 配置 Spring 的 `ForwardedHeaderFilter`

---

#### 🟡 [低危-6] 知情同意版本管理

**文件**: `ConsentService.java` (L16)

```java
public static final String VERSION = "1.0";
```

**说明**: 当前版本硬编码，更新同意书内容时需修改代码。建议将版本号配置化。

---

## 三、合规性提示

本项目涉及**学生心理健康数据**，属于高度敏感的个人数据，需特别注意：

### 3.1 数据保护法规
- **《个人信息保护法》**: 心理数据属于敏感个人信息，须取得单独同意
- **《数据安全法》**: 需建立数据分级分类保护制度
- **教育行业标准**: 学生心理健康档案有专门的保密要求

### 3.2 当前合规措施
| 要求 | 状态 | 说明 |
|------|------|------|
| 知情同意 | ✅ | `ConsentController` + 同意书记录 |
| 同意撤回 | ✅ | `ConsentService.withdraw()` 已实现 |
| 数据加密存储 | ✅ | 聊天记录 AES-256-GCM 加密 |
| 访问控制 | ✅ | 角色权限 + 用户级数据隔离 |
| 审计日志 | ✅ | 关键操作记录 |
| 数据最小化 | 🟡 | 需审查是否收集了不必要的字段 |

### 3.3 建议补充
1. **数据保留策略**: 设定心理评估数据的保存期限和自动清理机制
2. **匿名化/假名化**: 研究用途应使用匿名化数据
3. **数据导出/删除权**: 学生应有权导出和删除自己的数据
4. **隐私政策页面**: 前端应展示隐私政策链接

---

## 四、修复优先级清单

### 立即修复（生产部署前必须）

| # | 问题 | 文件 | 修复方式 |
|---|------|------|----------|
| 1 | `.env` 真实密钥泄露 | `.env` | 轮换所有密钥，确保 `.gitignore` 生效 |
| 2 | 数据库弱密码 | `.env` | 更换为强密码，创建专用 DB 用户 |
| 3 | MySQL 未启用 SSL | `application.yml` | `useSSL=true`，移除 `allowPublicKeyRetrieval` |
| 4 | 审计日志记录密码 | `AuditLogAspect.java` | 排除敏感参数的 toString 输出 |

### 尽快修复

| # | 问题 | 文件 | 修复方式 |
|---|------|------|----------|
| 5 | 硬编码默认密码 | `DataInitializer.java` | 改为随机生成或强制环境变量 |
| 6 | SQL 日志输出到 stdout | `application.yml` | 生产环境关闭 |
| 7 | 缺少安全响应头 | `WebConfig.java` | 添加安全头 Filter |
| 8 | 缺少 CSRF 防护 | 全局 | 添加 CSRF Token |
| 9 | JWT 无撤销机制 | `JwtUtil.java` | 实现 token 黑名单 |
| 10 | CORS 默认 `*` | `application.yml` | 配置明确域名白名单 |
| 11 | Cookie Secure 默认 false | `application.yml` | 生产环境强制 true |

### 建议改进

| # | 问题 | 文件 | 修复方式 |
|---|------|------|----------|
| 12 | 密钥派生算法 | `EncryptionUtil.java` | 考虑使用 PBKDF2 |
| 13 | localStorage 存储 | `user.js` | 确保不存储敏感字段 |
| 14 | IP 伪造风险 | `AuthController.java` | 可信代理校验 |
| 15 | 数据保留策略 | 全局 | 实现自动清理 |

---

## 五、安全亮点

以下安全实践值得肯定：

1. 🔐 **密钥外部化**: 所有敏感密钥通过环境变量注入，`.env` 已加入 `.gitignore`
2. 🔒 **密码哈希**: 使用 BCrypt 存储密码，`User` 实体正确标记 `@JsonIgnore`
3. 🛡️ **数据加密**: 聊天记录使用 AES-256-GCM 认证加密，带版本前缀支持密钥轮换
4. 🍪 **Cookie 安全**: JWT 存储在 HttpOnly + SameSite=Lax Cookie 中，防 XSS 窃取
5. ✅ **启动校验**: `StartupConfigValidator` 在启动时强制校验密钥配置，防止弱配置运行
6. 🔑 **密钥分离**: JWT 签名密钥与数据加密密钥独立，且启动时校验不相同
7. 📝 **审计日志**: AOP 切面记录关键安全操作
8. ⏱️ **限流**: 内存令牌桶限流防止暴力破解和滥用
9. 🔍 **参数校验**: 全面使用 Bean Validation + 业务层校验
10. 🚫 **SQL 注入防护**: 全部使用 MyBatis-Plus 参数化查询
11. 📋 **知情同意**: 实现了完整的知情同意流程和撤回机制
12. 👥 **权限隔离**: 用户只能访问自己的评估记录（`userId` 匹配校验）

---

*报告生成时间: 2026-09-30*  
*检查工具: 静态代码审计 + 人工审查*
