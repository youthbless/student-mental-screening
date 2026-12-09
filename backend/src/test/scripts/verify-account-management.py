"""A01 隔离联调：仅创建 target 下的新 MySQL 数据目录，结束时关闭本次服务。

需要 Python bcrypt（仅用于虚构账号夹具）、本机 MySQL 8、JDK 17 和已打包后端。
不读取 .env；后端所有连接、密钥与模型配置均由本脚本使用测试值覆盖。
"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from pathlib import Path
import json
import os
import re
import socket
import subprocess
import time
import urllib.error
import urllib.request

import bcrypt

ROOT = Path(__file__).resolve().parents[4]
MYSQL_HOME = Path(os.environ.get("SMS_TEST_MYSQL_HOME", "C:/MySQL/MySQL Server 8.0"))
JAVA_HOME = Path(os.environ.get("SMS_TEST_JAVA_HOME", "C:/Program Files/Java/jdk-17"))
RUN = ROOT / "backend/target/account-management-verification" / datetime.now().strftime("%Y%m%d-%H%M%S")
DATA = RUN / "mysql-data"
DB_PORT, API_PORT = 13316, 18081
BASE = f"http://127.0.0.1:{API_PORT}/api"
CHILD_FLAGS = getattr(subprocess, "CREATE_NO_WINDOW", 0)
checks = []
db_password = ""


def check(condition, description):
    if not condition:
        raise AssertionError(description)
    checks.append(description)
    print(f"PASS {len(checks):02d}: {description}", flush=True)


def mysql(sql, required=True):
    result = subprocess.run([str(MYSQL_HOME / "bin/mysql.exe"), "--no-defaults", "--host=127.0.0.1",
                             f"--port={DB_PORT}", "--user=root", f"--password={db_password}", "--connect-timeout=2",
                             "--default-character-set=utf8mb4", "--batch", "--raw", "--skip-column-names"],
                            input=sql, encoding="utf-8", capture_output=True, timeout=15,
                            creationflags=CHILD_FLAGS)
    if required and result.returncode:
        raise RuntimeError(result.stderr)
    return result


def db(sql, required=True):
    actual = mysql("SELECT @@datadir;").stdout.strip()
    if Path(actual).resolve() != DATA.resolve():
        raise RuntimeError("隔离数据库路径校验失败，拒绝写入")
    return mysql(sql, required)


# 登录与注册的令牌只经 HttpOnly Cookie sms_token 下发，不再进入 JSON。
# 脚本读取最近一次下发的 Cookie 值，再以 Bearer 头携带；拦截器仍兼容 API 客户端。
last_token = None


def remember_session(response):
    global last_token
    for header in response.headers.get_all("Set-Cookie") or []:
        match = re.match(r"sms_token=([^;]*)", header)
        if match and match.group(1):
            last_token = match.group(1)


def api(method, path, body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(BASE + path, data=None if body is None else json.dumps(body).encode(),
                                     headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=12) as response:
            remember_session(response)
            return json.load(response)
    except urllib.error.HTTPError as error:
        remember_session(error)
        return json.load(error)


def login(username, password):
    global last_token
    last_token = None
    result = api("POST", "/auth/login", {"username": username, "password": password})
    if result["code"] != 200:
        raise AssertionError("测试账号登录失败: " + username)
    if not last_token:
        raise AssertionError("登录响应未下发 sms_token Cookie: " + username)
    return last_token


def account(username, role, number=None):
    return {"username": username, "password": "ExamplePass123!", "realName": "虚构测试用户",
            "role": role, "studentNo": number}


def wait_for(predicate, process, label):
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError(label + "提前退出，请查看 " + str(RUN))
        try:
            if predicate():
                return
        except (OSError, ValueError, RuntimeError):
            pass
        time.sleep(0.4)
    raise TimeoutError(label + "启动超时")


def main():
    global db_password
    RUN.mkdir(parents=True, exist_ok=False)
    for port in (DB_PORT, API_PORT):
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", port))
    mysql_server = app = None
    log_handles = []
    try:
        init = subprocess.run([str(MYSQL_HOME / "bin/mysqld.exe"), "--no-defaults",
                               f"--basedir={MYSQL_HOME}", f"--datadir={DATA}", "--initialize-insecure",
                               f"--log-error={RUN / 'mysql-init.log'}"], capture_output=True,
                              timeout=90, creationflags=CHILD_FLAGS)
        if init.returncode:
            raise RuntimeError("隔离 MySQL 初始化失败: " + init.stderr.decode(errors="replace"))
        mysql_server = subprocess.Popen([str(MYSQL_HOME / "bin/mysqld.exe"), "--no-defaults",
                                        f"--basedir={MYSQL_HOME}", f"--datadir={DATA}",
                                        f"--port={DB_PORT}", "--bind-address=127.0.0.1", "--mysqlx=0",
                                        f"--log-error={RUN / 'mysql.log'}"], creationflags=CHILD_FLAGS)
        wait_for(lambda: mysql("SELECT 1", False).returncode == 0, mysql_server, "隔离 MySQL")

        schema = (ROOT / "backend/src/main/resources/db/schema.sql").read_text(encoding="utf-8")
        # 只退回账号表；后续知识／资源表也有 enabled，不能全文件删除同名字段。
        user_start = schema.index("CREATE TABLE IF NOT EXISTS sys_user")
        user_end = schema.index(";", user_start) + 1
        old_user = "\n".join(line for line in schema[user_start:user_end].splitlines()
                               if not any(marker in line for marker in ("    enabled ", "    token_version ", "uk_user_student_no")))
        old_user = old_user.replace("    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP,",
                                        "    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP", 1)
        old_schema = schema[:user_start] + old_user + schema[user_end:]
        db(old_schema)
        password_hash = bcrypt.hashpw(b"TestAdminPass123!", bcrypt.gensalt()).decode()
        db("USE student_mental; INSERT INTO sys_user(id,username,password,real_name,role,student_no) "
           f"VALUES(1,'admin','{password_hash}','Test Admin','ADMIN',NULL),"
           f"(2,'legacy','{password_hash}','Legacy Student','STUDENT','legacy-001');"
           "INSERT INTO scale_record(id,user_id,scale_type,total_score,severity) VALUES(900,2,'GAD7',21,'SEVERE');"
           "INSERT INTO assessment(id,user_id,scale_record_id,ai_summary,risk_level) VALUES(900,2,900,'legacy-summary','RED');")
        snapshot = db("USE student_mental; SELECT id,username,password,role,student_no FROM sys_user ORDER BY id;").stdout
        migration = (ROOT / "backend/src/main/resources/db/migrations/20261014_account_management.sql").read_text(encoding="utf-8")
        db(migration)
        check(snapshot == db("USE student_mental; SELECT id,username,password,role,student_no FROM sys_user ORDER BY id;").stdout,
              "migration preserves existing account identity, password and role")
        check(db("USE student_mental; SELECT COUNT(*) FROM sys_user WHERE enabled=1 AND token_version=0;").stdout.strip() == "2",
              "legacy accounts receive enabled status and session version zero")
        check(db("USE student_mental; SELECT CONCAT(risk_level,':',ai_summary) FROM assessment WHERE id=900;").stdout.strip() == "RED:legacy-summary",
              "migration preserves historical reports")
        db(schema.replace("student_mental", "account_fresh"))
        check(db("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='account_fresh' "
                 "AND table_name='sys_user' AND column_name IN ('enabled','token_version');").stdout.strip() == "2",
              "fresh schema includes account status and session version")
        db(old_schema.replace("student_mental", "account_duplicates"))
        db("USE account_duplicates; INSERT INTO sys_user(username,password,student_no) VALUES('a','x','duplicate'),('b','y','duplicate');")
        failed = db(migration.replace("USE student_mental;", "USE account_duplicates;"), required=False)
        check(failed.returncode != 0 and db("SELECT COUNT(*) FROM information_schema.columns "
              "WHERE table_schema='account_duplicates' AND table_name='sys_user' AND column_name='enabled';").stdout.strip() == "0",
              "duplicate legacy student numbers reject migration without partial schema changes")

        db("ALTER USER 'root'@'localhost' IDENTIFIED BY 'AccountVerificationOnly-2026';")
        db_password = "AccountVerificationOnly-2026"

        stdout = (RUN / "backend.log").open("w", encoding="utf-8")
        stderr = (RUN / "backend.err.log").open("w", encoding="utf-8")
        log_handles += [stdout, stderr]
        app = subprocess.Popen([str(JAVA_HOME / "bin/java.exe"), "-Dfile.encoding=UTF-8", "-jar",
                                str(ROOT / "backend/target/backend-1.0.0.jar"),
                                "--server.address=127.0.0.1", f"--server.port={API_PORT}",
                                f"--spring.datasource.url=jdbc:mysql://127.0.0.1:{DB_PORT}/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true",
                                "--spring.datasource.username=root", f"--spring.datasource.password={db_password}",
                                "--jwt.secret=isolated-account-verification-jwt-key-2026",
                                "--sms.encryption.key=isolated-account-data-encryption-key-2026",
                                "--sms.cookie.secure=false", "--llm.provider=mock",
                               # 系统默认关闭自助注册；本脚本要验证注册只生成学生角色，隔离环境显式开启。
                               "--sms.registration.enabled=true",
                                "--llm.doubao.api-key=unused-test-key", "--llm.doubao.endpoint=http://127.0.0.1:1/unused"],
                               cwd=RUN, stdout=stdout, stderr=stderr, creationflags=CHILD_FLAGS)
        wait_for(lambda: api("GET", "/auth/me")["code"] == 401, app, "测试后端")
        admin = login("admin", "TestAdminPass123!")
        check(api("GET", "/admin/users")["code"] == 401, "anonymous account listing is rejected")
        listing = api("GET", "/admin/users", token=admin)
        check(listing["code"] == 200 and listing["data"]["total"] == 2, "administrator can list migrated accounts")
        check(all("password" not in row and "tokenVersion" not in row for row in listing["data"]["records"]),
              "account responses exclude password hashes and session versions")
        check(api("GET", "/admin/users?size=1000", token=admin)["code"] == 400, "unbounded pagination is rejected")
        check(api("PUT", "/admin/users/1/status", {"enabled": False}, admin)["code"] == 400, "last administrator cannot be disabled")
        check(api("PUT", "/admin/users/1/role", {"role": "COUNSELOR"}, admin)["code"] == 400, "last administrator cannot be demoted")
        created = api("POST", "/admin/users", account("new-student", "STUDENT", "new-001"), admin)
        check(created["code"] == 200 and created["data"]["enabled"], "administrator creates enabled student account")
        student_id = created["data"]["id"]
        student = login("new-student", "ExamplePass123!")
        check(api("GET", "/admin/users", token=student)["code"] == 403, "student cannot use administrator endpoints")
        teacher_result = api("POST", "/admin/users", account("teacher", "COUNSELOR"), admin)
        check(teacher_result["code"] == 200, "teacher can be created without student number")
        teacher_id = teacher_result["data"]["id"]
        teacher = login("teacher", "ExamplePass123!")
        check(api("GET", "/admin/users", token=teacher)["code"] == 403, "teacher cannot use administrator endpoints")
        check(api("POST", "/admin/users", account("new-student", "STUDENT", "new-002"), admin)["code"] == 1006, "duplicate username is rejected")
        check(api("POST", "/admin/users", account("other", "STUDENT", "new-001"), admin)["code"] == 1007, "duplicate student number is rejected")
        check(api("POST", "/admin/users", account("bad-role", "ROOT"), admin)["code"] == 400, "unknown role is rejected")
        check(api("POST", "/admin/users", account("no-number", "STUDENT"), admin)["code"] == 400, "student creation requires a number")
        bad_password = account("short-password", "ADMIN"); bad_password["password"] = "short"
        check(api("POST", "/admin/users", bad_password, admin)["code"] == 400, "short password is rejected")
        path = f"/admin/users/{student_id}"
        check(api("PUT", path + "/status", {"enabled": False}, admin)["code"] == 200, "administrator disables student")
        check(api("GET", "/auth/me", token=student)["code"] == 401, "disabled account token is rejected")
        check(api("POST", "/auth/login", {"username": "new-student", "password": "ExamplePass123!"})["code"] == 1003, "disabled account cannot log in")
        filtered = api("GET", "/admin/users?enabled=false&role=STUDENT&keyword=new-student", token=admin)
        check(filtered["data"]["total"] == 1 and filtered["data"]["records"][0]["id"] == student_id, "role, keyword and disabled filters compose correctly")
        check(api("PUT", path + "/status", {"enabled": True}, admin)["code"] == 200, "administrator reenables student")
        check(api("GET", "/auth/me", token=student)["code"] == 401, "reenabling never restores an old token")
        student = login("new-student", "ExamplePass123!")
        check(api("POST", path + "/password", {"password": "NewPassword123!"}, admin)["code"] == 200, "administrator resets password")
        check(api("GET", "/auth/me", token=student)["code"] == 401, "password reset revokes existing session")
        check(api("POST", "/auth/login", {"username": "new-student", "password": "ExamplePass123!"})["code"] == 1003, "old password stops working")
        student = login("new-student", "NewPassword123!")
        check(api("PUT", path + "/role", {"role": "COUNSELOR"}, admin)["code"] == 200, "administrator changes student role to teacher")
        check(api("GET", "/auth/me", token=student)["code"] == 401, "role change revokes existing session")
        changed = login("new-student", "NewPassword123!")
        check(api("GET", "/auth/me", token=changed)["data"]["studentNo"] == "new-001", "role change preserves student identity")
        check(api("PUT", f"/admin/users/{teacher_id}/role", {"role": "STUDENT"}, admin)["code"] == 400, "first student assignment requires number")
        check(api("PUT", f"/admin/users/{teacher_id}/role", {"role": "STUDENT", "studentNo": "new-003"}, admin)["code"] == 200, "first student assignment accepts unique number")
        check(api("PUT", "/admin/users/99999/status", {"enabled": False}, admin)["code"] == 404, "unknown account update is rejected")
        registration = api("POST", "/auth/register", {"username": "self-signup", "password": "SelfSignup123!", "realName": "Test Student", "studentNo": "new-004", "role": "ADMIN"})
        check(registration["code"] == 200 and registration["data"]["user"]["role"] == "STUDENT", "self registration remains student only")
        extra = api("POST", "/admin/users", account("second-admin", "ADMIN"), admin)
        check(extra["code"] == 200, "administrator can create another administrator")
        extra_id = extra["data"]["id"]
        extra_token = login("second-admin", "ExamplePass123!")
        with ThreadPoolExecutor(2) as pool:
            futures = [pool.submit(api, "PUT", f"/admin/users/{target}/role", {"role": "COUNSELOR"}, token)
                       for target, token in ((1, admin), (extra_id, extra_token))]
            codes = sorted(future.result()["code"] for future in futures)
        check(codes == [200, 400], "concurrent demotions leave exactly one enabled administrator")
        check(db("USE student_mental; SELECT COUNT(*) FROM sys_user WHERE role='ADMIN' AND enabled=1;").stdout.strip() == "1", "administrator invariant holds in real database")
        check(db("USE student_mental; SELECT COUNT(*) FROM audit_log WHERE action IN ('创建账号','分配角色','重置密码','停用账号','启用账号');").stdout.strip() != "0", "successful changes produce operation audit records")
        audit_text = db("USE student_mental; SELECT detail FROM audit_log WHERE detail IS NOT NULL;").stdout
        check(not any(password in audit_text for password in ("ExamplePass123!", "NewPassword123!", "SelfSignup123!")), "audit records never contain test passwords")
        print(f"COMPLETED: {len(checks)} checks. Artifacts: {RUN}", flush=True)
        (RUN / "result.json").write_text(json.dumps({"checks": checks, "total": len(checks)}, ensure_ascii=False, indent=2), encoding="utf-8")
    finally:
        if app and app.poll() is None:
            app.terminate(); app.wait(timeout=20)
        if mysql_server and mysql_server.poll() is None:
            mysql("SHUTDOWN;", required=False)
            try:
                mysql_server.wait(timeout=20)
            except subprocess.TimeoutExpired:
                mysql_server.terminate(); mysql_server.wait(timeout=10)
        for handle in log_handles:
            handle.close()
        print("Isolated test services stopped.", flush=True)


if __name__ == "__main__":
    main()
