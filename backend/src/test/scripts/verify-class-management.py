"""A02 隔离验收；复用 A01 测试客户端，绝不连接已有业务库。

先打包后端并构建前端，再运行本脚本。--serve 在测试通过后保留环境最多十分钟，
供真实浏览器验证；在输出目录创建 STOP 文件即可提前关闭本次全部服务。
"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlencode
import argparse
import importlib.util
import json
import re
import socket
import subprocess
import threading
import time
import urllib.error
import urllib.request

spec = importlib.util.spec_from_file_location("account_verification", Path(__file__).with_name("verify-account-management.py"))
h = importlib.util.module_from_spec(spec)
spec.loader.exec_module(h)
h.RUN = h.ROOT / "backend/target/class-management-verification" / datetime.now().strftime("%Y%m%d-%H%M%S")
h.DATA = h.RUN / "mysql-data"
h.DB_PORT, h.API_PORT = 13317, 18082
h.BASE = f"http://127.0.0.1:{h.API_PORT}/api"
WEB_PORT = 15174
ADMIN_PASSWORD = "ClassTestAdmin123!"


def sql(statement, required=True):
    return h.db("USE student_mental; " + statement, required)


def request(method, path, body=None, token=None, code=200):
    result = h.api(method, path, body, token)
    if result["code"] != code:
        raise AssertionError(f"{method} {path}: expected {code}, got {result}")
    return result.get("data")


def class_body(name, teacher=2):
    return {"className": name, "teacherId": teacher}


def list_classes(admin, **params):
    return request("GET", "/admin/classes?" + urlencode(params), token=admin)


def verify():
    schema = (h.ROOT / "backend/src/main/resources/db/schema.sql").read_text(encoding="utf-8")
    old_schema, replaced = re.subn(r"-- 单层班级与学生当前归属（A02）.*?(?=-- 知情同意记录)", "", schema, flags=re.S)
    if replaced != 1:
        raise AssertionError("无法构造 A01 完成、A02 尚未迁移的旧库")
    h.db(old_schema)
    hashed = h.bcrypt.hashpw(ADMIN_PASSWORD.encode(), h.bcrypt.gensalt()).decode()
    sql("INSERT INTO sys_user(id,username,password,real_name,role,student_no,enabled) VALUES "
        f"(1,'admin','{hashed}','虚构管理员','ADMIN',NULL,1),"
        f"(2,'teacher-a','{hashed}','虚构教师甲','COUNSELOR',NULL,1),"
        f"(3,'teacher-b','{hashed}','虚构教师乙','COUNSELOR',NULL,1),"
        f"(4,'student-a','{hashed}','虚构学生甲','STUDENT','test-004',1),"
        f"(5,'disabled-student','{hashed}','虚构停用学生','STUDENT','test-005',0),"
        f"(6,'student-race','{hashed}','虚构并发学生','STUDENT','test-006',1),"
        f"(7,'admin-b','{hashed}','虚构管理员乙','ADMIN',NULL,1),"
        f"(8,'disabled-teacher','{hashed}','虚构停用教师','COUNSELOR',NULL,0);"
        "INSERT INTO scale_record(id,user_id,scale_type,total_score) VALUES(900,4,'GAD7',12);"
        "INSERT INTO assessment(id,user_id,scale_record_id,ai_summary,risk_level) VALUES(900,4,900,'preserved-summary','YELLOW');"
        "INSERT INTO chat_message(id,user_id,role,content) VALUES(900,4,'USER','preserved-test-ciphertext');")
    snapshot_query = "SELECT id,username,password,role,student_no,enabled,token_version FROM sys_user ORDER BY id;"
    before = sql(snapshot_query).stdout
    migration = (h.ROOT / "backend/src/main/resources/db/migrations/20261014_class_relationships.sql").read_text(encoding="utf-8")
    h.db(migration)
    h.check(before == sql(snapshot_query).stdout, "A02 migration preserves account identity, passwords, roles and sessions")
    h.check(sql("SELECT COUNT(*) FROM class_student;").stdout.strip() == "0", "migration does not infer or assign existing students to classes")
    h.db(migration)
    h.check(sql("SELECT COUNT(*) FROM school_class;").stdout.strip() == "0", "migration may be repeated without duplicate tables or data")
    h.db(schema.replace("student_mental", "class_fresh"))
    shape = "SELECT table_name,column_name,column_type,is_nullable,column_key FROM information_schema.columns WHERE table_schema='%s' AND table_name IN ('school_class','class_student') ORDER BY table_name,ordinal_position;"
    h.check(h.db(shape % "student_mental").stdout == h.db(shape % "class_fresh").stdout, "fresh schema and migrated A02 column definitions agree")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(900,'外键测试班',2);")
    missing_user = sql("INSERT INTO class_student(student_id,class_id) VALUES(99999,900);", False)
    missing_class = sql("INSERT INTO class_student(student_id,class_id) VALUES(4,99999);", False)
    h.check(missing_user.returncode != 0 and missing_class.returncode != 0, "database foreign keys reject nonexistent students and classes")
    sql("DELETE FROM school_class WHERE id=900;")


def verify_api():
    admin = h.login("admin", ADMIN_PASSWORD)
    second_admin = h.login("admin-b", ADMIN_PASSWORD)
    teacher = h.login("teacher-a", ADMIN_PASSWORD)
    student = h.login("student-a", ADMIN_PASSWORD)
    request("GET", "/admin/classes", code=401)
    h.check(True, "anonymous class access is rejected")
    endpoints = [("GET", "/admin/classes", None), ("POST", "/admin/classes", class_body("unauthorized")),
                 ("PUT", "/admin/classes/1", class_body("unauthorized")), ("DELETE", "/admin/classes/1", None),
                 ("GET", "/admin/classes/students", None), ("GET", "/admin/classes/1/students", None),
                 ("PUT", "/admin/classes/1/students/4", {"expectedClassId": None}),
                 ("DELETE", "/admin/classes/1/students/4", None)]
    for token, role in ((teacher, "teacher"), (student, "student")):
        for method, path, body in endpoints:
            request(method, path, body, token, 403)
        h.check(True, role + " cannot access any administrator class endpoint")
    a = request("POST", "/admin/classes", class_body("验证一班"), admin)["id"]
    b = request("POST", "/admin/classes", class_body("验证二班"), admin)["id"]
    c = request("POST", "/admin/classes", class_body("验证三班", 3), admin)["id"]
    h.check(a != b and list_classes(admin)["total"] == 3, "administrator creates distinct classes, including multiple classes per teacher")
    for body in (class_body("验证一班"), class_body("错误教师班", 4), class_body("停用教师班", 8),
                 class_body(" "), class_body("a" * 81), {"className": "缺教师"}):
        request("POST", "/admin/classes", body, admin, 400)
    h.check(True, "duplicate or invalid names, missing teachers, students and disabled teachers are rejected")
    request("POST", "/admin/classes", class_body("未知教师", 99999), admin, 404)
    request("GET", "/admin/classes?size=999", token=admin, code=400)
    request("GET", "/admin/classes?page=0", token=admin, code=400)
    request("GET", "/admin/classes?" + urlencode({"keyword": "a" * 81}), token=admin, code=400)
    request("GET", "/admin/classes/99999/students", token=admin, code=404)
    h.check(True, "missing targets, oversized pages, invalid pages and long searches are rejected")
    request("PUT", f"/admin/classes/{a}", class_body("验证一班更名", 3), admin)
    renamed = list_classes(admin, keyword="一班更名")["records"]
    h.check(len(renamed) == 1 and renamed[0]["id"] == a and renamed[0]["teacherId"] == 3, "rename and teacher reassignment preserve class identity")
    audit_count = sql("SELECT COUNT(*) FROM audit_log;").stdout
    request("PUT", f"/admin/classes/{a}", class_body("验证一班更名", 3), admin)
    h.check(audit_count == sql("SELECT COUNT(*) FROM audit_log;").stdout, "unchanged class save creates no duplicate audit action")
    for name in ("百分%班", "下划_班", "斜杠\\班"):
        request("POST", "/admin/classes", class_body(name), admin)
        result = list_classes(admin, keyword=name[2])
        h.check(result["total"] == 1 and result["records"][0]["className"] == name, "literal class search: " + name[2])
    for index in range(6):
        request("POST", "/admin/classes", class_body(f"分页验证{index}"), admin)
    first, second = list_classes(admin, page=1, size=10), list_classes(admin, page=2, size=10)
    h.check(first["total"] == 12 and len(first["records"]) == 10 and len(second["records"]) == 2,
            "class pagination has real totals and a distinct second page")
    fields = set(first["records"][0])
    h.check(fields <= {"id", "className", "teacherId", "teacherName", "teacherUsername", "teacherEnabled", "studentCount", "createdAt", "updatedAt"}, "class responses expose only class and teacher identity fields")
    candidates = request("GET", "/admin/classes/students", token=admin)
    h.check({r["id"] for r in candidates["records"]} == {4, 6}, "assignment candidates contain enabled students only")
    request("PUT", f"/admin/classes/{a}/students/4", {"expectedClassId": None}, admin)
    members = request("GET", f"/admin/classes/{a}/students", token=admin)
    h.check(members["total"] == 1 and members["records"][0]["id"] == 4, "student is assigned and appears in class members")
    h.check(set(members["records"][0]) <= {"id", "username", "realName", "studentNo", "enabled", "classId", "className"}, "member responses exclude contact details, passwords, reports and chat")
    h.check(list_classes(admin, keyword="一班更名")["records"][0]["studentCount"] == 1, "class student count follows assignment")
    request("DELETE", f"/admin/classes/{a}", token=admin, code=400)
    request("PUT", "/admin/users/3/status", {"enabled": False}, admin, 400)
    request("PUT", "/admin/users/3/role", {"role": "ADMIN"}, admin, 400)
    request("PUT", "/admin/users/4/role", {"role": "COUNSELOR"}, admin, 400)
    h.check(True, "nonempty class deletion, responsible teacher changes and enrolled student role changes are blocked")
    for target in (2, 5):
        request("PUT", f"/admin/classes/{a}/students/{target}", {"expectedClassId": None}, admin, 400)
    request("PUT", f"/admin/classes/{a}/students/99999", {"expectedClassId": None}, admin, 404)
    request("PUT", f"/admin/classes/{a}/students/6", {"expectedClassId": -1}, admin, 400)
    h.check(True, "assignment rejects teachers, disabled students, missing students and invalid original class IDs")
    request("PUT", "/admin/users/4/status", {"enabled": False}, admin)
    disabled = request("GET", f"/admin/classes/{a}/students", token=admin)
    h.check(disabled["records"][0]["enabled"] is False and disabled["total"] == 1, "disabled student stays enrolled and remains visible to administrator")
    request("DELETE", f"/admin/classes/{a}/students/4", token=admin)
    request("PUT", "/admin/users/4/role", {"role": "COUNSELOR"}, admin)
    h.check(True, "disabled student may be removed; role change succeeds after removing membership")
    request("PUT", "/admin/users/4/role", {"role": "STUDENT"}, admin)
    request("PUT", "/admin/users/4/status", {"enabled": True}, admin)
    request("PUT", f"/admin/classes/{a}/students/4", {"expectedClassId": None}, admin)
    request("PUT", f"/admin/classes/{b}/students/4", {"expectedClassId": a}, admin)
    h.check(sql("SELECT class_id FROM class_student WHERE student_id=4;").stdout.strip() == str(b), "transfer updates a single membership to the destination class")
    request("PUT", f"/admin/classes/{c}/students/4", {"expectedClassId": a}, admin, 409)
    request("DELETE", f"/admin/classes/{a}/students/4", token=admin, code=409)
    h.check(sql("SELECT class_id FROM class_student WHERE student_id=4;").stdout.strip() == str(b), "stale transfer and stale removal leave the current membership intact")
    audit_count = sql("SELECT COUNT(*) FROM audit_log;").stdout
    request("PUT", f"/admin/classes/{b}/students/4", {"expectedClassId": b}, admin)
    h.check(audit_count == sql("SELECT COUNT(*) FROM audit_log;").stdout, "same-class assignment is a no-op")
    request("PUT", f"/admin/classes/{a}/students/6", {"expectedClassId": None}, admin)
    with ThreadPoolExecutor(2) as pool:
        futures = [pool.submit(h.api, "PUT", f"/admin/classes/{target}/students/6", {"expectedClassId": a}, token)
                   for target, token in ((b, admin), (c, second_admin))]
        codes = sorted(f.result()["code"] for f in futures)
    h.check(codes == [200, 409], "two administrators racing to transfer one student yield one success and one conflict")
    h.check(sql("SELECT COUNT(*) FROM class_student WHERE student_id=6;").stdout.strip() == "1", "concurrent transfer never creates a second membership")
    old_class = sql("SELECT class_id FROM class_student WHERE student_id=4;").stdout.strip()
    sql("CREATE TRIGGER fail_class_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='A02 rollback verification';")
    try:
        request("PUT", f"/admin/classes/{c}/students/4", {"expectedClassId": int(old_class)}, admin, 500)
        h.check(sql("SELECT class_id FROM class_student WHERE student_id=4;").stdout.strip() == old_class,
                "audit insertion failure rolls back the membership transfer")
        request("POST", "/admin/classes", class_body("审计失败不得保留班级"), admin, 500)
        h.check(sql("SELECT COUNT(*) FROM school_class WHERE class_name='审计失败不得保留班级';").stdout.strip() == "0", "audit insertion failure rolls back class creation")
    finally:
        sql("DROP TRIGGER fail_class_audit;")
    request("DELETE", f"/admin/classes/{a}", token=admin)
    h.check(sql(f"SELECT COUNT(*) FROM school_class WHERE id={a};").stdout.strip() == "0", "empty class can be deleted")
    request("PUT", "/admin/users/3/status", {"enabled": False}, admin, 400)
    request("PUT", f"/admin/classes/{c}", class_body("验证三班", 2), admin)
    request("PUT", "/admin/users/3/status", {"enabled": False}, admin)
    h.check(True, "teacher can be disabled only after all responsible classes are reassigned")
    h.check(sql("SELECT CONCAT(total_score,':',ai_summary,':',content) FROM scale_record s JOIN assessment a ON a.scale_record_id=s.id JOIN chat_message m ON m.user_id=s.user_id WHERE s.id=900;").stdout.strip() == "12:preserved-summary:preserved-test-ciphertext", "class changes preserve historical scale, report and chat data")
    actions = sql("SELECT DISTINCT action FROM audit_log;").stdout
    h.check(all(action in actions for action in ("创建班级", "更新班级", "分配学生班级", "学生移班", "移出班级", "删除空班级")), "all successful class maintenance actions are audited")
    audit_text = sql("SELECT detail FROM audit_log;").stdout
    h.check(ADMIN_PASSWORD not in audit_text and "preserved-summary" not in audit_text and "preserved-test-ciphertext" not in audit_text,
            "class audit details contain no passwords or historical report and chat content")


class Preview(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(h.ROOT / "frontend/dist"), **kwargs)

    def do_GET(self):
        if self.path.startswith("/api/"):
            return self.proxy()
        if not self.path.startswith("/assets/") and self.path not in ("/favicon.svg", "/index.html"):
            self.path = "/index.html"
        super().do_GET()

    def proxy(self):
        body = self.rfile.read(int(self.headers.get("Content-Length", 0))) or None
        headers = {key: self.headers[key] for key in ("Content-Type", "Cookie", "Authorization", "X-SMS-User-Id") if key in self.headers}
        outgoing = urllib.request.Request(f"http://127.0.0.1:{h.API_PORT}" + self.path, data=body, headers=headers, method=self.command)
        try:
            response = urllib.request.urlopen(outgoing, timeout=15)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            self.send_response(response.status)
            for key, value in response.headers.items():
                if key.lower() not in ("connection", "transfer-encoding", "content-length"):
                    self.send_header(key, value)
            content = response.read()
            self.send_header("Content-Length", str(len(content)))
            self.end_headers()
            self.wfile.write(content)

    do_POST = do_PUT = do_DELETE = proxy

    def log_message(self, *args):
        pass


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--serve", action="store_true")
    options = parser.parse_args()
    h.RUN.mkdir(parents=True, exist_ok=False)
    for port in (h.DB_PORT, h.API_PORT, WEB_PORT):
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", port))
    mysql_server = app = web = None
    handles = []
    try:
        init = subprocess.run([str(h.MYSQL_HOME / "bin/mysqld.exe"), "--no-defaults", f"--basedir={h.MYSQL_HOME}",
                               f"--datadir={h.DATA}", "--initialize-insecure", f"--log-error={h.RUN / 'mysql-init.log'}"],
                              capture_output=True, timeout=90, creationflags=h.CHILD_FLAGS)
        if init.returncode:
            raise RuntimeError("隔离 MySQL 初始化失败: " + init.stderr.decode(errors="replace"))
        mysql_server = subprocess.Popen([str(h.MYSQL_HOME / "bin/mysqld.exe"), "--no-defaults", f"--basedir={h.MYSQL_HOME}",
                                         f"--datadir={h.DATA}", f"--port={h.DB_PORT}", "--bind-address=127.0.0.1", "--mysqlx=0",
                                         f"--log-error={h.RUN / 'mysql.log'}"], creationflags=h.CHILD_FLAGS)
        h.wait_for(lambda: h.mysql("SELECT 1", False).returncode == 0, mysql_server, "隔离 MySQL")
        verify()
        h.db("ALTER USER 'root'@'localhost' IDENTIFIED BY 'ClassVerificationOnly-2026';")
        h.db_password = "ClassVerificationOnly-2026"
        handles = [(h.RUN / name).open("w", encoding="utf-8") for name in ("backend.log", "backend.err.log")]
        app = subprocess.Popen([str(h.JAVA_HOME / "bin/java.exe"), "-Dfile.encoding=UTF-8", "-jar", str(h.ROOT / "backend/target/backend-1.0.0.jar"),
                                "--server.address=127.0.0.1", f"--server.port={h.API_PORT}",
                                f"--spring.datasource.url=jdbc:mysql://127.0.0.1:{h.DB_PORT}/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true",
                                "--spring.datasource.username=root", f"--spring.datasource.password={h.db_password}",
                                "--jwt.secret=isolated-class-verification-jwt-key-2026", "--sms.encryption.key=isolated-class-data-encryption-key-2026",
                                "--sms.cookie.secure=false", "--llm.provider=mock", "--llm.doubao.api-key=unused-test-key",
                                # A05 日志验收会走真实注册流程；系统默认关闭自助注册，隔离环境显式开启。
                                "--sms.registration.enabled=true",
                                "--llm.doubao.endpoint=http://127.0.0.1:1/unused"], cwd=h.RUN, stdout=handles[0], stderr=handles[1], creationflags=h.CHILD_FLAGS)
        h.wait_for(lambda: h.api("GET", "/auth/me")["code"] == 401, app, "测试后端")
        verify_api()
        result = {"checks": h.checks, "total": len(h.checks)}
        (h.RUN / "result.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"COMPLETED: {len(h.checks)} checks. Artifacts: {h.RUN}", flush=True)
        if options.serve:
            web = ThreadingHTTPServer(("127.0.0.1", WEB_PORT), Preview)
            threading.Thread(target=web.serve_forever, daemon=True).start()
            print(f"BROWSER READY: http://127.0.0.1:{WEB_PORT} ; test login admin / {ADMIN_PASSWORD}", flush=True)
            deadline = time.monotonic() + 600
            while time.monotonic() < deadline and not (h.RUN / "STOP").exists():
                time.sleep(0.5)
    finally:
        if web:
            web.shutdown()
            web.server_close()
        if app and app.poll() is None:
            app.terminate()
            app.wait(timeout=20)
        if mysql_server and mysql_server.poll() is None:
            h.mysql("SHUTDOWN;", required=False)
            try:
                mysql_server.wait(timeout=20)
            except subprocess.TimeoutExpired:
                mysql_server.terminate()
                mysql_server.wait(timeout=10)
        for handle in handles:
            handle.close()
        print("Isolated A02 services stopped.", flush=True)


if __name__ == "__main__":
    main()
