"""教师任务隔离验收：只创建 target 下的新 MySQL 数据目录，复用 A02 生命周期。"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path
import importlib.util
import time
import uuid

spec=importlib.util.spec_from_file_location('class_verification',Path(__file__).with_name('verify-class-management.py'))
v=importlib.util.module_from_spec(spec); spec.loader.exec_module(v)
h=v.h
h.RUN=h.ROOT/'backend/target/screening-task-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data'
h.DB_PORT,h.API_PORT=13319,18084
h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15176
v.ADMIN_PASSWORD='TaskVerification123!'
sql,request=v.sql,v.request
LEGACY='123e4567-e89b-42d3-a456-426614174000'

def setup():
    schema=(h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8')
    start=schema.index('-- 教师筛查任务'); end=schema.index('-- 知情同意记录',start)
    h.db(schema[:start]+schema[end:])
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role,enabled in [(1,'admin','ADMIN',1),(2,'teacher-a','COUNSELOR',1),(3,'teacher-b','COUNSELOR',1),
                                  (10,'student-a','STUDENT',1),(11,'student-b','STUDENT',1),(12,'student-later','STUDENT',1),
                                  (13,'student-disabled','STUDENT',0),(14,'student-foreign','STUDENT',1)]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no,enabled) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','task-{uid}',{enabled});")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'教师甲一班',2),(102,'教师乙班级',3),(103,'教师甲空班',2);"
        "INSERT INTO class_student(student_id,class_id) VALUES(10,101),(11,101),(13,101),(14,102);"
        f"INSERT INTO scale_record(id,user_id,batch_id,scale_type,total_score) VALUES(900,10,'{LEGACY}','PHQ9',0);"
        "INSERT INTO assessment(id,user_id,scale_record_id,ai_summary,risk_level) VALUES(900,10,900,'legacy-preserved','GREEN');")
    before=sql('SELECT * FROM scale_record; SELECT * FROM assessment;').stdout
    migration=(h.ROOT/'backend/src/main/resources/db/migrations/20261016_screening_tasks.sql').read_text(encoding='utf-8')
    h.db(migration); h.db(migration)
    h.check(sql('SELECT * FROM scale_record; SELECT * FROM assessment;').stdout==before,'migration is repeatable and leaves legacy rounds and reports unchanged')
    h.check(sql('SELECT COUNT(*) FROM screening_task_student;').stdout.strip()=='0','migration does not manufacture tasks for historical rounds')
    h.db(schema.replace('student_mental','task_fresh'))
    shape="SELECT table_name,column_name,column_type,is_nullable,column_key FROM information_schema.columns WHERE table_schema='%s' AND table_name IN ('screening_task','screening_task_student') ORDER BY table_name,ordinal_position;"
    h.check(h.db(shape%'student_mental').stdout==h.db(shape%'task_fresh').stdout,'fresh and migrated task schemas agree')
    # 后续报告模块要求先保存补充信息；完成任务迁移核对后补齐当前应用的前置结构。
    h.db((h.ROOT/'backend/src/main/resources/db/migrations/20261016_screening_report.sql').read_text(encoding='utf-8'))

def publish(token,class_id=101,title='期中筛查',deadline=None,code=200):
    return request('POST','/teacher/tasks',{'classId':class_id,'title':title,'deadline':deadline or (datetime.now()+timedelta(days=1)).strftime('%Y-%m-%d %H:%M:%S')},token,code)

def submit(token,batch,kind='PHQ9',code=200):
    return request('POST','/scale/submit',{'batchId':batch,'scaleType':kind,'answers':[0]*(9 if kind=='PHQ9' else 7)},token,code)

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD); a=h.login('teacher-a',v.ADMIN_PASSWORD); b=h.login('teacher-b',v.ADMIN_PASSWORD)
    student=h.login('student-a',v.ADMIN_PASSWORD); other=h.login('student-b',v.ADMIN_PASSWORD)
    later=h.login('student-later',v.ADMIN_PASSWORD); foreign=h.login('student-foreign',v.ADMIN_PASSWORD)
    request('GET','/teacher/tasks',code=401)
    for token in (admin,student):
        publish(token,code=403); request('GET','/teacher/tasks',token=token,code=403)
    for token in (admin,a):
        request('GET','/student/tasks',token=token,code=403)
    h.check(True,'anonymous and wrong-role calls cannot publish or read task data')
    publish(a,102,code=404); publish(a,99999,code=404)
    publish(a,deadline=(datetime.now()-timedelta(seconds=2)).strftime('%Y-%m-%d %H:%M:%S'),code=400)
    publish(a,title='x'*81,code=400); publish(a,103,code=400)
    h.check(sql('SELECT COUNT(*) FROM screening_task;').stdout.strip()=='0','foreign, missing, expired, oversized and empty-class publications leave no task')
    first=publish(a)
    row=request('GET','/teacher/tasks',token=a)['records'][0]
    h.check(row['id']==first and row['totalCount']==3 and row['notStartedCount']==3,'publication snapshots all current class students including disabled memberships')
    h.check(row['completedCount']==0 and row['inProgressCount']==0,'historical scale records do not count toward new tasks')
    h.check(not any(k in row for k in ('answers','realName','aiSummary','riskLevel')),'teacher task response contains organization counts without student health content')
    h.check(request('GET','/teacher/tasks',token=b)['total']==0,'other teacher cannot query this class task')
    request('GET','/teacher/tasks?size=51',token=a,code=400);request('GET','/student/tasks?page=0',token=student,code=400)
    h.check(True,'task list pagination is bounded')
    mine=request('GET',f'/student/tasks/{first}',token=student)
    batch=mine['batchId']
    h.check(mine['submittedCount']==0 and batch!=LEGACY,'student receives server-assigned fresh batch')
    h.check(request('GET',f'/student/tasks/{first}',token=student)['batchId']==batch,'reopening task returns the same personal round')
    other_batch=request('GET',f'/student/tasks/{first}',token=other)['batchId']
    h.check(other_batch!=batch,'different students have different fixed personal batches')
    request('GET',f'/student/tasks/{first}',token=later,code=404);request('GET',f'/student/tasks/{first}',token=foreign,code=404)
    h.check(True,'unassigned and foreign students cannot access task detail by ID')
    request('POST','/consent/agree',token=student)
    before=sql('SELECT COUNT(*) FROM scale_record; SELECT COUNT(*) FROM assessment;').stdout
    submit(student,str(uuid.uuid4()),code=404);submit(student,other_batch,code=404);submit(student,LEGACY,code=404)
    request('GET',f'/scale/batch/{other_batch}',token=student,code=404)
    h.check(sql('SELECT COUNT(*) FROM scale_record; SELECT COUNT(*) FROM assessment;').stdout==before,'invented, foreign and legacy unassigned batch submissions create no records or reports')
    submit(other,other_batch,code=1001)
    h.check(True,'assigned task does not bypass informed consent')
    request('PUT','/admin/classes/101/students/12',{'expectedClassId':None},admin)
    request('PUT','/admin/classes/102/students/10',{'expectedClassId':101},admin)
    h.check(request('GET','/student/tasks',token=later)['total']==0,'joining a class after publication does not grant its older tasks')
    h.check(request('GET',f'/student/tasks/{first}',token=student)['batchId']==batch,'moving class preserves the published assignment and personal round')
    request('PUT',f'/student/tasks/{first}/intake',{'adultConfirmed':True,'shareSummary':False},student)
    partial=submit(student,batch)
    h.check(not partial['batchComplete'] and len(partial['sources'])==1,'first scale creates an explicitly incomplete report')
    row=request('GET','/teacher/tasks',token=a)['records'][0]
    h.check(row['totalCount']==3 and row['inProgressCount']==1 and row['notStartedCount']==2,'completion counts follow snapshot membership rather than current roster')
    submit(student,batch,code=400)
    h.check(True,'same scale cannot be repeated within its task')
    complete=submit(student,batch,'GAD7')
    h.check(complete['batchComplete'] and len(complete['sources'])==2,'only two current-task scales complete the task')
    h.check(request('GET',f'/student/tasks/{first}',token=student)['submittedCount']==2,'student sees completed status from persisted records')
    h.check(request('GET','/teacher/tasks',token=a)['records'][0]['completedCount']==1,'teacher completion count agrees with student task status')
    sql(f"UPDATE screening_task SET deadline=DATE_SUB(NOW(),INTERVAL 1 SECOND) WHERE id={first};")
    request('POST','/consent/agree',token=other)
    submit(other,other_batch,code=409)
    h.check(request('GET',f'/student/tasks/{first}',token=other)['closed'],'deadline prevents new submission while task remains readable')
    h.check(len(request('GET',f'/scale/batch/{batch}',token=student)['records'])==2,'finished records remain readable after deadline')
    h.check(request('GET','/assessment/900',token=student)['aiSummary']=='legacy-preserved','legacy reports remain readable without being reopened for screening')
    request('PUT','/admin/classes/101',{'className':'教师甲一班','teacherId':3},admin)
    h.check(request('GET','/teacher/tasks',token=a)['total']==0 and request('GET','/teacher/tasks',token=b)['total']==1,'class reassignment immediately transfers task organization access to current teacher')
    request('PUT','/admin/classes/101',{'className':'教师甲一班','teacherId':2},admin)
    before=sql('SELECT COUNT(*) FROM screening_task; SELECT COUNT(*) FROM screening_task_student;').stdout
    sql("CREATE TRIGGER fail_task_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='task rollback test';")
    try: publish(a,title='should rollback',code=500)
    finally: sql('DROP TRIGGER fail_task_audit;')
    h.check(sql('SELECT COUNT(*) FROM screening_task; SELECT COUNT(*) FROM screening_task_student;').stdout==before,'audit failure rolls back both task and roster snapshot')
    second=publish(a,title='并发完成验收')
    second_batch=request('GET',f'/student/tasks/{second}',token=other)['batchId']
    request('PUT',f'/student/tasks/{second}/intake',{'adultConfirmed':True,'shareSummary':False},other)
    with ThreadPoolExecutor(max_workers=2) as pool:
        results=list(pool.map(lambda kind:submit(other,second_batch,kind),('PHQ9','GAD7')))
    h.check(sorted(r['batchComplete'] for r in results)==[False,True],'parallel submissions serialize into one partial then one complete report')
    h.check(sql(f"SELECT COUNT(*) FROM scale_record WHERE user_id=11 AND batch_id='{second_batch}';").stdout.strip()=='2','parallel two-scale submission persists exactly one record of each type')
    third=publish(a,title='等待账号锁后截止验收')
    third_batch=request('GET',f'/student/tasks/{third}',token=other)['batchId']
    request('PUT',f'/student/tasks/{third}/intake',{'adultConfirmed':True,'shareSummary':False},other)
    with ThreadPoolExecutor(max_workers=2) as pool:
        blocker=pool.submit(sql,"START TRANSACTION; SELECT id FROM sys_user WHERE id=11 FOR UPDATE; SELECT GET_LOCK('task_deadline_marker',0); SELECT SLEEP(3); COMMIT; SELECT RELEASE_LOCK('task_deadline_marker');")
        for _ in range(30):
            if sql("SELECT IS_USED_LOCK('task_deadline_marker') IS NOT NULL;").stdout.strip()=='1': break
            time.sleep(.05)
        else: raise TimeoutError('task lock marker not acquired')
        waiting=pool.submit(submit,other,third_batch,'PHQ9',409)
        time.sleep(.3)
        sql(f"UPDATE screening_task SET deadline=DATE_SUB(NOW(),INTERVAL 1 SECOND) WHERE id={third};")
        blocker.result();waiting.result()
    h.check(sql(f"SELECT COUNT(*) FROM scale_record WHERE batch_id='{third_batch}';").stdout.strip()=='0','submission waiting on user lock rechecks deadline after lock acquisition')
    request('POST','/consent/withdraw',token=other)
    submit(other,second_batch,code=1001)
    h.check(True,'withdrawal still blocks screening even for existing assigned rounds')
    h.check(sql("SELECT COUNT(*) FROM audit_log WHERE action='发布筛查任务';").stdout.strip()=='3','successful publications are audited and rolled-back publication is absent')

v.verify=setup
v.verify_api=verify
if __name__=='__main__': v.main()
