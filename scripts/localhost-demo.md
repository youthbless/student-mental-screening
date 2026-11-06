# 本机 HTTP 演示清单

只用于毕业答辩前在本机浏览器里走通演示。不要把这里的取值用于对外访问的环境。仓库不保存真实密码。

## 要设置的环境变量

在项目根目录把 `.env.example` 复制为 `.env`。至少填写：

| 变量 | 本机演示 |
| --- | --- |
| `DB_PASSWORD` | 本机 MySQL 密码。启动时不能为空 |
| `DB_URL` | 本机 MySQL **没有 SSL** 时必须设置，整段覆盖默认地址。见下方示例 |
| `JWT_SECRET` | 随机字符串，UTF-8 至少 32 字节，且与 `ENCRYPTION_KEY` 不同 |
| `ENCRYPTION_KEY` | 另一个随机字符串，UTF-8 至少 32 字节 |
| `LLM_PROVIDER` | `mock`。不必填写豆包 Key |
| `SMS_COOKIE_SECURE` | `false`。只用于 `http://localhost` 或 `http://127.0.0.1` |
| `DEFAULT_ADMIN_PASSWORD` | 账号表为空时必填。用户名 `admin` |
| `DEFAULT_STUDENT_PASSWORD` | 账号表为空时必填。用户名 `student`，学号 `20260001` |
| `DEFAULT_COUNSELOR_PASSWORD` | 账号表为空时必填。用户名 `counselor`（教师） |

三个初始密码各自 8–64 个字符，UTF-8 不超过 72 字节。账号表里已经有人时，改这些变量不会重置密码。

`DOUBAO_ENDPOINT` 可以不写。未设置时使用 `https://ark.cn-beijing.volces.com/api/v3/chat/completions`，Mock 模式不会去调用它。

本机未启用 SSL 的 MySQL 示例（按实际端口和库名修改）：

```dotenv
DB_URL=jdbc:mysql://localhost:3306/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
```

未设置 `DB_URL` 时，默认地址带 `useSSL=true&requireSSL=true&allowPublicKeyRetrieval=false`。那种地址连不上没有 SSL 的本机 MySQL。

## Cookie

`SMS_COOKIE_SECURE` 默认是 `true`。登录令牌只写在名为 `sms_token` 的 httpOnly Cookie 里，响应 JSON 不含 JWT。

- `true`：Cookie 带 Secure。浏览器只在 HTTPS 下保存并发送它。用 `http://localhost:5173` 时，登录请求可能返回成功，但随后页面仍是未登录。
- `false`：仅本机 HTTP 演示。浏览器会在 `http://localhost` 和 `http://127.0.0.1` 带回这枚 Cookie。
- 对外或 HTTPS 演示保持 `true`，不要为了省事在可被他人访问的 HTTP 上关掉 Secure。

登出会按同一组 Path、Secure、HttpOnly、SameSite 清掉 Cookie，并且只把 `token_version` 加一。

## 怎么启动

全新库先执行 `backend/src/main/resources/db/schema.sql`。已有库不要重复跑增量迁移，见 README。

```bash
mvn -pl backend spring-boot:run
```

另开一个终端：

```bash
cd frontend
npm install
npm run dev
```

浏览器打开 `http://localhost:5173`。前端把 `/api` 代理到后端 `8080`。启动检查完成前接口返回 503。

空账号库用上面三个用户名和你在 `.env` 里写的密码登录。管理员进账号管理，教师进负责班级，学生进筛查任务。教师没有负责班级时列表为空，需要管理员先建班并分配学生。
