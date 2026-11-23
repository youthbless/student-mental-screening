# 本机演示清单

适用范围是本机毕业答辩。首次安装 Java 17、Maven、Node.js 和 MySQL 8 后，按[快速启动](../README.md#快速启动)建库并运行。

## 配置 `.env`

首次将根目录的 [模板](../.env.example) 复制为 `.env`。已有配置按下面的表核对。后端从启动目录或上一层读取 `.env`，系统环境变量优先。

| 变量 | 怎么填 |
| --- | --- |
| `DB_PASSWORD` | 本机 MySQL 密码。默认用户名为 `root` |
| `DB_URL` | 默认连接本机 `student_mental`，要求 SSL。本机 MySQL 未启用 SSL 时，用下方 URL 覆盖 |
| `JWT_SECRET`、`ENCRYPTION_KEY` | 两个不同的随机值，各至少 32 个 UTF-8 字节。已有加密数据须保留对应种子 |
| `SMS_COOKIE_SECURE` | 默认 `true`。本机 HTTP 演示可用 `false`，对外 HTTPS 保持 `true`。Chromium 对 `localhost` 有例外 |
| `SMS_REGISTRATION_ENABLED` | 默认 `false`。需要演示自助注册时才开启 |
| `CORS_ORIGINS` | 默认允许本机 `localhost:5173` 和 `127.0.0.1:5173`。换端口时填实际来源 |
| `LLM_PROVIDER` | 默认 `mock`。如需真实模型，设 `doubao` 并配置 `DOUBAO_API_KEY` |
| `DOUBAO_MODEL`、`DOUBAO_ENDPOINT` | 可选。默认模型为 `doubao-seed-evolving`，端点见模板 |

```dotenv
DB_URL=jdbc:mysql://localhost:3306/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
```

`.env` 的值直接填写。双引号会被当作值的一部分，曾导致豆包返回 401。将真实密钥留在本机。

## 空库演示账号

| 用户名 | 配置变量 |
| --- | --- |
| `admin` | `DEFAULT_ADMIN_PASSWORD` |
| `student`，学号 `20260001` | `DEFAULT_STUDENT_PASSWORD` |
| `counselor` | `DEFAULT_COUNSELOR_PASSWORD` |

每个密码为 8–64 个字符，最多 72 个 UTF-8 字节。已有账号库保留原密码。

## 彩排

1. 启动后端 8080 和前端 5173。初始化完成前，API 会返回 503。
2. 管理员检查班级、负责教师和学生名单。
3. 教师发布新任务，选一个未来的截止时间。
4. 学生签署同意，保存补充信息，完成两份量表并查看报告。
5. 教师查看任务统计。演示场景触发预警时，再查看依据并完成复核。

先用 Mock 跑完主流程。真实模型只在展示模型生成文案或知识问答时单独核对。
