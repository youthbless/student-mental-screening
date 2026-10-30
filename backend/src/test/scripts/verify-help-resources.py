"""A04/S06 隔离联调：新建测试 MySQL，联系方式和确认依据全部虚构。"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime,date,timedelta
from pathlib import Path
from urllib.parse import urlencode
import importlib.util,json,subprocess

spec=importlib.util.spec_from_file_location('class_verification',Path(__file__).with_name('verify-class-management.py'))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v);h=v.h
h.RUN=h.ROOT/'backend/target/help-resource-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13326,18091;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15183;v.ADMIN_PASSWORD='ResourceTestAdmin123!'
sql,request=v.sql,v.request
BASE='/admin/resources';PUBLIC='/student/resources'
FIELDS={'id','resourceName','contact','description','verifiedOn'}
OLD='SELECT id,username,password,role,enabled,token_version FROM sys_user ORDER BY id;SELECT * FROM assessment;SELECT * FROM chat_message;SELECT * FROM risk_record;'
def content(name='虚构学校心理中心（软件测试）',revision=None):
    return dict(resourceName=name,contact='虚构测试办公室，请勿用于实际求助',description='仅隔离测试，非真实服务与联系方式。',expectedRevision=revision)
def detail(token,rid):return request('GET',f'{BASE}/{rid}',token=token)
def listing(token,**params):return request('GET',BASE+'?'+urlencode(params),token=token)
def public(token,**params):return request('GET',PUBLIC+'?'+urlencode(params),token=token)
def activation(row,enabled=True):
    body=dict(expectedRevision=row['revision'],enabled=enabled)
    if enabled:body.update(verificationBasis='PRIVATE-BASIS 虚构校内确认记录',verifiedOn=date.today().isoformat())
    return body
def enable(token,row):return request('PUT',f'{BASE}/{row["id"]}/status',activation(row),token)
def disable(token,row):return request('PUT',f'{BASE}/{row["id"]}/status',activation(row,False),token)
def edit(token,row,name='虚构修订后的资源'):
    return request('PUT',f'{BASE}/{row["id"]}',content(name,row['revision']),token)
def state():return sql('SELECT * FROM help_resource ORDER BY id;').stdout
def audits():return int(sql("SELECT COUNT(*) FROM audit_log WHERE action LIKE '%求助资源%';").stdout.strip())

def setup():
    schema=(h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8')
    h.db(schema[:schema.index('-- 求助资源目录（A04/S06）')])
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role in [(1,'admin','ADMIN'),(2,'admin-b','ADMIN'),(3,'teacher-a','COUNSELOR'),(4,'student-a','STUDENT'),(5,'student-b','STUDENT'),(6,'queued-admin','ADMIN')]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','resource-{uid}');")
    sql("INSERT INTO assessment(id,user_id,ai_summary,risk_level) VALUES(900,4,'旧报告保留','YELLOW');INSERT INTO chat_message(id,user_id,role,content) VALUES(900,4,'USER','历史加密夹具');INSERT INTO risk_record(id,user_id,assessment_id,level,reason) VALUES(900,4,900,'YELLOW','历史原因');")
    before=sql(OLD).stdout
    migration=(h.ROOT/'backend/src/main/resources/db/migrations/20261023_help_resources.sql').read_text(encoding='utf-8')
    h.db(migration)
    h.check(sql(OLD).stdout==before,'migration preserves existing accounts sessions reports chat and warnings')
    h.check(sql('SELECT COUNT(*) FROM help_resource;').stdout.strip()=='0','migration creates empty directory without fabricated confirmed contacts')
    h.db(migration);h.check(sql('SELECT COUNT(*) FROM help_resource;').stdout.strip()=='0','migration repeat does not seed or duplicate resources')
    migrated=sql('SHOW CREATE TABLE help_resource;').stdout
    h.db(schema.replace('student_mental','a04_fresh'))
    fresh=h.db('USE a04_fresh;SHOW CREATE TABLE help_resource;').stdout
    h.check(migrated==fresh,'fresh and migrated resource schema have identical columns index and foreign key')
    h.check(sql("SELECT DELETE_RULE FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA='student_mental' AND TABLE_NAME='help_resource';").stdout.strip() in ('NO ACTION','RESTRICT'),'verification actor foreign key restricts account deletion without cascade')

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);other=h.login('admin-b',v.ADMIN_PASSWORD);teacher=h.login('teacher-a',v.ADMIN_PASSWORD)
    student=h.login('student-a',v.ADMIN_PASSWORD);withdrawn=h.login('student-b',v.ADMIN_PASSWORD);queued=h.login('queued-admin',v.ADMIN_PASSWORD)
    baseline=sql(OLD).stdout
    h.check(public(student)['total']==0,'student without consent class or task can read a truly empty resource directory')
    for token,code in [(None,401),(teacher,403),(student,403)]:
        request('GET',BASE,token=token,code=code);request('POST',BASE,content(),token,code)
    for token,code in [(None,401),(teacher,403),(admin,403)]:request('GET',PUBLIC,token=token,code=code)
    h.check(True,'admin and student endpoints enforce distinct roles and authentication')
    row=request('POST',BASE,{**content(),'enabled':True,'verifiedOn':date.today().isoformat(),'verificationBasis':'伪造字段'},admin);rid=row['id']
    h.check(row['enabled'] is False and row['revision']==0 and row['verifiedOn'] is None and row['verificationBasis'] is None,'new resource is disabled and ignores forged enable or verification fields in content request')
    h.check(public(student)['total']==0,'disabled new content never enters student directory')
    for token,code in [(None,401),(teacher,403),(student,403)]:
        for method,path,body in [('GET',f'{BASE}/{rid}',None),('PUT',f'{BASE}/{rid}',content(revision=0)),('PUT',f'{BASE}/{rid}/status',activation(row))]:request(method,path,body,token,code)
    h.check(True,'all resource maintenance and internal detail endpoints reject nonadministrators')
    n=audits();snapshot=state()
    for invalid in [None,{},dict(enabled=True),dict(expectedRevision=0,enabled=None),dict(expectedRevision=0,enabled=True),{**activation(row),'verificationBasis':' '},{**activation(row),'verifiedOn':None},{**activation(row),'verifiedOn':(date.today()+timedelta(days=1)).isoformat()},{**activation(row),'verificationBasis':'a'*501}]:
        request('PUT',f'{BASE}/{rid}/status',invalid,admin,400)
    h.check(state()==snapshot and audits()==n,'enable requires current revision explicit flag nonblank basis and nonfuture date without partial writes')
    row=enable(admin,row)
    h.check(row['enabled'] and row['revision']==1 and row['verifiedBy']==1 and row['verifiedOn']==date.today().isoformat() and row['verifiedAt'],'explicit enabling binds verification to current resource and records administrator and time')
    visible=public(student)
    h.check(visible['total']==1 and visible['records'][0]['id']==rid and visible['records'][0]['contact']==row['contact'],'enabled resource is immediately readable without screening consent')
    h.check(set(visible['records'][0])==FIELDS and 'PRIVATE-' not in json.dumps(visible),'student projection omits internal basis revision and operator identity')
    request('POST','/consent/agree',token=withdrawn);request('POST','/consent/withdraw',token=withdrawn)
    h.check(public(withdrawn)['records']==visible['records'],'consent withdrawal does not hide help directory or require new consent')
    old=row.copy();row=edit(other,row)
    h.check(not row['enabled'] and row['revision']==2 and all(row[k] is None for k in ('verifiedOn','verificationBasis','verifiedBy','verifiedAt')),'editing atomically disables resource and explicitly clears all old verification fields')
    h.check(public(student)['total']==0,'edited unverified resource disappears immediately from student query')
    n=audits();snapshot=state()
    request('PUT',f'{BASE}/{rid}',content('过期联系方式',old['revision']),admin,409)
    request('PUT',f'{BASE}/{rid}/status',activation(old),admin,409)
    h.check(state()==snapshot and audits()==n,'old edit and old activation forms cannot overwrite or publish edited contacts')
    row=enable(other,row);row=disable(admin,row)
    h.check(not row['enabled'] and row['verifiedBy']==2 and row['verifiedOn'] and public(student)['total']==0,'disabling retains previous verification for admin reference but removes public visibility')
    request('PUT',f'{BASE}/{rid}/status',{'expectedRevision':row['revision'],'enabled':True},admin,400)
    h.check(True,'reenabling an unchanged disabled resource still requires freshly entered verification')
    row=enable(admin,row);n=audits();same=request('PUT',f'{BASE}/{rid}/status',activation(row),admin)
    h.check(same['revision']==row['revision'] and audits()==n,'repeated identical current status does not rewrite verification or duplicate audit')
    snapshot=state()
    for invalid in [None,{},content(revision=None),content(revision=-1),{**content(revision=row['revision']),'resourceName':' '},{**content(revision=row['revision']),'contact':' '},{**content(revision=row['revision']),'description':'a'*1001}]:
        request('PUT',f'{BASE}/{rid}',invalid,admin,400)
    h.check(state()==snapshot,'blank oversize missing body and missing revision content requests cannot change resources')
    maximum={**content(),'resourceName':'名'*80,'contact':'联'*200,'description':'说'*1000}
    maximum=request('POST',BASE,maximum,admin);maximum=enable(admin,maximum)
    h.check(len(maximum['contact'])==200 and len(maximum['description'])==1000,'maximum lengths and nonphone textual contact persist without truncation')
    literal=request('POST',BASE,content('100%_字面资源 <img src=x onerror=alert(1)>'),admin)
    found=listing(admin,keyword='%_')
    h.check(found['total']==1 and found['records'][0]['id']==literal['id'],'admin wildcard characters are literal search terms')
    h.check(listing(admin,enabled='false')['total']==1 and listing(admin,enabled='true')['total']==2,'false and true status filters preserve their distinct meaning')
    for path in [BASE+'?page=0',BASE+'?size=51',BASE+'?'+urlencode({'keyword':'a'*81}),PUBLIC+'?page=0',PUBLIC+'?size=51']:
        request('GET',path,token=student if path.startswith(PUBLIC) else admin,code=400)
    request('GET',f'{BASE}/999999',token=admin,code=404)
    h.check(True,'pagination search bounds and nonexistent detail return explicit errors')
    # 人工构造异常旧资料：即使 enabled 被错误置真也不能绕过学生端完整核对条件。
    abnormal=request('POST',BASE,content('异常未核对资源不公开'),admin)
    sql(f"UPDATE help_resource SET enabled=1 WHERE id={abnormal['id']};")
    h.check(abnormal['id'] not in {it['id'] for it in public(student,size=50)['records']},'public query excludes enabled rows without complete verification metadata')
    sql(f"UPDATE help_resource SET verified_on='2099-01-01',verified_by=1,verified_at=NOW(),verification_basis='PRIVATE-FUTURE' WHERE id={abnormal['id']};")
    h.check(abnormal['id'] not in {it['id'] for it in public(student,size=50)['records']},'future verification dates also remain outside student projection')
    sql(f"UPDATE help_resource SET enabled=0 WHERE id={abnormal['id']};")
    # 同一修订并发：只能有一个有效保存，不可将旧核对发布到新联系方式。
    n=audits()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda name:h.api('PUT',f'{BASE}/{rid}',content(name,row['revision']),admin),['虚构并发资源甲','虚构并发资源乙']))
    row=detail(admin,rid)
    h.check(sorted(r['code'] for r in results)==[200,409] and audits()==n+1 and not row['enabled'],'concurrent contact edits have one winner one revision and one audit')
    n=audits()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda _:h.api('PUT',f'{BASE}/{rid}/status',activation(row),admin),range(2)))
    row=detail(admin,rid)
    h.check(sorted(r['code'] for r in results)==[200,409] and audits()==n+1 and row['enabled'],'concurrent activations publish once and reject stale verification')
    row=disable(admin,row);n=audits()
    with ThreadPoolExecutor(2) as pool:
        futures=[pool.submit(h.api,'PUT',f'{BASE}/{rid}',content('虚构竞态修改',row['revision']),admin),pool.submit(h.api,'PUT',f'{BASE}/{rid}/status',activation(row),admin)]
        results=[it.result() for it in futures]
    row=detail(admin,rid)
    h.check(sorted(r['code'] for r in results)==[200,409] and audits()==n+1 and (not row['enabled'] or row['verifiedOn'] is not None),'edit versus activation race cannot publish new unverified contacts')
    draft=request('POST',BASE,content('虚构回滚资源'),admin)
    active=request('POST',BASE,content('虚构停用回滚资源'),admin);active=enable(admin,active)
    sql("CREATE TRIGGER fail_resource_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated resource audit rollback';")
    try:
        for name,method,path,body in [('create','POST',BASE,content('不能留存')),('edit','PUT',f'{BASE}/{active["id"]}',content('不能覆盖联系方式',active['revision'])),('enable','PUT',f'{BASE}/{draft["id"]}/status',activation(draft)),('disable','PUT',f'{BASE}/{active["id"]}/status',activation(active,False))]:
            snapshot=state();n=audits();request(method,path,body,admin,500)
            h.check(state()==snapshot and audits()==n,f'{name} audit failure rolls back content status verification and revision together')
    finally:sql('DROP TRIGGER fail_resource_audit;')
    assert Path(sql('SELECT @@datadir;').stdout.strip()).resolve()==h.DATA.resolve()
    statement="USE student_mental;BEGIN;SELECT id FROM sys_user WHERE id=6 FOR UPDATE;UPDATE sys_user SET enabled=0 WHERE id=6;SELECT GET_LOCK('resource_admin_guard',0);DO SLEEP(3);COMMIT;SELECT RELEASE_LOCK('resource_admin_guard');"
    snapshot=state();n=audits()
    with (h.RUN/'blocked-admin.log').open('w',encoding='utf-8') as output:
        child=subprocess.Popen([str(h.MYSQL_HOME/'bin/mysql.exe'),'--no-defaults','--host=127.0.0.1',f'--port={h.DB_PORT}','--user=root',f'--password={h.db_password}','--batch','-e',statement],stdout=output,stderr=output,creationflags=h.CHILD_FLAGS)
        try:
            h.wait_for(lambda:sql("SELECT IS_USED_LOCK('resource_admin_guard') IS NOT NULL;").stdout.strip()=='1',child,'resource admin revocation')
            request('POST',BASE,content('失权请求不能写入'),queued,403);child.wait(timeout=8)
        finally:
            if child.poll() is None:child.terminate();child.wait(timeout=5)
    h.check(state()==snapshot and audits()==n,'queued write rechecks administrator permission after lock wait')
    sql('UPDATE sys_user SET enabled=1 WHERE id=6;')
    h.check(sql(OLD).stdout==baseline,'resource maintenance never rewrites existing accounts or student report chat and warning history')
    raw_audits=sql("SELECT detail FROM audit_log WHERE action LIKE '%求助资源%';").stdout
    h.check('PRIVATE-' not in raw_audits and '测试办公室' not in raw_audits,'audit contains ids revision status only without copying contact or private confirmation basis')
    # 留下真实多页目录，全部为虚构线下地点，不使用真实热线。
    for index in range(12):enable(admin,request('POST',BASE,content(f'虚构求助资源 {index+1:02d}'),admin))
    page=public(student,page=2,size=10)
    h.check(page['total']>10 and page['current']==2 and page['records'] and all(set(it)==FIELDS for it in page['records']),'student directory paginates only enabled resources with exact public fields')
    h.check(listing(admin,page=2,size=10)['records'],'admin directory has a real second page')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'student':'student-a','admin':'admin','password':v.ADMIN_PASSWORD,'resourceId':rid,'note':'All contacts and verification basis fictitious. Student has no consent.'},ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
