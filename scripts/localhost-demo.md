# 本机演示清单

## 首次配置

按[快速启动](../README.md#快速启动)准备环境、建库，将[配置模板](../.env.example)复制为项目根目录的 `.env`。直接填值，不加引号。系统环境变量优先。

| 变量 | 填什么 |
| --- | --- |
| `DB_PASSWORD` | 本机 MySQL 密码，默认用户为 `root` |
| `JWT_SECRET`、`ENCRYPTION_KEY` | 分别生成随机值，每个至少 32 个 UTF-8 字节。已有加密数据时保留原加密密钥 |
| `DEFAULT_ADMIN_PASSWORD` | 管理员 `admin` 的初始密码 |
| `DEFAULT_STUDENT_PASSWORD` | 学生 `student` 的初始密码，学号为 `20260001` |
| `DEFAULT_COUNSELOR_PASSWORD` | 教师 `counselor` 的初始密码 |

仅当账号表为空时，才需去掉三个初始密码行前的 `#` 并填写。每个密码 8–64 个字符，且最多 72 个 UTF-8 字节。已有账号沿用原密码，真实密钥只放本机。

## 按需配置

- 本机 MySQL 未启用 SSL 时，取消模板中 `DB_URL` 行的注释，核对端口和库名。默认连接本机 `student_mental`，要求 SSL。
- 本机用 HTTP 演示时，可设 `SMS_COOKIE_SECURE=false`。对外使用 HTTPS 时保留默认值 `true`。
- 演示学生自助注册时，设 `SMS_REGISTRATION_ENABLED=true`。默认关闭。
- 前端换端口时，在 `CORS_ORIGINS` 填实际来源。默认允许 `http://localhost:5173` 和 `http://127.0.0.1:5173`。
- 默认用 `mock` 演示。使用真实豆包时，设 `LLM_PROVIDER=doubao` 并填写 `DOUBAO_API_KEY`。自定义模型或端点时再填 `DOUBAO_MODEL` 或 `DOUBAO_ENDPOINT`。

## 彩排

1. 启动后端 8080 和前端 5173。初始化完成前，API 会返回 503。
2. 管理员检查班级、负责教师和学生名单。
3. 教师发布新任务，选一个未来的截止时间。
4. 学生签署同意，保存补充信息，完成两份量表并查看报告。
5. 教师查看任务统计。演示场景触发预警时，再查看依据并完成复核。
