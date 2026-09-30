# 学生心理状态辅助筛查与预警系统

基于大语言模型的学生心理状态**辅助**筛查与预警系统。采用「双轨筛查 + AI 辅助交互 + 规则风险分级 + 人工审核」的机制，用于学生心理状态的初步筛查与预警处置。

> ⚠️ 重要定位：本系统仅用于**辅助筛查**，不构成医学诊断。AI（豆包）仅用于共情交流、摘要与建议生成，**不参与风险判断**；风险等级完全由客观量表规则计算，最终处置由人工审核完成。

## 功能

- **学生端**：登录、知情同意、PHQ-9 / GAD-7 量表作答、报告查看、共情对话（AI）、危机资源页。
- **LLM 分析**：豆包 API 生成共情回复、摘要、建议，输出结构化 JSON，采用简单提示词模板；未接入豆包时可切换内置 Mock。
- **风险引擎**：规则 + 量表阈值，红 / 黄 / 绿三级，阈值可配置。
- **预警处置**：风险记录、人工审核标记、列表高亮。
- **管理看板**：风险分布、量表统计、评估趋势等基础图表。
- **系统管理**：简单 RBAC（学生 / 管理员）、基础日志（预留）。
- **合规安全**：知情同意、姓名脱敏、JWT 接口鉴权。

## 技术栈

- 前端：Vue 3.5 + Vite 5.4 + Element Plus 2.8 + Pinia 2.2 + Vue Router 4.4 + Axios 1.7 + ECharts 5.5
- 后端：Spring Boot 3.2 + MyBatis-Plus 3.5 + MySQL 8 + JWT 0.12 + 豆包（火山方舟）API
- Java 版本：17

## 目录结构

```
student-mental-screening/                 # 聚合父工程（Maven）
├── pom.xml                               # 父 POM（继承 spring-boot-starter-parent）
├── backend/                              # Spring Boot 后端（子模块）
│   └── src/main/resources/db/schema.sql  # 建表脚本
├── frontend/                             # Vue3 前端
├── docs/                                 # 项目文档
│   ├── grill-report.md                   # 设计拷问报告
│   ├── domain-model.md                   # 领域模型与术语表
│   └── adr.md                            # 架构决策记录
└── README.md
`

## 快速启动

### 1. 初始化数据库

本地 MySQL 8 执行建表脚本：

```bash
mysql -uroot -p < backend/src/main/resources/db/schema.sql
```

修改 `.env` 文件中的数据库密码（或修改 `application.yml` 中的 `DB_PASSWORD` 环境变量引用）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/student_mental?...
    username: root
    password: root   # 改为你的密码
```

### 2. 启动后端

用 IDEA 打开项目**根目录**（聚合 Maven 工程），运行 `backend` 模块下的 `com.sms.SmsApplication`；或命令行在根目录执行：

```bash
mvn -pl backend spring-boot:run
```

后端默认端口 `8080`。首次启动会自动初始化默认账号与风险阈值配置。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端默认端口 `5173`，已配置 `/api` 代理到后端 `8080`。浏览器访问 http://localhost:5173

### 默认账号

| 角色   | 用户名    | 密码         |
|--------|-----------|--------------|
| 管理员 | `admin`   | `admin123`   |
| 学生   | `student` | `student123` |

> ⚠️ **安全提示**：首次登录后请立即修改默认密码。生产环境建议通过环境变量 `DEFAULT_ADMIN_PASSWORD`、`DEFAULT_STUDENT_PASSWORD`、`DEFAULT_COUNSELOR_PASSWORD` 设置强密码，避免使用默认值。


## 环境变量配置

敏感配置（数据库密码、API Key、JWT 密钥）通过环境变量注入，不再硬编码在 pplication.yml 中。

### 快速配置

1. 复制环境变量模板：
   `ash
   cp .env.example .env
   `

2. 编辑 .env 文件，填写实际值：
   `nv
   # 数据库密码
   DB_PASSWORD=你的数据库密码

   # JWT 密钥（必须，至少 32 字节）
   # 生成命令: openssl rand -base64 32
   JWT_SECRET=你的随机密钥

   # LLM 模式（默认 mock，无需 API Key 即可运行）
   LLM_PROVIDER=mock
   `

3. 启动时 Spring Boot 会自动读取 .env 文件（通过 spring-boot-dotenv 或 IDE 配置）。

> ⚠️ **安全提示**：.env 文件已被 .gitignore 忽略，永远不会提交到 Git 仓库。

### 各环境变量说明

| 变量 | 必填 | 默认值 | 说明 |
|------|------|--------|------|
| DB_PASSWORD | 否 | 123456 | MySQL 连接密码 |
| JWT_SECRET | **是** | 无 | JWT 签名密钥，至少 32 字节 |
| LLM_PROVIDER | 否 | mock | LLM 模式：mock 或 doubao |
| DOUBAO_API_KEY | 当 provider=doubao | 无 | 火山方舟 API Key |
| DOUBAO_MODEL 否 | doubao-seed-evolving | 模型 ID |
| DOUBAO_ENDPOINT | 否 | 火山方舟端点 | API 端点 URL |

## 豆包（火山方舟）接入

默认使用内置 Mock（`LLM_PROVIDER=mock`），无需 Key 即可联调完整流程。接入真实豆包时：

1. 在 [火山方舟](https://console.volcengine.com/ark) 创建 API Key 与推理接入点。
2. 在 `.env` 文件中设置环境变量：

```env
LLM_PROVIDER=doubao
DOUBAO_API_KEY=你的 API Key
DOUBAO_MODEL=你的推理接入点 ID 或模型名
```

> ⚠️ **不要**将 API Key 直接写入 `application.yml` 并提交到 Git。

调用失败时会自动回退到兜底内容，不阻断业务流程。

## 风险分级规则（可配置）

| 指标       | 绿   | 黄    | 红   |
|------------|------|-------|------|
| PHQ-9 总分 | < 10 | 10–14 | ≥ 15 |
| GAD-7 总分 | < 10 | 10–14 | ≥ 15 |

- 危机项：PHQ-9 第 9 题（自伤 / 自杀意念）得分 ≥ 2 时，直接判**红**。
- 阈值存储于 `config_item` 表，可调整后重启生效。

## 核心机制说明

1. **AI 仅交互、不判风险**：`LlmService` 只产出共情回复与 `{summary, suggestion}`，风险等级由 `RiskEngine` 独立计算。
2. **双轨筛查**：量表自评（客观分）+ AI 对话（辅助了解），风险以量表 + 规则为准。
3. **人工审核兜底**：红 / 黄级预警生成 `risk_record`，须管理员人工标记审核。
4. **合规**：知情同意强制签署、管理端姓名脱敏、JWT 鉴权、HTTPS 部署建议（生产环境需配置）。
