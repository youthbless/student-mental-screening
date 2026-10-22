"""A03 独立 MySQL 迁移/接口/并发/事务验收。内容与审核人均为虚构测试夹具。"""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, date, timedelta
from pathlib import Path
from urllib.parse import urlencode
import importlib.util, json, subprocess

spec=importlib.util.spec_from_file_location('class_verification',Path(__file__).with_name('verify-class-management.py'))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v);h=v.h
h.RUN=h.ROOT/'backend/target/knowledge-management-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13325,18090;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15182;v.ADMIN_PASSWORD='KnowledgeTestAdmin123!'
sql,request=v.sql,v.request
BASE='/admin/knowledge'
OLD='SELECT id,username,password,role,enabled,token_version FROM sys_user ORDER BY id;SELECT * FROM assessment;SELECT * FROM chat_message;SELECT * FROM risk_record;'

def content(title='虚构知识：页面与版本验收',revision=None):
    return dict(title=title,category='虚构测试类别',manifestations='虚构表现，仅验证纯文本保存。\n不构成健康建议。',
        assessmentGuide='虚构专业评估说明，仅用于软件测试。',applicability='仅隔离测试，不用于实际筛查或咨询。',
        sourceName='虚构来源，不构成专业审核',sourceUrl='https://example.org/knowledge',expectedRevision=revision)
def review(revision,name='虚构专业审核人（测试）'):
    return dict(expectedRevision=revision,reviewerName=name,reviewedOn=date.today().isoformat(),reviewEvidence='TEST-ONLY-20261022：虚构审核文件编号')
def detail(token,rid):return request('GET',f'{BASE}/{rid}',token=token)
def update(token,row,title='虚构内容修订'):
    return request('PUT',f'{BASE}/{row["id"]}',content(title,row['revision']),token)
def status(token,row,enabled,code=200):
    return request('PUT',f'{BASE}/{row["id"]}/status',{'expectedRevision':row['revision'],'enabled':enabled},token,code)
def history(token,rid,**params):return request('GET',f'{BASE}/{rid}/versions?'+urlencode(params),token=token)
def audits():return int(sql("SELECT COUNT(*) FROM audit_log WHERE action LIKE '%知识%';").stdout.strip())
def snapshot():return sql('SELECT * FROM knowledge_article ORDER BY id;SELECT * FROM knowledge_version ORDER BY id;').stdout

def setup():
    schema=(h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8')
    old=schema[:schema.index('-- 心理知识内容与不可覆盖版本（A03）')]
    h.db(old)
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role in [(1,'admin','ADMIN'),(2,'admin-b','ADMIN'),(3,'teacher-a','COUNSELOR'),(4,'student-a','STUDENT'),(5,'queued-admin','ADMIN')]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','knowledge-{uid}');")
    sql("INSERT INTO assessment(id,user_id,ai_summary,risk_level) VALUES(900,4,'历史原始报告','YELLOW');INSERT INTO chat_message(id,user_id,role,content) VALUES(900,4,'USER','历史加密正文夹具');INSERT INTO risk_record(id,user_id,assessment_id,level,reason) VALUES(900,4,900,'YELLOW','历史原因');")
    before=sql(OLD).stdout
    migration=(h.ROOT/'backend/src/main/resources/db/migrations/20261022_knowledge_management.sql').read_text(encoding='utf-8')
    h.db(migration)
    h.check(sql(OLD).stdout==before,'additive migration preserves accounts sessions reports chat and warning history')
    h.check(sql('SELECT COUNT(*) FROM knowledge_article;SELECT COUNT(*) FROM knowledge_version;').stdout.strip()=='0\n0','migration never seeds medical content or fabricated approved knowledge')
    h.db(migration)
    h.check(sql('SELECT COUNT(*) FROM knowledge_article;').stdout.strip()=='0','migration may repeat without duplicate data')
    migrated=sql('SHOW CREATE TABLE knowledge_article;SHOW CREATE TABLE knowledge_version;').stdout
    h.db(schema.replace('student_mental','a03_fresh'))
    fresh=h.db('USE a03_fresh;SHOW CREATE TABLE knowledge_article;SHOW CREATE TABLE knowledge_version;').stdout
    h.check(migrated==fresh,'fresh schema and migrated knowledge tables have identical columns indexes and foreign keys')
    h.check(sql("SELECT COUNT(*) FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA='student_mental' AND TABLE_NAME='knowledge_version' AND DELETE_RULE IN ('NO ACTION','RESTRICT');").stdout.strip()=='3','version foreign keys restrict deletion of article and recording accounts without cascade')

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);other=h.login('admin-b',v.ADMIN_PASSWORD)
    teacher=h.login('teacher-a',v.ADMIN_PASSWORD);student=h.login('student-a',v.ADMIN_PASSWORD);queued=h.login('queued-admin',v.ADMIN_PASSWORD)
    before=sql(OLD).stdout
    for token,code in [(None,401),(teacher,403),(student,403)]:
        request('GET',BASE,token=token,code=code);request('POST',BASE,content(),token,code)
    h.check(True,'anonymous teacher and student cannot read or create admin knowledge')
    row=request('POST',BASE,content(),admin);rid=row['id']
    h.check(row['currentVersion']==1 and row['revision']==0 and row['enabled'] is False and row['reviewerName'] is None,'new content starts disabled at content v1 and revision zero without review')
    h.check(row['createdBy']==1 and row['manifestations']==content()['manifestations'] and row['sourceUrl']==content()['sourceUrl'],'detail returns exact plain text scope and source with separate administrator identity')
    for token,code in [(None,401),(teacher,403),(student,403)]:
        for method,path,body in [('GET',f'{BASE}/{rid}',None),('GET',f'{BASE}/{rid}/versions',None),('PUT',f'{BASE}/{rid}',content(revision=0)),('POST',f'{BASE}/{rid}/review',review(0)),('PUT',f'{BASE}/{rid}/status',{'expectedRevision':0,'enabled':True})]:
            request(method,path,body,token,code)
    h.check(True,'all detail history edit review and status endpoints enforce administrator role')
    n=audits();status(admin,row,True,400)
    h.check(detail(admin,rid)==row and audits()==n,'unreviewed enable is rejected without metadata or audit changes')
    row=request('POST',f'{BASE}/{rid}/review',review(row['revision']),admin)
    h.check(row['revision']==1 and row['currentVersion']==1 and not row['enabled'] and row['reviewerName']=='虚构专业审核人（测试）' and row['reviewRecordedBy']==1 and row['reviewRecordedAt'],'review binds the exact version and records external reviewer separately without enabling')
    request('POST',f'{BASE}/{rid}/review',review(row['revision'],'伪替换审核人'),admin,409)
    h.check(detail(admin,rid)['reviewerName']==row['reviewerName'],'existing review cannot be overwritten for the same content version')
    row=status(admin,row,True);h.check(row['enabled'] and row['revision']==2,'reviewed current content can be explicitly enabled')
    row=status(admin,row,False);row=status(admin,row,True)
    h.check(row['enabled'] and row['currentVersion']==1 and row['revision']==4,'unchanged reviewed version can be disabled and reenabled without new content')
    n=audits();same=status(admin,row,True)
    h.check(same['revision']==row['revision'] and audits()==n,'same status with current revision is a harmless no-op')
    old_review=row.copy();row=update(other,row,'虚构知识：修改后需重新审核')
    h.check(row['currentVersion']==2 and row['revision']==5 and not row['enabled'] and row['reviewerName'] is None and row['createdBy']==2,'content edits create a disabled unreviewed version with new administrator identity')
    versions=history(admin,rid)
    h.check(versions['total']==2 and versions['records'][1]['reviewerName']==old_review['reviewerName'] and versions['records'][1]['title']==content()['title'],'old body and original professional review remain available in read-only history')
    n=audits();request('PUT',f'{BASE}/{rid}',content('过期覆盖',old_review['revision']),admin,409)
    status(admin,old_review,True,409);request('POST',f'{BASE}/{rid}/review',review(old_review['revision']),admin,409)
    h.check(detail(admin,rid)==row and audits()==n,'stale edit review and enable cannot cross content-version boundaries')
    status(admin,row,True,400)
    h.check(True,'previous-version review never authorizes the edited current version')
    for invalid in [None,{},content(revision=None),content(revision=-1),{**content(revision=row['revision']),'title':' '},{**content(revision=row['revision']),'manifestations':'a'*5001}]:
        request('PUT',f'{BASE}/{rid}',invalid,admin,400)
    h.check(detail(admin,rid)==row,'missing body fields or revision blank content and oversize content cannot alter current data')
    for invalid in ['javascript:alert(1)','file:///private','/relative','https://user:secret@example.org/a','https://example.org/a b']:
        request('POST',BASE,{**content(),'sourceUrl':invalid},admin,400)
    h.check(True,'invalid relative executable file and credential-bearing source URLs are rejected without remote requests')
    for invalid in [None,{},review(None),{**review(row['revision']),'reviewerName':' '},{**review(row['revision']),'reviewEvidence':' '},{**review(row['revision']),'reviewEvidence':'a'*501},{**review(row['revision']),'reviewedOn':(date.today()+timedelta(days=1)).isoformat()}]:
        request('POST',f'{BASE}/{rid}/review',invalid,admin,400)
    request('PUT',f'{BASE}/{rid}/status',{'expectedRevision':row['revision'],'enabled':None},admin,400)
    h.check(detail(admin,rid)==row,'incomplete future and oversized review or missing enable flag leave no state changes')
    for path in [f'{BASE}?page=0',f'{BASE}?size=51',BASE+'?'+urlencode({'keyword':'a'*81}),f'{BASE}/{rid}/versions?page=0']:
        request('GET',path,token=admin,code=400)
    request('GET',f'{BASE}/999999',token=admin,code=404);request('GET',f'{BASE}/999999/versions',token=admin,code=404)
    h.check(True,'page search limits and missing knowledge return explicit business errors')
    maximum={**content('边界长度虚构测试'), 'category':'类'*80,'manifestations':'表'*5000,'assessmentGuide':'说'*5000,'applicability':'范'*1000,'sourceName':'源'*200,'sourceUrl':'https://example.org/'+'a'*980}
    assert len(maximum['sourceUrl'])==1000
    boundary=request('POST',BASE,maximum,admin)
    h.check(len(boundary['manifestations'])==5000 and len(boundary['sourceUrl'])==1000,'documented exact field maximums persist without truncation')
    text=request('POST',BASE,content('100%_字面搜索 <img src=x onerror=alert(1)>'),admin)
    found=request('GET',BASE+'?'+urlencode({'keyword':'%_'}),token=admin)
    h.check(found['total']==1 and found['records'][0]['id']==text['id'],'LIKE wildcard escaping searches literal percent and underscore')
    request('POST',f'{BASE}/{text["id"]}/review',review(text['revision']),admin);text=detail(admin,text['id']);text=status(admin,text,True)
    active=request('GET',BASE+'?enabled=true',token=admin);inactive=request('GET',BASE+'?enabled=false',token=admin)
    h.check(active['total']==1 and active['records'][0]['id']==text['id'] and inactive['total']==2,'explicit false and true enable filters have distinct correct results')
    # 真实请求并发：同一修订最多一个成功；失败者不新增版本或审计。
    n=audits()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda title:h.api('PUT',f'{BASE}/{rid}',content(title,row['revision']),admin),['并发版本甲','并发版本乙']))
    row=detail(admin,rid)
    h.check(sorted(it['code'] for it in results)==[200,409] and history(admin,rid)['total']==3 and audits()==n+1,'concurrent edits create exactly one version and one audit')
    n=audits()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda name:h.api('POST',f'{BASE}/{rid}/review',review(row['revision'],name),admin),['虚构审核甲','虚构审核乙']))
    row=detail(admin,rid)
    h.check(sorted(it['code'] for it in results)==[200,409] and audits()==n+1 and row['reviewerName'] in ('虚构审核甲','虚构审核乙'),'concurrent reviews record one immutable current-version review')
    # 有效审核的启用与正文修改竞争；编辑获胜时绝不可用旧审核启用新正文。
    n=audits()
    with ThreadPoolExecutor(2) as pool:
        futures=[pool.submit(h.api,'PUT',f'{BASE}/{rid}',content('启用并发修订',row['revision']),admin),pool.submit(h.api,'PUT',f'{BASE}/{rid}/status',{'expectedRevision':row['revision'],'enabled':True},admin)]
        results=[it.result() for it in futures]
    row=detail(admin,rid)
    h.check(sorted(it['code'] for it in results)==[200,409] and audits()==n+1 and (not row['enabled'] or bool(row['reviewerName'])),'content edit and enable race never enables an unreviewed current version')
    # 审计失败时，创建、修订、审核、启停四种写入均完整回滚。
    draft=request('POST',BASE,content('事务回滚用虚构条目'),admin)
    reviewed=request('POST',BASE,content('启停回滚虚构条目'),admin);reviewed=request('POST',f'{BASE}/{reviewed["id"]}/review',review(reviewed['revision']),admin)
    sql("CREATE TRIGGER fail_knowledge_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='isolated knowledge rollback';")
    try:
        for name,method,path,body in [('create','POST',BASE,content('不能留存')),('edit','PUT',f'{BASE}/{draft["id"]}',content('不能留下新版本',draft['revision'])),('review','POST',f'{BASE}/{draft["id"]}/review',review(draft['revision'])),('status','PUT',f'{BASE}/{reviewed["id"]}/status',{'expectedRevision':reviewed['revision'],'enabled':True})]:
            state=snapshot();n=audits();request(method,path,body,admin,500)
            h.check(snapshot()==state and audits()==n,f'{name} atomically rolls back body review status revision and audit on audit failure')
    finally:sql('DROP TRIGGER fail_knowledge_audit;')
    # 请求已通过鉴权，等待管理员行锁期间失权，服务必须重新核对当前权限。
    assert Path(sql('SELECT @@datadir;').stdout.strip()).resolve()==h.DATA.resolve()
    statement="USE student_mental;BEGIN;SELECT id FROM sys_user WHERE id=5 FOR UPDATE;UPDATE sys_user SET enabled=0 WHERE id=5;SELECT GET_LOCK('knowledge_admin_guard',0);DO SLEEP(3);COMMIT;SELECT RELEASE_LOCK('knowledge_admin_guard');"
    state=snapshot();n=audits()
    with (h.RUN/'blocked-admin.log').open('w',encoding='utf-8') as output:
        child=subprocess.Popen([str(h.MYSQL_HOME/'bin/mysql.exe'),'--no-defaults','--host=127.0.0.1',f'--port={h.DB_PORT}','--user=root',f'--password={h.db_password}','--batch','-e',statement],stdout=output,stderr=output,creationflags=h.CHILD_FLAGS)
        try:
            h.wait_for(lambda:sql("SELECT IS_USED_LOCK('knowledge_admin_guard') IS NOT NULL;").stdout.strip()=='1',child,'admin revocation lock')
            request('POST',BASE,content('失权请求不能留存'),queued,403);child.wait(timeout=8)
        finally:
            if child.poll() is None:child.terminate();child.wait(timeout=5)
    h.check(snapshot()==state and audits()==n,'queued administrator write rechecks permission after losing enabled status behind lock')
    sql('UPDATE sys_user SET enabled=1 WHERE id=5;')
    h.check(sql(OLD).stdout==before,'all knowledge operations preserve existing account identities sessions and student history')
    raw_audits=sql("SELECT detail FROM audit_log WHERE action LIKE '%知识%';").stdout
    h.check('TEST-ONLY' not in raw_audits and '虚构专业' not in raw_audits and '虚构表现' not in raw_audits,'generic audit stores ids version and action without copying body or external review evidence')
    # 留下真实多页列表和版本历史供浏览器检查；仅隔离虚构内容。
    for index in range(10):row=update(admin,row,f'虚构知识：版本留痕 v{row["currentVersion"]+1}')
    hv=history(admin,rid,page=2,size=10)
    h.check(hv['total']>10 and hv['current']==2 and len(hv['records'])>0 and hv['records'][-1]['version']==1,'version history paginates to preserved original body and review')
    for index in range(7):request('POST',BASE,content(f'虚构分页条目 {index+1:02d}'),admin)
    listing=request('GET',BASE+'?page=2&size=10',token=admin)
    h.check(listing['total']>10 and len(listing['records'])>0 and listing['current']==2,'admin current-version list supports a real second page')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'articleId':rid,'enabledArticleId':text['id'],'password':v.ADMIN_PASSWORD,'note':'All content and reviewers are fictitious; not medical review.'},ensure_ascii=False,indent=2),encoding='utf-8')
    (h.RUN/'current-knowledge.json').write_text(json.dumps(detail(admin,rid),ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
