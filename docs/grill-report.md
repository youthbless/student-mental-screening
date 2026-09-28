# 项目设计拷问报告（Grill Report）

> **更新记录（2026-09-28）：** 以下问题已通过环境变量注入方案修复：
> - ~~C1. API Key 硬编码~~ → 已迁移至 DOUBAO_API_KEY 环境变量
> - ~~C2. JWT Secret 弱密钥~~ → 已迁移至 JWT_SECRET 环境变量，并添加启动校验
> - C3. 数据库密码 → 已迁移至 DB_PASSWORD 环境变量

> **项目名称：** 学生心理状态辅助筛查与预警系统（student-mental-screening）
> **审查日期：** 2026-09-24
> **审查方法：** 基于 grill-with-docs 方法论，对项目设计进行严格拷问

---

## 一、项目方向确认

### 核心定位

本系统是一个**辅助筛查**工具，不构成医学诊断。采用「双轨筛查 + AI 辅助交互 + 规则风险分级 + 人工审核」的机制，用于学生心理状态的初步筛查与预警处置。

### 设计原则

1. **AI 仅交互、不判风险** — LLM 只产出共情回复与 {summary, suggestion}，风险等级由 RiskEngine 独立计算
2. **双轨筛查** — 量表自评（客观分）+ AI 对话（辅助了解），风险以量表 + 规则为准
3. **人工审核兜底** — 红/黄级预警生成 
isk_record，须管理员人工标记审核
4. **合规** — 知情同意强制签署、管理端姓名脱敏、JWT 鉴权

### 评估结论

| 维度 | 评级 | 说明 |
|------|------|------|
| 项目定位 | ✅ 清晰 | 辅助筛查，非诊断，边界明确 |
| 核心机制 | ✅ 合理 | 双轨 + 规则引擎 + 人工审核，层次分明 |
| AI 边界 | ✅ 明确 | AI 不判风险，降低伦理与法律风险 |
| 合规安全 | ⚠️ 不足 | API Key 泄露、无加密、无审计日志 |
| 技术栈 | ⚠️ 过旧 | Spring Boot 2.7 和 Java 8 均已 EOL |
| 测试覆盖 | ❌ 缺失 | 无任何单元测试 |
| 角色模型 | ⚠️ 简单 | 仅 STUDENT/ADMIN，缺少咨询师角色 |
| 通知机制 | ❌ 缺失 | 危机预警无邮件/短信/站内通知 |

---

## 二、严重问题（Critical — 必须立即解决）

### C1. API Key 硬编码在 pplication.yml 中

**位置：** ackend/src/main/resources/application.yml

`yaml
llm:
  provider: doubao
  doubao:
    api-key: "ark-9c7ffbeb-e643-4171-a3f2-3b21f90a24a1-d2f25"
`

**风险：** 该 API Key 已提交到 Git 仓库。一旦仓库公开或泄露，攻击者可滥用此 Key 调用火山方舟 API，产生高额费用或获取系统数据。

**建议：**
1. **立即轮换**该 API Key
2. 使用环境变量注入：pi-key: ""
3. 添加 .env 文件到 .gitignore
4. 使用 Spring Boot 的 @ConfigurationProperties 绑定环境变量

---

### C2. JWT Secret 硬编码且过弱

**位置：** ackend/src/main/resources/application.yml

`yaml
jwt:
  secret: student-mental-screening-secret-key-2026-change-me
`

**风险：** 弱密钥可被暴力破解，伪造任意用户的 JWT Token，访问敏感数据。

**建议：**
1. 使用至少 256 位的随机密钥
2. 从环境变量读取：secret: ""
3. 启动时校验密钥强度，不满足则拒绝启动

---

### C3. 技术栈 EOL — Java 8 + Spring Boot 2.7

**位置：** pom.xml

`xml
<java.version>1.8</java.version>
<parent>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>2.7.18</version>
</parent>
`

**风险：**
- Spring Boot 2.7 于 2023 年 11 月停止维护，不再有安全补丁
- Java 8 公共更新已停止多年
- 处理**心理健康敏感数据**的系统必须保持安全补丁更新，否则违反数据保护法规

**建议：** 升级至 Spring Boot 3.x + Java 17（LTS）

---

### C4. 聊天记录过滤逻辑 Bug

**位置：** ackend/src/main/java/com/sms/service/ChatService.java

`java
List<LlmService.ChatMessage> history = dbHistory.stream()
    .filter(m -> !m.getContent().equals(content) || !m.getRole().equals("USER"))
    ...
`

**问题：** 该布尔条件等价于 NOT (content 匹配 AND role 是 USER)。如果用户连续发送相同文本，**所有**相同内容的历史用户消息都会被过滤掉，导致 LLM 上下文丢失。

**建议：** 改用消息 ID 或时间戳来精确排除当前消息：
`java
.filter(m -> !m.getId().equals(userMsg.getId()))
`

---

## 三、中等问题（Major — 应当解决）

### M1. 缺少单元测试

**问题：** ackend/src/test 目录不存在。涉及风险分级、危机检测的系统必须有测试覆盖。

**建议：**
- 优先覆盖 RiskEngine（含危机项判断、阈值边界）
- 其次覆盖 ScaleService.submit()（含综合评估、风险记录生成）
- 添加 ChatService 的历史过滤逻辑测试
- 目标覆盖率 ≥ 70%

---

### M2. 角色模型过于简单

**问题：** 仅有 STUDENT 和 ADMIN 两个角色。但实际工作流中：
- 风险审核应由**心理咨询专业人员**完成，而非通用管理员
- 管理员负责系统配置，咨询师负责学生干预

**建议：** 增加 COUNSELOR 角色，专门负责风险审核与干预记录。

---

### M3. 预警无通知机制

**问题：** 
isk_record 生成后状态为 PENDING，但没有邮件、短信或站内通知。对于 RED 级（尤其危机项），延迟响应可能造成严重后果。

**建议：**
- 新增通知服务，RED 级立即通知
- 通知方式：站内信（MVP）→ 邮件 → 短信（危机升级）
- 通知对象：对应咨询师/心理老师

---

### M4. 风险记录去重逻辑可能掩盖恶化

**问题：** hasPendingRisk() 阻止在已有 PENDING 记录时生成新记录。如果学生第二次作答时情况更严重，新的评估结果不会被记录。

**建议：**
- 允许风险等级升级（如 YELLOW → RED）
- 或每次评估都生成新风险记录，PENDING 记录可合并处理
- 确保 RED 级危机项始终能触发新记录

---

### M5. valuateOther() 返回 null 时的潜在 NPE

**位置：** ScaleService.submit()

`java
RiskLevel other = evaluateOther(userId, type);
RiskLevel combined = RiskLevel.max(current, other);
`

**问题：** 当学生只完成一个量表时，valuateOther() 返回 
ull。需确认 RiskLevel.max() 是否有 null 处理。

**建议：** 添加 null 检查或空值安全处理。

---

### M6. 心理健康数据明文存储

**问题：** chat_message.content 存储心理对话内容，无加密保护。一旦数据库泄露，学生隐私全部暴露。

**建议：**
- 对敏感字段进行应用层加密（AES-256）
- 或启用 MySQL 透明数据加密（TDE）
- 数据库访问严格控制权限

---

## 四、改进建议（Minor — 可以优化）

### S1. 知情同意版本升级机制

当知情同意书内容更新时，如何要求已同意的学生重新签署？当前缺少版本升级触发逻辑。

---

### S2. 审计日志未使用

udit_log 表已创建，但代码中无写入逻辑。对于心理健康系统，审计追踪是合规基本要求。

---

### S3. 前端路由缺少鉴权守卫

rontend/src/router/index.js 中未见 eforeEach 守卫，路由可能可以直接绕过登录访问。

---

### S4. API 响应中的数据脱敏

DesensitizeUtil 用于展示脱敏，需确认 API 传输层也做脱敏，避免前端网络请求中泄露真实姓名。

---

### S5. 缺少分页机制

assessment 列表、风险记录列表、聊天记录均无分页。随着数据增长，接口性能会急剧下降。

---

## 五、优先级排序

| 优先级 | 编号 | 问题 | 预计工时 |
|--------|------|------|----------|
| P0 | C1 | API Key 硬编码 | 0.5h |
| P0 | C2 | JWT Secret 弱密钥 | 0.5h |
| P0 | C4 | 聊天历史过滤 Bug | 0.5h |
| P1 | C3 | 技术栈升级 | 2-3d |
| P1 | M1 | 添加单元测试 | 2-3d |
| P1 | M3 | 危机通知机制 | 1-2d |
| P2 | M2 | 角色模型扩展 | 1d |
| P2 | M4 | 风险记录去重优化 | 0.5d |
| P2 | M5 | NPE 空值处理 | 0.5h |
| P3 | M6 | 数据加密 | 1-2d |
| P3 | S1-S5 | 改进建议 | 各 0.5-1d |

---

## 六、总结

该项目的**核心设计方向是正确的**：
- 「AI 不判风险」的边界设定合理且负责任
- 「双轨筛查 + 人工审核」的机制层次清晰
- 知情同意、脱敏、危机项直判等合规设计到位

需要优先补课的三个领域：
1. **安全合规** — API Key / Secret 轮换、数据加密、审计日志
2. **技术债务** — 技术栈升级、Bug 修复
3. **质量保障** — 单元测试、通知机制、角色模型完善
