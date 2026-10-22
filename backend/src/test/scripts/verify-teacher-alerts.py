"""T04 隔离验收：新建 target 数据目录，虚构学生、Mock 模型，不连接业务库。"""
from datetime import datetime
from pathlib import Path
from urllib.parse import urlencode
import importlib.util,json

spec=importlib.util.spec_from_file_location('report_verification',Path(__file__).with_name('verify-screening-report.py'))
r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r);v,h=r.v,r.h
h.RUN=h.ROOT/'backend/target/teacher-alerts-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13322,18087;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15179;v.ADMIN_PASSWORD='TeacherAlertsTest123!'
sql,request=v.sql,v.request
FIELDS=set('id userId realName studentNo classId className level taskId taskTitle ruleVersion evidenceStatus phq9Score phq9Severity phq9QuestionnaireVersion phq9SubmittedAt gad7Score gad7Severity gad7QuestionnaireVersion gad7SubmittedAt reviewCutoff phq9CutoffHit gad7CutoffHit safetyConcern reviewRequired evidenceCreatedAt reason status reviewRemark reviewerName createdAt reviewedAt reviewVersion reviewEvidenceChanged reviewSuggestion reviewUpdatedAt'.split())

def setup():
    h.db((h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8'))
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role in [(1,'admin','ADMIN'),(2,'teacher-a','COUNSELOR'),(3,'teacher-b','COUNSELOR'),(4,'teacher-empty','COUNSELOR')]+[(i,f'student-{i}','STUDENT') for i in range(10,16)]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','alert-{uid}');")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'预警依据验收班',2),(102,'接手教师班',3);"
        + ''.join(f'INSERT INTO class_student(student_id,class_id) VALUES({i},{102 if i==15 else 101});' for i in range(10,16)))

def page(token,**params):return request('GET','/risk/page?'+urlencode({'page':1,'size':50,**params}),token=token)
def evidence(token,rid,code=200):return request('GET',f'/risk/{rid}/evidence',token=token,code=code)
def review_body(version,remark):return {'expectedVersion':version,'reviewSuggestion':'CAMPUS_ASSESSMENT','reviewRemark':remark}
def risk_id(uid,bid,status='PENDING'):
    return int(sql(f"SELECT id FROM risk_record WHERE user_id={uid} AND batch_id='{bid}' AND status='{status}' ORDER BY id DESC LIMIT 1;").stdout.strip())

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);a=h.login('teacher-a',v.ADMIN_PASSWORD);b=h.login('teacher-b',v.ADMIN_PASSWORD);empty=h.login('teacher-empty',v.ADMIN_PASSWORD)
    students={i:h.login(f'student-{i}',v.ADMIN_PASSWORD) for i in range(10,16)}
    for token in students.values():request('POST','/consent/agree',token=token)
    task=r.new_task(a,'T04 预警依据与移班交接');other=r.new_task(a,'同学生的另一轮')
    foreign_task=request('POST','/teacher/tasks',{'classId':102,'title':'外班隔离来源','deadline':'2099-01-01 12:00:00'},b)
    bids={i:r.batch(students[i],task) for i in range(10,15)}
    for i in (10,11,13,14):r.intake(students[i],task)
    r.intake(students[12],task,impact='MODERATE',helpSeeking='YES',duration='OVER_THREE_MONTHS',narrative='PRIVATE-NARRATIVE')
    r.submit(students[10],bids[10],total=1,q9=1);old=risk_id(10,bids[10])
    before=evidence(a,old)
    h.check(before['evidenceStatus']=='AVAILABLE' and before['phq9Score']==1 and before['safetyConcern'] is True and before['phq9CutoffHit'] is False,'low-score safety is distinct from symptom cutoff')
    request('POST',f'/risk/{old}/review',review_body(before['reviewVersion'],'虚构核实记录'),a)
    r.submit(students[10],bids[10],'GAD7',total=12);new=risk_id(10,bids[10])
    reviewed=evidence(a,old);pending=evidence(a,new)
    h.check(old!=new and reviewed['status']=='REVIEWED' and reviewed['gad7Score'] is None,'later scale creates new pending item without filling reviewed old snapshot')
    h.check(pending['gad7Score']==12 and pending['phq9Score']==1 and pending['gad7CutoffHit'] is True,'new pending item contains both exact same-round sources')
    r.submit(students[11],bids[11],'GAD7',total=12);gad=risk_id(11,bids[11]);g=evidence(a,gad)
    h.check(g['phq9Score'] is None and g['safetyConcern'] is None and g['gad7CutoffHit'] is True,'GAD-only warning has no PHQ safety evidence rather than a negative safety claim')
    r.submit(students[12],bids[12]);r.submit(students[12],bids[12],'GAD7');private=risk_id(12,bids[12]);pv=evidence(a,private)
    h.check(pv['reviewRequired'] and pv['phq9Score']==0 and pv['gad7Score']==0 and not pv['phq9CutoffHit'] and not pv['gad7CutoffHit'],'private trigger retains generic review at low scores')
    h.check('影响' not in pv['reason'] and '求助' not in pv['reason'],'generic prompt does not reveal impact or help choice')
    r.submit(students[13],bids[13],total=12);updated=risk_id(13,bids[13])
    sql(f"UPDATE risk_record SET created_at='2026-10-17 08:00:00' WHERE id={updated};")
    r.submit(students[13],bids[13],'GAD7',total=14);u=evidence(a,updated)
    h.check(risk_id(13,bids[13])==updated and u['phq9Score']==12 and u['gad7Score']==14,'same pending item updates to the later report source pair')
    h.check(u['createdAt']=='2026-10-17 08:00:00' and u['evidenceCreatedAt'].startswith(datetime.now().strftime('%Y-%m-%d')),'first-trigger and basis-generation timestamps stay distinct')
    r.submit(students[14],bids[14],total=12);disabled=risk_id(14,bids[14]);sql('UPDATE sys_user SET enabled=0 WHERE id=14;')
    ob=r.batch(students[10],other);r.intake(students[10],other);r.submit(students[10],ob,total=20)
    fb=r.batch(students[15],foreign_task);r.intake(students[15],foreign_task);fr=r.submit(students[15],fb,total=20);foreign=risk_id(15,fb)
    foreign_source=int(sql(f"SELECT scale_record_id FROM assessment WHERE id={fr['id']};").stdout.strip())
    template=int(sql(f'SELECT assessment_id FROM risk_record WHERE id={updated};').stdout.strip())
    def clone(index,change_a='',change_r=''):
        ident=10000+index
        sql(f"INSERT INTO assessment(id,user_id,scale_record_id,other_scale_record_id,rule_version,focus_direction,safety_concern,review_required,created_at) SELECT {ident},user_id,scale_record_id,other_scale_record_id,rule_version,focus_direction,safety_concern,review_required,created_at FROM assessment WHERE id={template};"
            f"INSERT INTO risk_record(id,user_id,assessment_id,batch_id,task_id,rule_version,level,status) SELECT {ident},user_id,{ident},batch_id,task_id,rule_version,level,'PENDING' FROM risk_record WHERE id={updated};")
        if change_a:sql(f'UPDATE assessment SET {change_a} WHERE id={ident};')
        if change_r:sql(f'UPDATE risk_record SET {change_r} WHERE id={ident};')
        return ident
    unknown=clone(1,"rule_version='future-v2'","rule_version='future-v2'")
    invalid=[clone(2,f'scale_record_id={foreign_source}'),clone(3,f'other_scale_record_id={foreign_source}'),
             clone(4,'other_scale_record_id=scale_record_id'),clone(5,'scale_record_id=999999'),
             clone(6,"rule_version='different-version'"),clone(7,'',f'task_id={other}'),
             clone(8,'',f'assessment_id={fr["id"]}'),clone(9,'','assessment_id=999999')]
    legacy=9000
    sql(f"INSERT INTO risk_record(id,user_id,level,reason,status) VALUES({legacy},13,'RED','PRIVATE-LEGACY-REASON','PENDING');"
        "UPDATE risk_record SET reason='PRIVATE-RISK-REASON';"
        "UPDATE assessment SET risk_reason='PRIVATE-REPORT-REASON',ai_summary='PRIVATE-AI',ai_suggestion='PRIVATE-ADVICE',review_reasons='[\"HELP_REQUESTED\",\"FUNCTIONAL_IMPACT\"]',intake_snapshot='{\"helpSeeking\":\"YES\"}';"
        "INSERT INTO chat_message(user_id,role,content) VALUES(12,'USER','PRIVATE-CHAT');")
    snapshots=sql('SELECT * FROM assessment ORDER BY id;SELECT id,assessment_id,level,reason FROM risk_record ORDER BY id;').stdout
    for rid in invalid:
        bad=evidence(a,rid)
        h.check(bad['evidenceStatus']=='UNAVAILABLE' and all(bad[k] is None for k in ('phq9Score','gad7Score','safetyConcern','reviewCutoff','evidenceCreatedAt')),f'invalid source or version record {rid} exposes no detailed evidence')
    unknown_row=evidence(a,unknown);old_row=evidence(a,legacy)
    h.check(unknown_row['evidenceStatus']=='UNSUPPORTED_VERSION' and unknown_row['reviewCutoff'] is None,'unsupported version never borrows current threshold')
    h.check(old_row['evidenceStatus']=='LEGACY' and old_row['level']=='RED' and old_row['safetyConcern'] is None and old_row['reviewCutoff'] is None,'legacy level retained without reconstructed modern safety or parameters')
    listing=page(a);expected=int(sql("SELECT COUNT(*) FROM risk_record r JOIN class_student cs ON cs.student_id=r.user_id WHERE cs.class_id=101;").stdout.strip())
    h.check(listing['total']==expected and len(listing['records'])==expected,'scoped page count and rows agree')
    h.check(all(set(row)==FIELDS for row in listing['records']) and set(evidence(a,new))==FIELDS,'list and detail return exact safe allowlist without internal source metadata')
    h.check('PRIVATE-' not in json.dumps(listing) and 'HELP_REQUESTED' not in json.dumps(listing),'raw reason AI chat narrative and private review reasons do not leak')
    compatibility=request('GET','/risk/list',token=a)
    h.check(all(set(row)==FIELDS for row in compatibility) and 'PRIVATE-' not in json.dumps(compatibility),'legacy list route uses the same sanitized projection')
    h.check(disabled in {row['id'] for row in listing['records']},'disabled current student retains visible warning')
    first=page(a,size=10);second=page(a,page=2,size=10)
    h.check(len(first['records'])==10 and len(second['records'])==expected-10 and first['total']==second['total'],'real pagination has stable scoped totals and second page')
    h.check(page(a,status='REVIEWED')['total']==1 and all(row['status']=='PENDING' for row in page(a,status='PENDING')['records']),'review state filters preserve scope')
    h.check(all(row['taskId']==other for row in page(a,taskId=other)['records']),'task filter cannot mix another round')
    h.check(all(row['userId']==11 for row in page(a,keyword='alert-11')['records']),'student search returns only matching responsible student')
    for term in ('%','_','\\'):h.check(page(a,keyword=term)['total']==0,f'literal search escapes {term!r}')
    for params in ({'page':0},{'size':51},{'status':'UNKNOWN'},{'taskId':0},{'keyword':'a'*81}):request('GET','/risk/page?'+urlencode(params),token=a,code=400)
    h.check(True,'page search status and task bounds enforced')
    for token in (admin,students[10]):
        request('GET','/risk/page',token=token,code=403);evidence(token,new,403)
    request('GET','/risk/page',code=401);request('GET',f'/risk/{new}/evidence',code=401)
    h.check(True,'wrong roles and anonymous cannot read new list or detail')
    evidence(a,foreign,404);evidence(a,999999,404)
    h.check(True,'foreign and nonexistent warning details share not-found response')
    h.check(page(a,teacherId=3,userId=15)['total']==expected and page(empty)['total']==0,'forged identity ignored and teacher without students sees no warning')
    # 共享开／关及总同意不改变这一最小量表依据，不允许通过其他摘要字段透露私人理由。
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':True},students[12])
    granted=evidence(a,private);request('POST','/consent/withdraw',token=students[12]);withdrawn=evidence(a,private)
    h.check(granted==withdrawn and set(withdrawn)==FIELDS,'sharing and general consent never add private trigger fields to T04')
    request('PUT','/admin/classes/102/students/10',{'expectedClassId':101},admin)
    evidence(a,new,404);taken=evidence(b,new)
    h.check(taken['classId']==102 and taken['phq9Score']==1,'new responsible teacher receives pending warning and necessary prior source evidence')
    h.check(new not in {row['id'] for row in page(a)['records']} and new in {row['id'] for row in page(b)['records']},'transfer revokes old teacher warning list and grants new teacher')
    request('GET',f'/teacher/tasks/{task}/results',token=b,code=404)
    h.check(True,'warning handoff does not broaden T03 task-result permissions')
    request('POST',f'/risk/{new}/review',review_body(taken['reviewVersion'],'旧教师不得写入'),a,404)
    request('POST',f'/risk/{new}/review',review_body(taken['reviewVersion'],'接手教师虚构核实'),b)
    request('POST',f'/risk/{new}/review',review_body(taken['reviewVersion'],'重复覆盖'),b,409)
    h.check(evidence(b,new)['status']=='REVIEWED','existing review reauthorization and duplicate protection survive handoff')
    request('PUT','/admin/classes/101/students/10',{'expectedClassId':102},admin)
    request('PUT','/admin/classes/101',{'className':'预警依据验收班','teacherId':3},admin)
    evidence(a,gad,404);h.check(evidence(b,gad)['gad7Score']==12,'class reassignment changes subsequent detail scope')
    request('PUT','/admin/classes/101',{'className':'预警依据验收班','teacherId':2},admin)
    request('DELETE','/admin/classes/101/students/14',token=admin);evidence(a,disabled,404)
    h.check(disabled not in {row['id'] for row in page(a)['records']},'removed membership immediately hides warning list and detail')
    request('PUT','/admin/users/14/status',{'enabled':True},admin)
    request('PUT','/admin/classes/101/students/14',{'expectedClassId':None},admin)
    request('PUT','/admin/users/14/status',{'enabled':False},admin)
    h.check(sql('SELECT * FROM assessment ORDER BY id;SELECT id,assessment_id,level,reason FROM risk_record ORDER BY id;').stdout==snapshots,'reads and review workflow preserve historical conclusions raw reasons and source links')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'taskId':task,'reviewedSafety':old,'completeSafety':new,'gadOnly':gad,'privateTrigger':private,'normalComplete':updated,'legacy':legacy,'invalid':invalid[0],'teacher':'teacher-a','password':v.ADMIN_PASSWORD},ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
