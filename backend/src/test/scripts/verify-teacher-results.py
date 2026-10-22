"""T03 隔离验收；只操作新建 target 数据目录，虚构数据和 Mock 模型。"""
from datetime import datetime,timedelta
from pathlib import Path
from urllib.parse import urlencode
import importlib.util,json

spec=importlib.util.spec_from_file_location('report_verification',Path(__file__).with_name('verify-screening-report.py'))
r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r);v,h=r.v,r.h
h.RUN=h.ROOT/'backend/target/teacher-results-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13321,18086;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15178;v.ADMIN_PASSWORD='TeacherResultsTest123!'
sql,request=v.sql,v.request
FIELDS=set('studentId realName studentNo enabled classId className completionStatus phq9Score phq9Severity phq9SubmittedAt gad7Score gad7Severity gad7SubmittedAt completedAt focusDirection safetyConcern reviewRequired ruleVersion summaryShared duration impact'.split())

def setup():
    h.db((h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8'))
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    people=[(1,'admin','ADMIN'),(2,'teacher-a','COUNSELOR'),(3,'teacher-b','COUNSELOR')]
    people += [(i,f'student-{i}','STUDENT') for i in range(10,24)]
    for uid,name,role in people:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','t03-{uid}');")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'本次摘要验收班',2),(102,'其他教师班',3),(103,'同教师另一班',2);"
        + ''.join(f'INSERT INTO class_student(student_id,class_id) VALUES({i},101);' for i in range(10,24)))

def results(token,task,**params):
    return request('GET',f'/teacher/tasks/{task}/results?'+urlencode({'page':1,'size':50,**params}),token=token)

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);teacher=h.login('teacher-a',v.ADMIN_PASSWORD);foreign=h.login('teacher-b',v.ADMIN_PASSWORD)
    students={i:h.login(f'student-{i}',v.ADMIN_PASSWORD) for i in range(10,24)}
    for token in students.values():request('POST','/consent/agree',token=token)
    task=r.new_task(teacher,'T03 本次筛查摘要验收');other=r.new_task(teacher,'另一轮结果不应串入')
    bids={i:r.batch(token,task) for i,token in students.items()}
    r.intake(students[11],task);r.submit(students[11],bids[11],total=1,q9=1)
    r.intake(students[13],task,shareSummary=True,duration='DECLINED',impact='DECLINED',narrative='PRIVATE-NARRATIVE',helpSeeking='YES')
    r.submit(students[13],bids[13],total=12);r.submit(students[13],bids[13],'GAD7')
    r.intake(students[15],task,shareSummary=True);r.submit(students[15],bids[15],'GAD7',total=10)
    r.intake(students[16],task,duration='OVER_THREE_MONTHS',impact='MODERATE',helpSeeking='YES')
    r.submit(students[16],bids[16]);r.submit(students[16],bids[16],'GAD7')
    # 同一学生另一任务的安全／高分报告不能进入当前未开始任务。
    ob=r.batch(students[10],other);r.intake(students[10],other);r.submit(students[10],ob,total=20,q9=1)
    # 旧报告保留；已知旧 Q9 阳性也不按新版本回算。
    sql(f"INSERT INTO scale_record(id,user_id,batch_id,scale_type,answers,total_score,severity) VALUES(900,17,'{bids[17]}','PHQ9','[0,0,0,0,0,0,0,0,1]',1,'NONE');"
        "INSERT INTO assessment(id,user_id,scale_record_id,risk_level,ai_summary) VALUES(900,17,900,'GREEN','PRIVATE-AI');")
    # 完整来源优先；晚插入单份报告或错轮来源都不可覆盖。
    for uid,base in [(18,910),(21,920),(22,930)]:
        sql(f"INSERT INTO scale_record(id,user_id,batch_id,scale_type,answers,total_score,severity) VALUES({base},{uid},'{bids[uid]}','PHQ9','[]',0,'NONE'),({base+1},{uid},'{bids[uid]}','GAD7','[]',0,'NONE');")
    sql("INSERT INTO assessment(id,user_id,scale_record_id,other_scale_record_id,rule_version,focus_direction,safety_concern,review_required) VALUES(910,18,910,911,'fixture-full','BELOW_CUTOFFS',0,0),"
        "(911,18,910,NULL,'fixture-later-single','INCOMPLETE',1,1),(920,21,920,NULL,'fixture-single','INCOMPLETE',1,1),(930,22,930,911,'fixture-wrong-round','BOTH',1,1);"
        "UPDATE assessment SET ai_summary='PRIVATE-AI',ai_suggestion='PRIVATE-ADVICE',risk_reason='PRIVATE-REASON',review_reasons='[\"HELP_REQUESTED\"]',intake_snapshot='{\"helpSeeking\":\"YES\"}';"
        "INSERT INTO chat_message(user_id,role,content) VALUES(13,'USER','PRIVATE-CHAT');")
    preserved=sql('SELECT * FROM assessment ORDER BY id;').stdout
    sql("UPDATE class_student SET class_id=102 WHERE student_id=12;UPDATE class_student SET class_id=103 WHERE student_id=15;"
        "UPDATE sys_user SET enabled=0 WHERE id=14;DELETE FROM class_student WHERE student_id=19;UPDATE sys_user SET role='COUNSELOR' WHERE id=20;")
    path=f'/teacher/tasks/{task}/results'
    request('GET',path,code=401);h.check(True,'anonymous result request rejected')
    for token in (admin,students[10]):request('GET',path,token=token,code=403)
    h.check(True,'administrator and student cannot read teacher summary')
    for tid in (task,999999):request('GET',f'/teacher/tasks/{tid}/results',token=foreign,code=404)
    h.check(True,'foreign and missing tasks use identical not-found boundary')
    for query in ('page=0','size=51','size=0','keyword='+'a'*81):request('GET',path+'?'+query,token=teacher,code=400)
    h.check(True,'page size and search bounds enforced by real endpoint')
    data=results(teacher,task);rows={x['studentId']:x for x in data['records']}
    h.check(data['total']==11 and set(rows)==set(range(10,24))-{12,19,20},'SQL page total and rows intersect published snapshot with current student responsibility')
    h.check(rows[15]['classId']==103,'student moved to same teacher other class remains visible with current class')
    h.check(rows[14]['enabled'] is False,'disabled student membership remains visible')
    h.check(all(set(x)==FIELDS for x in rows.values()),'response uses exact minimal field allowlist, no report ids answers narrative help AI or chat')
    h.check('PRIVATE-' not in json.dumps(data) and 'HELP_REQUESTED' not in json.dumps(data),'private report and communication markers absent from response')
    empty=rows[10];partial=rows[11];complete=rows[13]
    h.check(empty['completionStatus']=='NOT_STARTED' and empty['phq9Score'] is None and empty['safetyConcern'] is None,'another task high score and safety cannot fill this unstarted task')
    h.check(partial['completionStatus']=='IN_PROGRESS' and partial['gad7Score'] is None and partial['completedAt'] is None,'single scale remains partial with explicit null missing fields')
    h.check(partial['focusDirection']=='INCOMPLETE' and partial['safetyConcern'] is True,'partial PHQ9 safety available without waiting for GAD7')
    h.check(complete['completionStatus']=='COMPLETED' and complete['phq9Score']==12 and complete['gad7Score']==0 and complete['focusDirection']=='DEPRESSION','two scores remain separate and full focus comes from matching report')
    h.check(complete['completedAt']==max(complete['phq9SubmittedAt'],complete['gad7SubmittedAt']),'completion time equals later of this round two submissions')
    h.check(complete['summaryShared'] and complete['duration']=='DECLINED' and complete['impact']=='DECLINED','explicitly shared refusal remains unknown rather than no impact')
    h.check(rows[15]['duration']=='NOT_PROVIDED' and rows[15]['impact']=='NOT_PROVIDED','shared omitted values remain not provided')
    h.check(not rows[16]['summaryShared'] and rows[16]['duration'] is None and rows[16]['impact'] is None,'default off masks stored positive duration and impact in SQL projection')
    h.check(rows[16]['reviewRequired'] is True and rows[16]['phq9Score']==0,'generic review signal does not disclose underlying help or impact reason')
    h.check(rows[17]['ruleVersion'] is None and rows[17]['safetyConcern'] is None and rows[17]['phq9Score']==1,'legacy score retained without inventing modern safety metadata')
    h.check(rows[18]['ruleVersion']=='fixture-full' and rows[18]['safetyConcern'] is False,'later partial report cannot replace matching complete report')
    h.check(all(rows[i]['ruleVersion'] is None and rows[i]['focusDirection'] is None and rows[i]['safetyConcern'] is None for i in (21,22)),'missing complete or wrong-round report metadata fails closed')
    first=results(teacher,task,size=10);last=results(teacher,task,page=2,size=10)
    h.check(first['total']==11 and len(first['records'])==10 and len(last['records'])==1,'pagination count agrees with authorized records across pages')
    h.check(results(teacher,task,keyword='t03-13')['total']==1,'student number search restricted inside current task')
    for term in ('%','_','\\'):h.check(results(teacher,task,keyword=term)['total']==0,f'search treats {term!r} literally rather than wildcard')
    h.check(results(teacher,task,teacherId=3,userId=12,batchId='forged')['total']==11,'forged identity and batch filters cannot expand or replace server context')
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':False},students[13])
    revoked={x['studentId']:x for x in results(teacher,task)['records']}[13]
    h.check(not revoked['summaryShared'] and revoked['duration'] is None and revoked['impact'] is None,'task sharing withdrawal masks next query even for completed task')
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':True},students[13]);request('POST','/consent/withdraw',token=students[13])
    h.check(not {x['studentId']:x for x in results(teacher,task)['records']}[13]['summaryShared'],'general consent withdrawal closes teacher summary')
    request('POST','/consent/agree',token=students[13])
    h.check(not {x['studentId']:x for x in results(teacher,task)['records']}[13]['summaryShared'],'renewal does not silently restore task sharing')
    # 模拟遗留错误共享位，仍须受最新同意与当前版本约束。
    sql(f"UPDATE screening_intake SET share_summary=1 WHERE batch_id='{bids[13]}';INSERT INTO consent_record(user_id,version,agreed) VALUES(13,'1.0',1);")
    h.check(not {x['studentId']:x for x in results(teacher,task)['records']}[13]['summaryShared'],'stale sharing bit cannot bypass latest consent version')
    request('POST','/consent/agree',token=students[13]);sql("INSERT INTO consent_record(user_id,version,agreed) VALUES(13,'2.0',0);")
    h.check(not {x['studentId']:x for x in results(teacher,task)['records']}[13]['summaryShared'],'latest refusal wins even if old agreement and sharing bit exist')
    request('POST','/consent/agree',token=students[13]);request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':True},students[13])
    sql('UPDATE class_student SET class_id=102 WHERE student_id=13;')
    h.check(results(teacher,task,keyword='t03-13')['total']==0,'transfer commit removes identity and health data from next old teacher query')
    request('GET',path,token=foreign,code=404);h.check(True,'new student teacher cannot read task outside their task class')
    sql('UPDATE class_student SET class_id=101 WHERE student_id=13;UPDATE school_class SET teacher_id=3 WHERE id=101;')
    request('GET',path,token=teacher,code=404)
    h.check(results(foreign,task)['total']==11 and 15 not in {x['studentId'] for x in results(foreign,task)['records']},'task reassignment removes old owner and intersects new owner current students')
    sql('UPDATE school_class SET teacher_id=2 WHERE id=101;')
    h.check(sql('SELECT * FROM assessment ORDER BY id;').stdout==preserved,'summary reads and permission changes never rewrite historical reports')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'taskId':task,'teacher':'teacher-a','student':'student-13','password':v.ADMIN_PASSWORD},ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
