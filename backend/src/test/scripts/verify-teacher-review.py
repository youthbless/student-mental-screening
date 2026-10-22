"""T05 隔离迁移、真实接口与并发验收；仅写入新建 target 测试库。"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from pathlib import Path
import importlib.util,json,subprocess

spec=importlib.util.spec_from_file_location('report_verification',Path(__file__).with_name('verify-screening-report.py'))
r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r);v,h=r.v,r.h
h.RUN=h.ROOT/'backend/target/teacher-review-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13323,18088;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15180;v.ADMIN_PASSWORD='TeacherReviewTest123!'
sql,request=v.sql,v.request
FIELDS=set('id userId realName studentNo classId className level taskId taskTitle ruleVersion evidenceStatus phq9Score phq9Severity phq9QuestionnaireVersion phq9SubmittedAt gad7Score gad7Severity gad7QuestionnaireVersion gad7SubmittedAt reviewCutoff phq9CutoffHit gad7CutoffHit safetyConcern reviewRequired evidenceCreatedAt reason status reviewRemark reviewerName createdAt reviewedAt reviewSuggestion reviewVersion reviewEvidenceChanged reviewUpdatedAt'.split())
OLD='id,user_id,assessment_id,batch_id,task_id,rule_version,level,reason,status,reviewer_id,review_remark,reviewed_at,created_at'

def setup():
    schema=(h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8')
    added=('review_suggestion','review_version','review_basis_version','review_updated_at')
    old='\n'.join(line for line in schema.splitlines() if not any(line.strip().startswith(k+' ') for k in added))
    h.db(old)
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role in [(1,'admin','ADMIN'),(2,'teacher-a','COUNSELOR'),(3,'teacher-b','COUNSELOR')]+[(i,f'student-{i}','STUDENT') for i in range(10,20)]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','review-{uid}');")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'复核建议验收班',2),(102,'接手教师班',3);"
        +''.join(f'INSERT INTO class_student(student_id,class_id) VALUES({i},{102 if i==15 else 101});' for i in range(10,20))
        +"INSERT INTO risk_record(id,user_id,level,reason,status,reviewer_id,review_remark,reviewed_at) VALUES(900,14,'RED','PRIVATE-LEGACY','REVIEWED',2,'旧版核实说明','2026-10-18 09:00:00'),(901,14,'YELLOW','PRIVATE-LEGACY','PENDING',NULL,NULL,NULL);")
    before=sql(f'SELECT {OLD} FROM risk_record ORDER BY id;').stdout
    h.db((h.ROOT/'backend/src/main/resources/db/migrations/20261022_teacher_review.sql').read_text(encoding='utf-8'))
    h.check(before==sql(f'SELECT {OLD} FROM risk_record ORDER BY id;').stdout,'migration preserves all historical risk fields and completed review')
    h.check(sql('SELECT COUNT(*) FROM risk_record WHERE review_suggestion IS NULL AND review_version=0 AND review_basis_version IS NULL AND review_updated_at IS NULL;').stdout.strip()=='2','migration never invents suggestion evidence or timestamps')
    h.db(schema.replace('student_mental','review_fresh'))
    shape="SELECT column_name,column_type,is_nullable,column_default FROM information_schema.columns WHERE table_schema='%s' AND table_name='risk_record' ORDER BY column_name;"
    h.check(h.db(shape%'student_mental').stdout==h.db(shape%'review_fresh').stdout,'fresh and migrated review schema definitions agree')

def evidence(token,rid,code=200):return request('GET',f'/risk/{rid}/evidence',token=token,code=code)
def body(version=0,suggestion='NEEDS_VERIFICATION',remark='PRIVATE-NOTE 尚待联系核实'):
    return {'expectedVersion':version,'reviewSuggestion':suggestion,'reviewRemark':remark}
def save(token,rid,data,code=200):return request('POST',f'/risk/{rid}/review',data,token,code)
def row(rid):return sql(f'SELECT status,review_version,review_basis_version,review_suggestion,review_remark,reviewer_id,review_updated_at,reviewed_at FROM risk_record WHERE id={rid};').stdout
def audits():return int(sql("SELECT COUNT(*) FROM audit_log WHERE action IN ('风险审核','保存待核实记录');").stdout.strip())

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);a=h.login('teacher-a',v.ADMIN_PASSWORD);b=h.login('teacher-b',v.ADMIN_PASSWORD)
    students={i:h.login(f'student-{i}',v.ADMIN_PASSWORD) for i in range(10,20)}
    for token in students.values():request('POST','/consent/agree',token=token)
    task=r.new_task(a,'T05 复核与处理建议')
    bids={i:r.batch(students[i],task) for i in range(10,20) if i!=15}
    for i in bids:r.intake(students[i],task,narrative='PRIVATE-NARRATIVE')
    risks={}
    for i in bids:
        r.submit(students[i],bids[i],total=1 if i==10 else 12,q9=1 if i==10 else 0)
        risks[i]=int(sql(f"SELECT id FROM risk_record WHERE batch_id='{bids[i]}';").stdout.strip())
    foreign_task=request('POST','/teacher/tasks',{'classId':102,'title':'外班复核','deadline':'2099-01-01 12:00:00'},b)
    fb=r.batch(students[15],foreign_task);r.intake(students[15],foreign_task);r.submit(students[15],fb,total=12)
    foreign=int(sql(f"SELECT id FROM risk_record WHERE batch_id='{fb}';").stdout.strip())
    basis=sql('SELECT id,assessment_id,level,reason FROM risk_record ORDER BY id;SELECT * FROM assessment ORDER BY id;').stdout
    x=risks[10];start=evidence(a,x)
    h.check(start['reviewVersion']==0 and start['safetyConcern'] is True and start['phq9CutoffHit'] is False,'new pending safety warning starts at version zero without conflating score and safety')
    save(a,x,body())
    saved=evidence(a,x)
    h.check(saved['status']=='PENDING' and saved['reviewVersion']==1 and saved['reviewSuggestion']=='NEEDS_VERIFICATION','needs-verification persists latest note while remaining pending')
    h.check(saved['reviewedAt'] is None and saved['reviewUpdatedAt'] and saved['reviewerName'] and not saved['reviewEvidenceChanged'],'pending record has recorder and save time without completed-review timestamp')
    h.check(saved['safetyConcern'] and saved['level']=='SAFETY','saving a pending note cannot clear the safety flag')
    save(a,x,body(1,remark='PRIVATE-NOTE 第二次待核实说明'))
    h.check(evidence(a,x)['reviewRemark']=='PRIVATE-NOTE 第二次待核实说明' and evidence(a,x)['reviewVersion']==2,'pending record is editable with current version')
    before=row(x);n=audits();save(a,x,body(1),409)
    h.check(row(x)==before and audits()==n,'stale pending-note write cannot overwrite latest note or add audit')
    for uid,suggestion in [(11,'CAMPUS_ASSESSMENT'),(12,'MEDICAL_ASSESSMENT'),(13,'SUPPORT_PROVIDED')]:
        rid=risks[uid];save(a,rid,body(0,suggestion,'PRIVATE-NOTE 人工核实并记录建议'))
        done=evidence(a,rid)
        h.check(done['status']=='REVIEWED' and done['reviewSuggestion']==suggestion and done['reviewedAt'] and done['reviewVersion']==1,f'{suggestion} completes once with explicit suggestion and time')
        before=row(rid);n=audits();save(a,rid,body(1),409)
        h.check(row(rid)==before and audits()==n,f'completed {suggestion} record is locked against later saves')
    before=row(x)
    for invalid in [None,{}, {'reviewRemark':'legacy request'},body(-1),body(None),body('bad'),body(2,'BAD'),body(2,'NEEDS_VERIFICATION',''),body(2,'NEEDS_VERIFICATION',' \n\t'),body(2,'NEEDS_VERIFICATION','a'*501)]:
        save(a,x,invalid,400)
    h.check(row(x)==before,'missing version legacy body invalid suggestion and blank or oversized note all reject without write')
    save(a,x,body(2,'NEEDS_VERIFICATION','a'*500))
    h.check(len(evidence(a,x)['reviewRemark'])==500,'exact 500-character explanation remains supported')
    for token in (admin,students[10]):save(token,x,body(3),403)
    save(None,x,body(3),401)
    h.check(True,'anonymous students and administrators cannot write teacher review')
    save(a,foreign,body(),404);save(a,999999,body(),404)
    h.check(True,'foreign and nonexistent review targets have identical not-found behavior')
    old=evidence(a,900)
    h.check(old['status']=='REVIEWED' and old['reviewSuggestion'] is None and old['reviewUpdatedAt'] is None and old['reviewRemark']=='旧版核实说明','old completed review retains note actor and time without fabricated suggestion')
    save(a,901,body(0,'CAMPUS_ASSESSMENT','旧版依据不完整，已人工核实并建议专业评估'))
    h.check(evidence(a,901)['status']=='REVIEWED' and evidence(a,901)['evidenceStatus']=='LEGACY','legacy pending warning may receive an explicit new manual record without reconstructing rule evidence')
    h.check(sql('SELECT id,assessment_id,level,reason FROM risk_record ORDER BY id;SELECT * FROM assessment ORDER BY id;').stdout==basis,'review workflow never changes original sources rule conclusions or raw reasons')
    # 学生补交的真实接口会更新同一待复核记录的来源和版本。
    stale=evidence(a,x);r.submit(students[10],bids[10],'GAD7',total=14);changed=evidence(a,x)
    h.check(changed['reviewVersion']==stale['reviewVersion']+1 and changed['gad7Score']==14 and changed['reviewEvidenceChanged'],'second scale updates source version and labels previous pending note as based on older evidence')
    before=row(x);n=audits();save(a,x,body(stale['reviewVersion'],'CAMPUS_ASSESSMENT','不能凭旧依据完成'),409)
    h.check(row(x)==before and audits()==n,'old form cannot complete warning after actual second-scale submission')
    save(a,x,body(changed['reviewVersion'],'MEDICAL_ASSESSMENT','PRIVATE-NOTE 已重新查看双份依据，建议专业评估'))
    completed=evidence(a,x)
    h.check(completed['status']=='REVIEWED' and completed['safetyConcern'] and not completed['reviewEvidenceChanged'],'rereading current source permits completion while preserving safety and source fidelity')
    # 同版本并发暂存：仅一个写入，防止两窗口悄悄覆盖说明。
    rid=risks[16];n=audits()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda text:h.api('POST',f'/risk/{rid}/review',body(0,remark=text),a),['PRIVATE-NOTE 并发甲','PRIVATE-NOTE 并发乙']))
    h.check(sorted(it['code'] for it in results)==[200,409] and audits()==n+1,'concurrent pending-note saves have one winner and exactly one audit')
    h.check(evidence(a,rid)['reviewVersion']==1 and evidence(a,rid)['status']=='PENDING','concurrent pending saves leave a single coherent pending record')
    rid=risks[17];n=audits()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda _:h.api('POST',f'/risk/{rid}/review',body(0,'SUPPORT_PROVIDED','并发完成'),a),range(2)))
    h.check(sorted(it['code'] for it in results)==[200,409] and audits()==n+1,'concurrent completion succeeds and audits exactly once')
    rid=risks[18];before=row(rid)
    sql("CREATE TRIGGER fail_review_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated review audit rollback';")
    try:
        save(a,rid,body(),500)
        h.check(row(rid)==before,'pending note suggestion actor timestamp and version all roll back when audit fails')
        save(a,rid,body(0,'CAMPUS_ASSESSMENT','回滚完成动作'),500)
        h.check(row(rid)==before,'completed review also rolls back atomically when audit fails')
    finally:sql('DROP TRIGGER fail_review_audit;')
    # 有控制的当前读检查：请求先通过旧快照的范围查询，等待账号锁后必须按新版本/关系裁决。
    def blocked_write(name,mutation,token,expected_code):
        assert Path(sql('SELECT @@datadir;').stdout.strip()).resolve()==h.DATA.resolve()
        statement=f"USE student_mental;BEGIN;SELECT id FROM sys_user WHERE id=19 FOR UPDATE;{mutation};SELECT GET_LOCK('{name}',0);DO SLEEP(3);COMMIT;SELECT RELEASE_LOCK('{name}');"
        with (h.RUN/f'{name}.log').open('w',encoding='utf-8') as output:
            child=subprocess.Popen([str(h.MYSQL_HOME/'bin/mysql.exe'),'--no-defaults','--host=127.0.0.1',f'--port={h.DB_PORT}','--user=root',f'--password={h.db_password}','--batch','-e',statement],stdout=output,stderr=output,creationflags=h.CHILD_FLAGS)
            try:
                h.wait_for(lambda:sql(f"SELECT IS_USED_LOCK('{name}') IS NOT NULL;").stdout.strip()=='1',child,name)
                save(token,risks[19],body(0,'CAMPUS_ASSESSMENT','旧窗口写入不得成功'),expected_code);child.wait(timeout=8)
            finally:
                if child.poll() is None:child.terminate();child.wait(timeout=5)
    n=audits();blocked_write('review_version_guard',f'UPDATE risk_record SET review_version=1 WHERE id={risks[19]}',a,409)
    h.check(evidence(a,risks[19])['reviewSuggestion'] is None and audits()==n,'request blocked behind student lock cannot use repeatable-read old version to write')
    blocked_write('review_transfer_guard','UPDATE class_student SET class_id=102 WHERE student_id=19',a,404)
    h.check(evidence(b,risks[19])['status']=='PENDING','request blocked behind a transfer rechecks current responsible teacher before saving')
    save(a,risks[19],body(1),404);save(b,risks[19],body(1))
    h.check(evidence(b,risks[19])['reviewVersion']==2,'new responsible teacher can continue pending note after transfer')
    request('GET',f'/teacher/tasks/{task}/results',token=b,code=404)
    h.check(True,'review handoff never expands T03 original-task permission')
    request('PUT','/admin/classes/101/students/19',{'expectedClassId':102},admin)
    request('PUT','/admin/classes/101',{'className':'复核建议验收班','teacherId':3},admin)
    save(a,risks[18],body(),404);save(b,risks[18],body())
    h.check(evidence(b,risks[18])['reviewSuggestion']=='NEEDS_VERIFICATION','class reassignment changes both pending read and write scope')
    request('PUT','/admin/classes/101',{'className':'复核建议验收班','teacherId':2},admin)
    request('DELETE','/admin/classes/101/students/18',token=admin);save(a,risks[18],body(1),404)
    h.check(True,'removed student membership revokes review write immediately')
    details=sql("SELECT detail FROM audit_log WHERE action IN ('风险审核','保存待核实记录');").stdout
    h.check('PRIVATE-' not in details and '核实说明' not in details,'operation audit stores ids and version without copying private explanation')
    sql("UPDATE assessment SET risk_reason='PRIVATE-REPORT',ai_summary='PRIVATE-AI',review_reasons='[\"HELP_REQUESTED\"]',intake_snapshot='{\"helpSeeking\":\"YES\"}';UPDATE risk_record SET reason='PRIVATE-RAW-REASON';")
    listing=request('GET','/risk/page?size=50',token=a);compat=request('GET','/risk/list',token=a)
    h.check(all(set(it)==FIELDS for it in listing['records']+compat) and set(evidence(a,x))==FIELDS,'list compatibility route and detail expose exact expanded review allowlist only')
    public=json.dumps([{k:val for k,val in it.items() if k!='reviewRemark'} for it in listing['records']])
    h.check('PRIVATE-' not in public and 'HELP_REQUESTED' not in public,'review fields never add raw reasons AI intake narrative or private trigger choices')
    ui=r.new_task(a,'页面验收：填写处理建议');ub=r.batch(students[14],ui);r.intake(students[14],ui);r.submit(students[14],ub,total=1,q9=1)
    ui_risk=int(sql(f"SELECT id FROM risk_record WHERE batch_id='{ub}';").stdout.strip())
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'taskId':ui,'riskId':ui_risk,'studentNo':'review-14','teacher':'teacher-a','password':v.ADMIN_PASSWORD,'legacy':900},ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
