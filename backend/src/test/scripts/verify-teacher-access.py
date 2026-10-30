"""教师名单和数据授权隔离验收，复用 A02 的新库生命周期与同源预览。

只在 target 下创建测试库。--serve 保留预览十分钟，创建 STOP 文件可提前关闭。
"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from pathlib import Path
from urllib.parse import urlencode
import importlib.util
import subprocess

spec = importlib.util.spec_from_file_location("class_verification", Path(__file__).with_name("verify-class-management.py"))
v = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v)
h = v.h
h.RUN = h.ROOT / "backend/target/teacher-access-verification" / datetime.now().strftime("%Y%m%d-%H%M%S")
h.DATA = h.RUN / "mysql-data"
h.DB_PORT, h.API_PORT = 13318, 18083
h.BASE = f"http://127.0.0.1:{h.API_PORT}/api"
v.WEB_PORT = 15175
v.ADMIN_PASSWORD = "TeacherScopeTest123!"
sql, request = v.sql, v.request

def review_body(remark):
    return {'expectedVersion':0,'reviewSuggestion':'SUPPORT_PROVIDED','reviewRemark':remark}


def setup():
    h.db((h.ROOT / "backend/src/main/resources/db/schema.sql").read_text(encoding="utf-8"))
    hashed = h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(), h.bcrypt.gensalt()).decode()
    rows = [(1, 'admin', '管理员', 'ADMIN', None, 1), (2, 'teacher-a', '教师甲', 'COUNSELOR', None, 1),
            (3, 'teacher-b', '教师乙', 'COUNSELOR', None, 1), (4, 'teacher-empty', '教师丙', 'COUNSELOR', None, 1),
            (10, 'student-a', '本班学生甲', 'STUDENT', 'scope-010', 1),
            (11, 'student-b', '本班学生乙', 'STUDENT', 'scope-011', 1),
            (12, 'student-foreign', '其他班学生', 'STUDENT', 'scope-012', 1),
            (13, 'student-unassigned', '未分班学生', 'STUDENT', 'scope-013', 1),
            (14, 'student-disabled', '本班停用学生', 'STUDENT', 'scope-014', 0)]
    for uid, name, real, role, number, enabled in rows:
        number_sql = 'NULL' if number is None else "'" + number + "'"
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no,enabled,phone) VALUES({uid},'{name}','{hashed}','{real}','{role}',{number_sql},{enabled},'test-contact');")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'甲教师一班',2),(102,'甲教师二班',2),(103,'乙教师班级',3),(104,'甲教师空班',2);"
        "INSERT INTO class_student(student_id,class_id) VALUES(10,101),(11,102),(12,103),(14,101);"
        "INSERT INTO scale_record(id,user_id,scale_type,total_score) VALUES(1000,10,'PHQ9',12),(1001,10,'GAD7',4),(1002,14,'PHQ9',8),(1003,12,'GAD7',21),(1004,13,'GAD7',20);"
        "INSERT INTO assessment(id,user_id,scale_record_id,ai_summary,ai_suggestion,risk_level) VALUES"
        "(1000,10,1000,'private-report-a','private-advice-a','YELLOW'),(1001,10,1001,'private-report-b','private-advice-b','GREEN'),"
        "(1002,14,1002,'private-report-c','private-advice-c','GREEN'),(1003,12,1003,'private-foreign-report','private-foreign-advice','RED'),"
        "(1004,13,1004,'private-unassigned-report','private-unassigned-advice','RED');"
        "INSERT INTO risk_record(id,user_id,level,reason,status) VALUES(2000,10,'YELLOW','本班测试依据','PENDING'),"
        "(2001,11,'RED','第二班测试依据','PENDING'),(2002,12,'RED','其他班测试依据','PENDING'),"
        "(2003,13,'RED','未分班测试依据','PENDING'),(2004,14,'YELLOW','停用学生测试依据','PENDING'),"
        "(2011,10,'YELLOW','已审核测试','REVIEWED'),(2012,10,'YELLOW','并发权限测试','PENDING');"
        "INSERT INTO chat_message(id,user_id,role,content) VALUES(900,10,'USER','private-test-chat');")
    h.check(sql("SELECT COUNT(*) FROM sys_user;").stdout.strip() == '9', 'isolated fixture contains separate teachers, classes and unassigned students')


def verify():
    admin = h.login('admin', v.ADMIN_PASSWORD)
    a = h.login('teacher-a', v.ADMIN_PASSWORD)
    b = h.login('teacher-b', v.ADMIN_PASSWORD)
    empty = h.login('teacher-empty', v.ADMIN_PASSWORD)
    student = h.login('student-a', v.ADMIN_PASSWORD)
    request('GET', '/teacher/classes', code=401)
    h.check(True, 'anonymous teacher endpoint is rejected')
    endpoints = [('GET', '/teacher/classes', None), ('GET', '/teacher/classes/101/students', None),
                 ('GET', '/risk/list', None), ('POST', '/risk/2000/review', {'reviewRemark': 'unauthorized'}),
                 ('GET', '/dashboard/overview', None)]
    for role, token in (('administrator', admin), ('student', student)):
        for method, path, body in endpoints:
            request(method, path, body, token, 403)
        h.check(True, role + ' cannot read or review teacher screening data through direct API calls')
    listing = request('GET', '/teacher/classes?teacherId=3', token=a)
    h.check({row['id'] for row in listing['records']} == {101, 102, 104}, 'class ownership is derived from login, not a supplied teacher ID')
    h.check(set(listing['records'][0]) == {'id', 'className', 'studentCount'}, 'teacher class response exposes only minimal class fields')
    first = request('GET', '/teacher/classes?page=1&size=2', token=a)
    second = request('GET', '/teacher/classes?page=2&size=2', token=a)
    h.check(first['total'] == 3 and len(first['records']) == 2 and len(second['records']) == 1, 'class pagination counts only owned classes')
    request('GET', '/teacher/classes?page=0', token=a, code=400)
    request('GET', '/teacher/classes?size=51', token=a, code=400)
    request('GET', '/teacher/classes?' + urlencode({'keyword': 'a' * 81}), token=a, code=400)
    h.check(True, 'teacher pagination and search bounds are enforced')
    members = request('GET', '/teacher/classes/101/students', token=a)
    h.check({r['id'] for r in members['records']} == {10, 14}, 'roster includes only own class students and preserves disabled memberships')
    h.check(set(members['records'][0]) == {'id', 'realName', 'studentNo', 'enabled', 'classId', 'className'}, 'roster excludes login names, contacts, passwords, sessions, reports and chat')
    filtered = request('GET', '/teacher/classes/101/students?' + urlencode({'keyword': 'scope-010'}), token=a)
    h.check(filtered['total'] == 1 and filtered['records'][0]['id'] == 10, 'student search is constrained to the authorized class')
    for target in (103, 99999):
        request('GET', f'/teacher/classes/{target}/students', token=a, code=404)
    h.check(True, 'foreign and nonexistent classes both return not found')
    risks = request('GET', '/risk/list?teacherId=3&userId=12', token=a)
    h.check({r['id'] for r in risks} == {2000, 2001, 2004, 2011, 2012}, 'risk list excludes foreign and unassigned students even with forged filters')
    allowed_risk_fields = set('id userId realName studentNo classId className level taskId taskTitle ruleVersion evidenceStatus phq9Score phq9Severity phq9QuestionnaireVersion phq9SubmittedAt gad7Score gad7Severity gad7QuestionnaireVersion gad7SubmittedAt reviewCutoff phq9CutoffHit gad7CutoffHit safetyConcern reviewRequired evidenceCreatedAt reason status reviewRemark reviewerName createdAt reviewedAt reviewSuggestion reviewVersion reviewEvidenceChanged reviewUpdatedAt'.split())
    h.check(set(risks[0]) == allowed_risk_fields and risks[0]['realName'] != '本班学生甲', 'risk responses contain only masked identity, class, trigger and review fields')
    request('GET', '/risk/list?status=UNKNOWN', token=a, code=400)
    h.check(len(request('GET', '/risk/list?status=REVIEWED', token=a)) == 1, 'risk status filter is validated and scoped')
    overview = request('GET', '/dashboard/overview', token=a)
    h.check((overview['studentCount'], overview['assessmentCount'], overview['pendingRiskCount']) == (3, 3, 4), 'overview counts exclude foreign and unassigned data and include disabled enrolled students')
    distribution = {r['name']: r['value'] for r in overview['riskDistribution']}
    h.check(distribution == {'绿': 2, '黄': 1, '红': 0}, 'report distribution is scoped before grouping')
    scores = {r['scaleType']: (float(r['avgScore']), r['count']) for r in overview['scaleStats']}
    h.check(scores == {'PHQ9': (10.0, 2), 'GAD7': (4.0, 1)}, 'scale means and counts aggregate only owned students')
    h.check(sum(r['count'] for r in overview['trend']) == 3, 'trend excludes foreign and unassigned reports')
    for path in ('/assessment/list', '/assessment/1000', '/chat/history', '/scale/batch/00000000-0000-0000-0000-000000000001'):
        request('GET', path, token=a, code=403)
    h.check(True, 'teacher has no direct access to full reports or chat endpoints')
    for path in ('/assessment/list', '/chat/history', '/scale/questions/PHQ9', '/consent/latest'):
        request('GET', path, token=admin, code=403)
    request('POST', '/consent/agree', token=student)
    request('GET', '/scale/questions/PHQ9', token=student)
    request('GET', '/consent/latest', token=student)
    h.check(True, 'student routes retain student access and reject administrator access')
    h.check(request('GET', '/teacher/classes', token=empty)['total'] == 0 and request('GET', '/risk/list', token=empty) == [], 'teacher without classes has an empty roster and risk list')
    none = request('GET', '/dashboard/overview', token=empty)
    h.check(none['studentCount'] == none['assessmentCount'] == none['pendingRiskCount'] == 0 and none['scaleStats'] == [] and none['trend'] == [] and sum(r['value'] for r in none['riskDistribution']) == 0, 'all six aggregates are empty when teacher has no classes')
    for target in (2002, 2003, 99999):
        request('POST', f'/risk/{target}/review', review_body('not allowed'), a, 404)
    h.check(sql("SELECT COUNT(*) FROM audit_log WHERE action='风险审核';").stdout.strip() == '0', 'unauthorized risk IDs do not mutate or create review audit entries')
    request('POST', '/risk/2000/review', review_body('a' * 501), a, 400)
    h.check(sql('SELECT status FROM risk_record WHERE id=2000;').stdout.strip() == 'PENDING', 'oversized review note is rejected without changing status')

    # 模拟 A02 相同学生锁顺序的受控移班，验证先前通过范围查询的请求仍会重新授权。
    race_sql = "USE student_mental; BEGIN; SELECT id FROM sys_user WHERE id=10 FOR UPDATE; UPDATE class_student SET class_id=103 WHERE student_id=10; SELECT GET_LOCK('teacher_scope_transfer',0); DO SLEEP(3); COMMIT; SELECT RELEASE_LOCK('teacher_scope_transfer');"
    with (h.RUN / 'controlled-transfer.log').open('w', encoding='utf-8') as output:
        race = subprocess.Popen([str(h.MYSQL_HOME / 'bin/mysql.exe'), '--no-defaults', '--host=127.0.0.1', f'--port={h.DB_PORT}', '--user=root', f'--password={h.db_password}', '--batch', '-e', race_sql], stdout=output, stderr=output, creationflags=h.CHILD_FLAGS)
        try:
            h.wait_for(lambda: sql("SELECT IS_USED_LOCK('teacher_scope_transfer') IS NOT NULL;").stdout.strip() == '1', race, 'controlled transfer')
            request('POST', '/risk/2012/review', review_body('stale teacher'), a, 404)
            race.wait(timeout=8)
        finally:
            if race.poll() is None:
                race.terminate(); race.wait(timeout=5)
    h.check(sql('SELECT status FROM risk_record WHERE id=2012;').stdout.strip() == 'PENDING', 'review blocked behind a transfer rechecks current ownership before writing')
    request('PUT', '/admin/classes/101/students/10', {'expectedClassId': 103}, admin)
    request('POST', '/risk/2000/review', review_body('  本次核实记录  '), a)
    request('POST', '/risk/2000/review', review_body('must not replace'), a, 409)
    h.check(sql('SELECT CONCAT(reviewer_id,\':\',review_remark) FROM risk_record WHERE id=2000;').stdout.strip() == '2:本次核实记录', 'authorized review records teacher and note once; replay cannot overwrite it')
    sql("CREATE TRIGGER fail_teacher_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='teacher review rollback verification';")
    try:
        request('POST', '/risk/2004/review', review_body('rollback'), a, 500)
        h.check(sql('SELECT status FROM risk_record WHERE id=2004;').stdout.strip() == 'PENDING', 'audit insertion failure rolls back authorized review')
    finally:
        sql('DROP TRIGGER fail_teacher_audit;')
    before = int(sql("SELECT COUNT(*) FROM audit_log WHERE action='风险审核';").stdout.strip())
    with ThreadPoolExecutor(2) as pool:
        futures = [pool.submit(h.api, 'POST', '/risk/2001/review', review_body('concurrent'), a) for _ in range(2)]
        codes = sorted(f.result()['code'] for f in futures)
    h.check(codes == [200, 409] and int(sql("SELECT COUNT(*) FROM audit_log WHERE action='风险审核';").stdout.strip()) == before + 1, 'concurrent review succeeds once and audits once')
    details = sql("SELECT detail FROM audit_log WHERE action='风险审核';").stdout
    h.check('本次核实记录' not in details and 'private-' not in details, 'review operation logs contain IDs without private notes, reports or chat')
    request('PUT', '/admin/classes/103/students/10', {'expectedClassId': 101}, admin)
    request('POST', '/risk/2000/review', review_body('after move'), a, 404)
    h.check(2000 not in {r['id'] for r in request('GET', '/risk/list', token=a)} and 2000 in {r['id'] for r in request('GET', '/risk/list', token=b)}, 'transfer immediately changes risk ownership on subsequent requests')
    changed = request('GET', '/dashboard/overview', token=a)
    h.check((changed['studentCount'], changed['assessmentCount']) == (2, 1), 'transfer is reflected in subsequent teacher aggregate requests')
    request('PUT', '/admin/classes/102', {'className': '甲教师二班', 'teacherId': 3}, admin)
    request('GET', '/teacher/classes/102/students', token=a, code=404)
    request('POST', '/risk/2001/review', review_body('after reassignment'), a, 404)
    h.check(request('GET', '/teacher/classes/102/students', token=b)['records'][0]['id'] == 11, 'class reassignment revokes previous teacher and grants current teacher access')
    request('DELETE', '/admin/classes/101/students/14', token=admin)
    h.check(request('GET', '/dashboard/overview', token=a)['studentCount'] == 0 and request('GET', '/risk/list', token=a) == [], 'removing last student leaves no stale teacher screening data')
    for cid, name in ((101, '甲教师一班'), (104, '甲教师空班')):
        request('PUT', f'/admin/classes/{cid}', {'className': name, 'teacherId': 3}, admin)
    request('PUT', '/admin/users/2/role', {'role': 'ADMIN'}, admin)
    request('GET', '/teacher/classes', token=a, code=401)
    changed_role = h.login('teacher-a', v.ADMIN_PASSWORD)
    request('GET', '/teacher/classes', token=changed_role, code=403)
    h.check(True, 'role change revokes old token; newly logged-in administrator cannot retain teacher access')

    # 为浏览器保留可识别的虚构班级和学生，不恢复任何业务数据。
    request('PUT', '/admin/users/2/role', {'role': 'COUNSELOR'}, admin)
    for cid, name in ((101, '甲教师一班'), (104, '甲教师空班')):
        request('PUT', f'/admin/classes/{cid}', {'className': name, 'teacherId': 2}, admin)
    request('PUT', '/admin/classes/101/students/10', {'expectedClassId': 103}, admin)
    # 停用学生不能新分配，因此仅在测试库恢复其保留归属以演示停用标记。
    sql("INSERT INTO class_student(student_id,class_id) VALUES(14,101); INSERT INTO risk_record(id,user_id,level,reason,status) VALUES(2010,10,'YELLOW','浏览器核对的虚构预警','PENDING');")
    h.check(sql('SELECT ai_summary FROM assessment WHERE id=1000;').stdout.strip() == 'private-report-a' and sql('SELECT content FROM chat_message WHERE id=900;').stdout.strip() == 'private-test-chat', 'authorization changes preserve original reports and chat content')


v.verify = setup
v.verify_api = verify
if __name__ == '__main__':
    v.main()
