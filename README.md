# 学生心理状态辅助筛查与预警系统

本项目用于毕业答辩演示。学生填写 PHQ-9 和 GAD-7，系统按固定规则生成报告。需要跟进时，由当前负责教师复核。筛查结果仅供参考，医学诊断由专业人员完成。

| 角色 | 可以做什么 |
| --- | --- |
| 学生 | 签署或撤回知情同意、完成教师发布的任务、查看报告、使用陪伴聊天和知识问答、查看求助资源 |
| 教师 | 查看负责班级、发布任务、查看筛查摘要、复核预警、查看任务统计 |
| 管理员 | 管理账号、班级、知识条目和求助资源，查询管理及认证日志 |

模型负责报告文案、陪伴聊天和知识问答。分数、安全关注和复核条件由 `RiskEngine` 计算。详见[总架构](docs/architecture-overview.md)和[学生端规则](docs/modules-student.md#screening-report)。

<a name="当前实施进度2026-10-27"></a>

## 当前验证

2026-12-25，后端 259 项、前端 116 项、三角色接口 47 项、浏览器恢复 9 项通过。后端打包和前端构建成功。详见[业务重构修复复测](docs/system-test.md#2026-12-25-业务重构修复复测)。

2026-11-23，后端 244 项、前端 89 项测试通过，后端打包和前端构建成功。历次彩排、截图和复现步骤见[验收记录](docs/overall-acceptance.md)。

正式环境待定。使用真实学生数据前，先完成[部署核对](docs/deployment-readiness.md)和[专业审核](docs/professional-review-package.md)。

## 快速启动

准备 Java 17、Maven、MySQL 8 和 Node.js。CI 用 Node.js 20。

1. 从项目根目录给全新数据库建表。已有库先查[数据库升级](#数据库与升级)。

   ```powershell
   mysql -u root -p -e "source backend/src/main/resources/db/schema.sql"
   ```

2. 首次运行时复制配置模板，再按[本机演示清单](scripts/localhost-demo.md)填写 `.env`。

   ```powershell
   Copy-Item .env.example .env
   ```

3. 从项目根目录启动后端。后端使用 8080 端口。

   ```powershell
   mvn -pl backend spring-boot:run
   ```

4. 在另一个终端启动前端，打开 [本机页面](http://localhost:5173)。

   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

空账号库会创建 `admin`、`student` 和 `counselor`。密码由本机配置提供。已有库继续使用原账号。演示前，管理员先建班、指定教师并分配学生，教师再发布一个未截止的任务。

## 数据库与升级

新库使用 [schema.sql](backend/src/main/resources/db/schema.sql)。已有库先核对结构和迁移记录，备份并停应用，再选择尚未执行的脚本。顺序和前置条件见[部署核对](docs/deployment-readiness.md#数据库升级)。本机 A04 迁移记录见[求助资源](docs/modules-admin.md#help-resources--数据库与升级)。

## 常用检查

```powershell
mvn -pl backend test
mvn -pl backend package
cd frontend
npm test
npm run build
```

## 从哪里找代码

| 位置 | 内容 |
| --- | --- |
| `frontend/src` | Vue 页面、路由、会话和 API 请求 |
| `backend/src/main/java/com/sms` | Spring Boot 控制器、业务服务和 MyBatis-Plus Mapper |
| `backend/src/main/resources/db` | MySQL 建表和迁移 |
| `backend/src/test`、`frontend/test` | 自动化测试和隔离验收脚本 |
| [文档目录](docs/README.md) | 按角色查用法，按主题查设计与验收 |
