"""A05 只读日志隔离验收：独立 MySQL，历史数据及账号全部虚构。"""
from datetime import datetime
from pathlib import Path
from urllib.parse import urlencode
import importlib.util,json

spec=importlib.util.spec_from_file_location('class_verification',Path(__file__).with_name('verify-class-management.py'))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v);h=v.h
h.RUN=h.ROOT/'backend/target/audit-log-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13327,18092;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15184;v.ADMIN_PASSWORD='AuditTestAdmin123!'
sql,request=v.sql,v.request
BASE='/admin/audit-logs'
ACTIONS={
 'AUTH':['用户登录','学生注册','用户登出'],
 'ACCOUNT':['创建账号','启用账号','停用账号','分配角色','重置密码'],
 'CLASS':['创建班级','更新班级','删除空班级','分配学生班级','学生移班','移出班级'],
 'KNOWLEDGE':['新增知识内容','修订知识内容','登记知识专业审核','启用知识内容','停用知识内容'],
 'RESOURCE':['新增求助资源','修订求助资源','启用求助资源','停用求助资源']}
ALLOWED=[action for group in ACTIONS.values() for action in group]
FIELDS={'id','userId','operatorUsername','operatorRealName','operatorExists','action','createdAt','targetType','targetId','contentVersion','revision','enabled'}
SNAPSHOT='SELECT * FROM sys_user ORDER BY id;SELECT * FROM audit_log ORDER BY id;SELECT * FROM assessment;SELECT * FROM risk_record;SELECT * FROM chat_message;SELECT * FROM help_resource;SELECT * FROM school_class;'

def literal(text):return "CONVERT(0x"+text.encode().hex()+" USING utf8mb4)"
def insert(rid,action,detail=None,actor=1,when='2026-10-22 12:00:00'):
    sql(f"INSERT INTO audit_log(id,user_id,action,detail,ip,created_at) VALUES({rid},{actor if actor is not None else 'NULL'},{literal(action)},{literal(detail) if detail else 'NULL'},'PRIVATE-IP',{literal(when) if when else 'NULL'});")
def listing(token,**params):return request('GET',BASE+'?'+urlencode(params),token=token)
def all_rows(token,**params):
    data=listing(token,size=50,**params);rows=data['records'];page=2
    while len(rows)<data['total']:
        more=listing(token,size=50,page=page,**params)['records'];assert more;rows+=more;page+=1
    return rows
def count():return int(sql('SELECT COUNT(*) FROM audit_log;').stdout.strip())

def setup():
    h.db((h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8'))
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role,enabled in [(1,'admin','ADMIN',1),(2,'admin-b','ADMIN',1),(3,'teacher-a','COUNSELOR',1),(4,'student-a','STUDENT',1),(5,'disabled-account','STUDENT',0),(6,'former-admin','STUDENT',1),(7,'literal%_actor','ADMIN',1)]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no,enabled) VALUES({uid},{literal(name)},'{hashed}',{literal('虚构'+name)},'{role}','audit-{uid}',{enabled});")
    sql("INSERT INTO assessment(id,user_id,ai_summary,risk_level) VALUES(900,4,'PRIVATE-REPORT','YELLOW');INSERT INTO risk_record(id,user_id,assessment_id,level,reason) VALUES(900,4,900,'YELLOW','PRIVATE-RISK');INSERT INTO chat_message(id,user_id,role,content) VALUES(900,4,'USER','PRIVATE-CHAT');")
    rid=1000
    details={'AUTH':'PRIVATE-password-token-report','ACCOUNT':'目标账号ID=41；PRIVATE-账号姓名','CLASS':'班级ID=42；学生ID=4；PRIVATE-班级名称',
       'KNOWLEDGE':'知识ID=43；内容版本=2；启用=true','RESOURCE':'资源ID=44；修订号=0；启用=false'}
    for group,actions in ACTIONS.items():
        for action in actions:insert(rid,action,details[group]);rid+=1
    for rid,action in enumerate(['风险审核','保存待核实记录','发布筛查任务','PRIVATE-未知动作','用户登录 '],1100):
        insert(rid,action,'PRIVATE-REPORT STUDENT4 RISK900')
    insert(1200,'用户登录','PRIVATE-旧认证',None)
    insert(1201,'创建账号','目标账号ID=49；PRIVATE-已删除操作者',999)
    insert(1202,'创建账号','目标账号ID=50；PRIVATE-停用操作者',5)
    insert(1203,'创建账号','目标账号ID=51；PRIVATE-角色已变',6)
    insert(1204,'用户登录','PRIVATE-字面搜索',7)
    insert(1205,'创建账号','目标账号ID=12345678901234567890；PRIVATE-超长ID')
    insert(1206,'创建班级','PRIVATE-旧格式班级名与学生隐私')
    insert(1207,'创建账号','资源ID=44；内容版本=2；修订号=9；启用=true')
    insert(1208,'创建账号','目标账号ID=52；PRIVATE-无时间',when=None)
    insert(1210,'创建账号','目标账号ID=53；PRIVATE-日期开始',when='2026-10-21 00:00:00')
    insert(1211,'创建账号','目标账号ID=54；PRIVATE-日期结束',when='2026-10-21 23:59:59')
    insert(1212,'创建账号','目标账号ID=55；PRIVATE-日期前',when='2026-10-20 23:59:59')
    insert(1213,'创建账号','目标账号ID=56；PRIVATE-日期后',when='2026-10-22 00:00:00')
    h.check(sql('SELECT COUNT(*) FROM audit_log;').stdout.strip()=='41','fixtures cover all 23 allowed actions, excluded actions and legacy unknowns')

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);teacher=h.login('teacher-a',v.ADMIN_PASSWORD);student=h.login('student-a',v.ADMIN_PASSWORD)
    for path in (BASE,BASE+'/actions'):
        request('GET',path,code=401)
        for token in (teacher,student):request('GET',path,token=token,code=403)
    h.check(True,'both audit endpoints reject anonymous teacher and student access')
    options=request('GET',BASE+'/actions',token=admin)
    h.check(options==ALLOWED and len(options)==23,'action choices expose exact confirmed 23-action scope')
    before=sql(SNAPSHOT).stdout
    rows=all_rows(admin);byid={row['id']:row for row in rows}
    h.check(len(rows)==39 and all(row['action'] in ALLOWED for row in rows),'rows and total exclude teacher unknown and trailing-space actions')
    h.check(not any(1100<=row['id']<=1104 for row in rows),'excluded teacher evidence never reaches admin projection')
    h.check(all(set(row)==FIELDS for row in rows),'each response has exact safe fields without detail ip phone role or health data')
    serialized=json.dumps(rows,ensure_ascii=False)
    h.check('PRIVATE-' not in serialized and 'password' not in serialized and 'STUDENT4' not in serialized,'raw legacy details credentials private ip and health markers are never returned')
    expected={'ACCOUNT':'41','CLASS':'42','KNOWLEDGE':'43','RESOURCE':'44'}
    for group in ACTIONS:
        group_rows=[row for row in rows if 1000<=row['id']<1023 and row['targetType']==group]
        h.check(len(group_rows)==len(ACTIONS[group]) and all(row['targetId']==expected.get(group) for row in group_rows),group+' metadata maps only its own action category')
    h.check(byid[1014]['contentVersion']=='2' and byid[1014]['enabled'] is True and byid[1019]['revision']=='0' and byid[1019]['enabled'] is False,'knowledge version and resource zero revision preserve exact enabled states')
    h.check(byid[1200]['userId'] is None and not byid[1200]['operatorExists'],'legacy unknown actor remains unknown without invented identity')
    h.check(byid[1201]['userId']==999 and not byid[1201]['operatorExists'] and byid[1201]['operatorUsername'] is None,'missing account retains original actor id through left join')
    h.check(byid[1202]['operatorExists'] and byid[1203]['operatorExists'],'disabled and changed-role actors remain in historical audit results')
    h.check(byid[1205]['targetId'] is None and byid[1206]['targetId'] is None,'malformed oversized and unknown old details produce no guessed target')
    h.check(byid[1207]['targetId'] is None and byid[1207]['revision'] is None and byid[1207]['enabled'] is None,'wrong-category metadata cannot masquerade as account summary')
    h.check(byid[1208]['createdAt'] is None and rows[-1]['id']==1208,'null timestamps remain unknown and sort after dated events')
    h.check([r['id'] for r in listing(admin,operatorId=999)['records']]==[1201],'exact operator id can retrieve missing accounts')
    h.check(listing(admin,operatorId=999,operatorKeyword='admin')['total']==0,'id and current-name filters combine without guessing missing names')
    found=listing(admin,operatorKeyword='%_')
    h.check(found['total']==1 and found['records'][0]['userId']==7,'percent and underscore in actor keyword are literal characters')
    h.check(listing(admin,operatorKeyword='虚构former-admin')['total']==1,'current real name filter includes changed-role actor')
    h.check(listing(admin,operatorKeyword='audit-4')['total']==0,'actor keyword does not search student numbers or private fields')
    only=listing(admin,action='修订知识内容')
    h.check(only['total']==1 and only['records'][0]['action']=='修订知识内容','operation type filter restricts rows and count consistently')
    dated=listing(admin,startDate='2026-10-21',endDate='2026-10-21')
    h.check([r['id'] for r in dated['records']]==[1211,1210],'date filter includes both midnight boundaries and excludes adjacent days')
    pages=[listing(admin,page=page,size=5) for page in (1,2,3)]
    ids=[r['id'] for page in pages for r in page['records']]
    h.check(ids==[r['id'] for r in rows[:15]] and len(set(ids))==15,'real SQL pagination keeps timestamp ties stable by descending id')
    h.check(listing(admin,page=999)['records']==[],'out-of-range page is empty without corrupting total')
    for params in ({'page':0},{'size':0},{'size':51},{'operatorId':0},{'operatorId':'9223372036854775808'},{'operatorKeyword':'a'*51}):
        request('GET',BASE+'?'+urlencode(params),token=admin,code=400)
    h.check(True,'invalid pagination operator id overflow and long keyword are rejected')
    for action in ['风险审核','保存待核实记录','发布筛查任务','PRIVATE-unknown']:
        request('GET',BASE+'?'+urlencode({'action':action}),token=admin,code=400)
    h.check(True,'teacher and unknown action filters are rejected rather than widening scope')
    for params in ({'startDate':'bad'},{'startDate':'2026-02-30'},{'startDate':'2026-10-23','endDate':'2026-10-22'},{'endDate':'0999-01-01'}):
        request('GET',BASE+'?'+urlencode(params),token=admin,code=400)
    h.check(True,'malformed impossible reversed and unsupported dates are rejected')
    h.check(listing(admin,endDate='9999-12-31')['total']==38,'maximum supported date is inclusive without overflow and excludes undated rows')
    h.check(listing(admin,action='',startDate='',endDate='',operatorId='')['total']==39,'empty optional filters normalize to unfiltered scope')
    h.check(sql(SNAPSHOT).stdout==before,'read-only queries and action choices never alter or append database records')
    sql("UPDATE sys_user SET real_name='虚构当前改名' WHERE id=6;")
    h.check(listing(admin,operatorId=6)['records'][0]['operatorRealName']=='虚构当前改名','displayed actor name is current data without claiming a historical snapshot')
    # 实际认证流程只记录成功返回的账号 ID，不序列化请求或响应。
    n=count();login=request('POST','/auth/login',{'username':'admin-b','password':v.ADMIN_PASSWORD})
    latest=sql('SELECT CONCAT(user_id,\':\',action,\':\',IFNULL(detail,\'NULL\')) FROM audit_log ORDER BY id DESC LIMIT 1;').stdout.strip()
    h.check(count()==n+1 and latest=='2:用户登录:NULL','successful login records verified returned actor with null detail')
    registered=request('POST','/auth/register',{'username':'audit-new','password':'TestOnlyPass123!','realName':'虚构新学生','studentNo':'audit-new'})
    uid=registered['user']['id'];latest=sql('SELECT user_id,action,detail FROM audit_log ORDER BY id DESC LIMIT 1;').stdout.strip()
    h.check(latest==f'{uid}\t学生注册\tNULL','registration records created identity without request arguments or token')
    request('POST','/auth/logout',token=registered['token'])
    h.check(sql('SELECT user_id,action,detail FROM audit_log ORDER BY id DESC LIMIT 1;').stdout.strip()==f'{uid}\t用户登出\tNULL','logout records authenticated identity with null detail')
    n=count();request('POST','/auth/login',{'username':'admin-b','password':'WrongTestPassword!'},code=1003)
    h.check(count()==n,'failed authentication does not create a misleading successful event')
    sql("CREATE TRIGGER fail_auth_audit BEFORE INSERT ON audit_log FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='PRIVATE-AUDIT-FAILURE';")
    try:
        h.login('admin-b',v.ADMIN_PASSWORD)
        h.check(count()==n,'best-effort audit failure does not block authentication or leave partial audit')
    finally:sql('DROP TRIGGER fail_auth_audit;')
    h.check(sql('SELECT ai_summary FROM assessment WHERE id=900;SELECT reason FROM risk_record WHERE id=900;SELECT content FROM chat_message WHERE id=900;').stdout.strip()=='PRIVATE-REPORT\nPRIVATE-RISK\nPRIVATE-CHAT','history evidence stays unchanged throughout A05 verification')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'admin':'admin','password':v.ADMIN_PASSWORD,'note':'All identities and audit details are fictitious.'},ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
