"""初筛及报告验收：新建 target 测试库，虚构数据、Mock 模型，不读 .env 或操作业务库。"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime,timedelta
from pathlib import Path
import importlib.util,json

spec=importlib.util.spec_from_file_location('class_verification',Path(__file__).with_name('verify-class-management.py'))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v);h=v.h
h.RUN=h.ROOT/'backend/target/screening-report-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13320,18085;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15177;v.ADMIN_PASSWORD='ScreeningReportTest123!'
sql,request=v.sql,v.request
LEGACY='123e4567-e89b-42d3-a456-426614174000'

def setup():
    schema=(h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8')
    start=schema.index('CREATE TABLE IF NOT EXISTS screening_intake');end=schema.index('-- 知情同意记录',start)
    old=schema[:start]+schema[end:]
    added=['questionnaire_version','rule_version','focus_direction','safety_concern','review_required','review_reasons','intake_snapshot']
    old='\n'.join(line for line in old.splitlines() if not any(line.strip().startswith(k+' ') for k in added))
    # batch_id 已存在于量表，只删除新风险记录字段。
    risk_start=old.index('CREATE TABLE IF NOT EXISTS risk_record');risk_end=old.index('-- 可配置项',risk_start)
    # 旧库还没有引用 task_id 的四列索引，还原为 20261029 之前的单列 idx_risk_user。
    risk=old[risk_start:risk_end].replace('    batch_id VARCHAR(36),\n','').replace('    task_id BIGINT,\n','').replace('    KEY idx_risk_user_task_batch_status (user_id, task_id, batch_id, status)\n','    KEY idx_risk_user (user_id)\n')
    old=old[:risk_start]+risk+old[risk_end:];h.db(old)
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role in [(1,'admin','ADMIN'),(2,'teacher-a','COUNSELOR'),(3,'teacher-b','COUNSELOR'),(10,'student-a','STUDENT'),(11,'student-b','STUDENT'),(12,'student-foreign','STUDENT')]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','report-{uid}');")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'报告验收班',2),(102,'其他班',3);"
        "INSERT INTO class_student(student_id,class_id) VALUES(10,101),(11,101),(12,102);"
        "INSERT INTO screening_task(id,class_id,publisher_id,title,deadline) VALUES(730,101,2,'升级前开始的任务',DATE_ADD(NOW(),INTERVAL 1 DAY));"
        f"INSERT INTO screening_task_student(task_id,student_id,batch_id) VALUES(730,10,'{LEGACY}');"
        f"INSERT INTO scale_record(id,user_id,batch_id,scale_type,answers,total_score,severity) VALUES(900,10,'{LEGACY}','PHQ9','[0,0,0,0,0,0,0,0,1]',1,'NONE');"
        "INSERT INTO assessment(id,user_id,scale_record_id,risk_reason,ai_summary,ai_suggestion,risk_level) VALUES(900,10,900,'legacy-rule-preserved','legacy-summary-preserved','legacy-advice-preserved','GREEN');"
        "INSERT INTO consent_record(user_id,version,agreed,agreed_at) VALUES(10,'1.0',1,NOW());"
        "INSERT INTO config_item(config_key,config_value) VALUES('phq9.yellow','27'),('gad7.yellow','21'),('crisis.q9','3');")
    snapshot=sql('SELECT id,user_id,scale_record_id,risk_reason,ai_summary,ai_suggestion,risk_level FROM assessment;').stdout
    migration=(h.ROOT/'backend/src/main/resources/db/migrations/20261016_screening_report.sql').read_text(encoding='utf-8')
    h.db(migration);h.db(migration)
    h.check(sql('SELECT id,user_id,scale_record_id,risk_reason,ai_summary,ai_suggestion,risk_level FROM assessment;').stdout==snapshot,'repeatable migration preserves all legacy conclusions and text')
    h.check(sql('SELECT rule_version IS NULL AND safety_concern IS NULL FROM assessment WHERE id=900;').stdout.strip()=='1','migration does not invent new rule or safety metadata for old report')
    h.db(schema.replace('student_mental','report_fresh'))
    shape="SELECT table_name,column_name,column_type,is_nullable,column_key FROM information_schema.columns WHERE table_schema='%s' AND table_name IN ('screening_intake','assessment','scale_record','risk_record') ORDER BY table_name,column_name;"
    h.check(h.db(shape%'student_mental').stdout==h.db(shape%'report_fresh').stdout,'fresh and migrated reporting column definitions agree')

def new_task(teacher,title='初筛验收'):
    return request('POST','/teacher/tasks',{'classId':101,'title':title,'deadline':(datetime.now()+timedelta(days=1)).strftime('%Y-%m-%d %H:%M:%S')},teacher)
def batch(student,task):return request('GET',f'/student/tasks/{task}',token=student)['batchId']
def intake(student,task,code=200,**overrides):
    body={'adultConfirmed':True,'shareSummary':False};body.update(overrides)
    return request('PUT',f'/student/tasks/{task}/intake',body,student,code)
def answers(kind,total,q9=0):
    result=[0]*(9 if kind=='PHQ9' else 7)
    if kind=='PHQ9':result[8]=q9
    remaining=total-q9
    for i in range(8 if kind=='PHQ9' else 7):result[i]=min(3,remaining);remaining-=result[i]
    assert remaining==0;return result
def submit(student,bid,kind='PHQ9',total=0,q9=0,code=200):
    return request('POST','/scale/submit',{'batchId':bid,'scaleType':kind,'answers':answers(kind,total,q9)},student,code)

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);teacher=h.login('teacher-a',v.ADMIN_PASSWORD);foreign_teacher=h.login('teacher-b',v.ADMIN_PASSWORD)
    student=h.login('student-a',v.ADMIN_PASSWORD);other=h.login('student-b',v.ADMIN_PASSWORD);foreign=h.login('student-foreign',v.ADMIN_PASSWORD)
    h.check(not request('GET','/consent/latest',token=student)['agreed'],'old 1.0 agreement cannot authorize updated collection')
    submit(student,LEGACY,'GAD7',code=1001)
    request('POST','/consent/agree',token=student);request('POST','/consent/agree',token=other);request('POST','/consent/agree',token=foreign)
    h.check(request('GET','/consent/latest',token=student)['version']=='2.0','renewal records the current consent version')
    t=new_task(teacher);bid=batch(student,t)
    for token in (admin,teacher):
        request('GET',f'/student/tasks/{t}/intake',token=token,code=403);intake(token,t,403)
    request('GET',f'/student/tasks/{t}/intake',token=foreign,code=404);intake(foreign,t,404)
    h.check(True,'wrong-role and unassigned students cannot read or write intake')
    request('GET',f'/student/tasks/{t}/intake',code=401)
    h.check(True,'anonymous intake access is rejected')
    submit(student,bid,code=400)
    h.check(sql(f"SELECT COUNT(*) FROM scale_record WHERE batch_id='{bid}';").stdout.strip()=='0','intake and adult declaration cannot be bypassed with direct scale API')
    intake(student,t,400,adultConfirmed=False);intake(student,t,400,impact='invented');intake(student,t,400,narrative='x'*501)
    h.check(sql('SELECT COUNT(*) FROM screening_intake;').stdout.strip()=='0','invalid adult declaration, enum and narrative size persist no intake')
    saved=intake(student,t,narrative='private-narrative-fixture',impact='DECLINED',helpSeeking='DECLINED',userId=12,taskId=999)
    h.check(saved['duration']=='NOT_PROVIDED' and saved['impact']=='DECLINED' and saved['helpSeeking']=='DECLINED','omitted and declined context stays explicit unknown')
    h.check(saved['shareSummary'] is False,'task summary sharing defaults to explicit off')
    stored=sql(f"SELECT user_id,task_id,narrative FROM screening_intake WHERE batch_id='{bid}';").stdout
    h.check(stored.startswith(f'10\t{t}\tv1:') and 'private-narrative-fixture' not in stored,'owner is server-bound and narrative is encrypted at rest')
    h.check(request('GET',f'/student/tasks/{t}/intake',token=student)['narrative']=='private-narrative-fixture','only own intake view restores narrative')
    cleared=intake(student,t,narrative='');h.check(cleared['narrative']=='' and sql(f"SELECT narrative IS NULL FROM screening_intake WHERE batch_id='{bid}';").stdout.strip()=='1','clearing optional narrative removes ciphertext before first scale')
    partial=submit(student,bid)
    h.check(partial['focusDirection']=='INCOMPLETE' and not partial['batchComplete'] and not partial['reviewRequired'],'one completed scale does not output whole-round category')
    h.check(partial['intakeSnapshot']['impact']=='NOT_PROVIDED' and partial['riskLevel'] is None,'unknown context is snapshotted and new report has no legacy color')
    intake(student,t,409,impact='SEVERE')
    h.check(True,'context cannot change after first scale has been submitted')
    complete=submit(student,bid,'GAD7')
    h.check(complete['focusDirection']=='BELOW_CUTOFFS' and complete['batchComplete'],'two low scores give below-cutoff direction without a health diagnosis')
    h.check(complete['ruleVersion']=='screening-demo-20261016-v1' and all(r['questionnaireVersion'] for r in complete['sources']),'new report and source records retain their rule and questionnaire versions')
    request('PUT',f'/student/tasks/{t}/sharing',{'shareSummary':True},student)
    request('PUT',f'/student/tasks/{t}/sharing',{'shareSummary':False},student)
    h.check(not request('GET',f'/student/tasks/{t}/intake',token=student)['shareSummary'],'sharing may be revoked without rewriting scoring context')
    for phq,gad,direction in [(12,7,'DEPRESSION'),(6,13,'ANXIETY'),(11,12,'BOTH')]:
        case=new_task(teacher,f'关注方向 {direction}');cb=batch(student,case);intake(student,case)
        submit(student,cb,total=phq);report=submit(student,cb,'GAD7',gad)
        h.check(report['focusDirection']==direction and report['reviewRequired'] and not report['safetyConcern'],f'{direction}: scores independently trigger ordinary review despite conflicting legacy database cutoffs')
    case=new_task(teacher,'安全关注独立验收');cb=batch(student,case);intake(student,case)
    safety=submit(student,cb,total=1,q9=1)
    h.check(safety['safetyConcern'] and safety['reviewRequired'] and safety['focusDirection']=='INCOMPLETE','Q9=1 triggers independent safety assessment before second scale')
    h.check('自伤' in safety['aiSummary'] and '及时' in safety['riskReason'],'fixed safety explanation is not replaced by low-total model output')
    first_id=safety['id'];submit(student,cb,'GAD7')
    h.check(sql(f"SELECT COUNT(*) FROM risk_record WHERE user_id=10 AND batch_id='{cb}' AND status='PENDING';").stdout.strip()=='1','same-round pending review is merged')
    h.check(int(sql(f"SELECT assessment_id FROM risk_record WHERE batch_id='{cb}';").stdout.strip())>first_id,'pending record basis refreshes even if safety priority is unchanged')
    case2=new_task(teacher,'第二任务同级线索');cb2=batch(student,case2);intake(student,case2);submit(student,cb2,total=1,q9=1)
    h.check(sql(f"SELECT COUNT(*) FROM risk_record WHERE batch_id IN ('{cb}','{cb2}');").stdout.strip()=='2','new task safety signal cannot be swallowed by previous task pending record')
    for fields in ({'impact':'MODERATE'},{'helpSeeking':'YES'}):
        case=new_task(teacher,'低分补充信息复核');cb3=batch(student,case);intake(student,case,**fields)
        r=submit(student,cb3);h.check(r['reviewRequired'] and not r['safetyConcern'],'marked impact or explicit help request triggers review without changing low scores')
    teacher_rows=request('GET','/risk/list',token=teacher)
    teacher_text=json.dumps(teacher_rows,ensure_ascii=False)
    h.check(all(term not in teacher_text for term in ('private-narrative-fixture','narrative','intakeSnapshot','FUNCTIONAL_IMPACT','HELP_REQUESTED')),'teacher pending list exposes neither narrative nor unshared contextual selections')
    h.check(request('GET','/risk/list',token=foreign_teacher)==[],'new review records retain current teacher data scope')
    request('GET',f"/assessment/{complete['id']}",token=teacher,code=403);request('GET',f"/assessment/{complete['id']}",token=other,code=404)
    h.check(True,'new full report remains student-only and owner-only')
    old=request('GET','/assessment/900',token=student)
    h.check(old['ruleVersion'] is None and old['riskLevel']=='GREEN' and old['aiSummary']=='legacy-summary-preserved','old report text and grade remain unchanged after new submissions')
    intake(student,730,impact='DECLINED');upgraded=submit(student,LEGACY,'GAD7')
    h.check(upgraded['safetyConcern'] and upgraded['ruleVersion'] and request('GET','/assessment/900',token=student)==old,'partly completed legacy round may produce a clearly versioned new report without changing the earlier report')
    overview=request('GET','/dashboard/overview',token=teacher)
    h.check(sum(r['value'] for r in overview['riskDistribution'])==1,'legacy color distribution excludes all new rule reports')
    request('PUT',f'/student/tasks/{t}/sharing',{'shareSummary':True},student)
    request('POST','/consent/withdraw',token=student)
    h.check(sql('SELECT COUNT(*) FROM screening_intake WHERE user_id=10 AND share_summary=1;').stdout.strip()=='0','general consent withdrawal revokes all task sharing')
    request('POST','/consent/agree',token=student)
    h.check(not request('GET',f'/student/tasks/{t}/intake',token=student)['shareSummary'],'renewed consent does not restore old sharing')
    expiry=new_task(teacher,'截止后撤回共享');eb=batch(student,expiry);intake(student,expiry,shareSummary=True)
    sql(f'UPDATE screening_task SET deadline=DATE_SUB(NOW(),INTERVAL 1 SECOND) WHERE id={expiry};')
    request('PUT',f'/student/tasks/{expiry}/sharing',{'shareSummary':False},student)
    h.check(not request('GET',f'/student/tasks/{expiry}/intake',token=student)['shareSummary'],'task deadline cannot prevent revocation of sharing')
    rollback=new_task(teacher,'事务回滚');rb=batch(student,rollback);intake(student,rollback)
    sql("CREATE TRIGGER fail_report_review BEFORE INSERT ON risk_record FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='report rollback test';")
    try:submit(student,rb,total=1,q9=1,code=500)
    finally:sql('DROP TRIGGER fail_report_review;')
    h.check(sql(f"SELECT COUNT(*) FROM scale_record WHERE batch_id='{rb}';").stdout.strip()=='0','review write failure rolls back both scale and report transaction')
    concurrent=new_task(teacher,'双量表并发');bc=batch(other,concurrent);intake(other,concurrent)
    with ThreadPoolExecutor(max_workers=2) as pool:results=list(pool.map(lambda kind:submit(other,bc,kind,total=10),('PHQ9','GAD7')))
    h.check(sorted(r['batchComplete'] for r in results)==[False,True],'concurrent submissions preserve first-partial then complete snapshot ordering')
    h.check(sql(f"SELECT COUNT(*) FROM risk_record WHERE batch_id='{bc}' AND status='PENDING';").stdout.strip()=='1','concurrent scales create one pending item for the round')
    ui=new_task(teacher,'页面验收：补充信息与双份报告')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'taskId':ui,'student':'student-a'},ensure_ascii=False),encoding='utf-8')
    h.check('private-narrative-fixture' not in sql('SELECT detail FROM audit_log;').stdout,'audit logs do not copy free-text intake')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
