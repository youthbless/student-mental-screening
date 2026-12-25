"""整体验收：通过公开 HTTP 接口串联三角色；只初始化独立库和一个虚构管理员。"""
from datetime import date,datetime,timedelta
from pathlib import Path
from urllib.parse import urlencode
import importlib.util,json

spec=importlib.util.spec_from_file_location('class_verification',Path(__file__).with_name('verify-class-management.py'))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v);h=v.h
h.RUN=h.ROOT/'backend/target/end-to-end-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13328,18093;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15185;v.ADMIN_PASSWORD='FullAcceptanceTest123!'
request,check=v.request,h.check
PRIVATE='PRIVATE-E2E-自述与聊天内容'

def setup():
    h.db((h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8'))
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    v.sql(f"INSERT INTO sys_user(id,username,password,real_name,role) VALUES(1,'admin','{hashed}','虚构验收管理员','ADMIN');")

def get(path,token,**query):return request('GET',path+('?' + urlencode(query) if query else ''),token=token)
def create(admin,name,role):
    return request('POST','/admin/users',dict(username=name,password=v.ADMIN_PASSWORD,realName='虚构'+name,role=role,
        studentNo='e2e-'+name if role=='STUDENT' else None),admin)
def publish(teacher,cid,title):
    return request('POST','/teacher/tasks',dict(classId=cid,title=title,deadline=(datetime.now()+timedelta(days=2)).strftime('%Y-%m-%d %H:%M:%S')),teacher)
def save_intake(student,task,**extra):
    return request('PUT',f'/student/tasks/{task}/intake',dict(adultConfirmed=True,shareSummary=False,**extra),student)
def submit(student,bid,kind,answers):return request('POST','/scale/submit',dict(batchId=bid,scaleType=kind,answers=answers),student)
def evidence(teacher,rid):return get(f'/risk/{rid}/evidence',teacher)
def review(teacher,row,suggestion,remark):
    return request('POST',f'/risk/{row["id"]}/review',dict(expectedVersion=row['reviewVersion'],reviewSuggestion=suggestion,reviewRemark=remark),teacher)
def statistics(teacher,task):return get(f'/teacher/tasks/{task}/statistics',teacher)

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD)
    accounts={name:create(admin,name,role) for name,role in [('teacher-a','COUNSELOR'),('teacher-b','COUNSELOR'),('student-a','STUDENT'),('student-b','STUDENT'),('student-c','STUDENT')]}
    tokens={name:h.login(name,v.ADMIN_PASSWORD) for name in accounts}
    a,b=tokens['teacher-a'],tokens['teacher-b'];student,other,unused=[tokens['student-'+suffix] for suffix in 'abc']
    c1=request('POST','/admin/classes',dict(className='整体联调一班',teacherId=accounts['teacher-a']['id']),admin)['id']
    c2=request('POST','/admin/classes',dict(className='整体联调接手班',teacherId=accounts['teacher-b']['id']),admin)['id']
    for name in ('student-a','student-b','student-c'):
        request('PUT',f'/admin/classes/{c1}/students/{accounts[name]["id"]}',dict(expectedClassId=None),admin)
    check(get(f'/teacher/classes/{c1}/students',a)['total']==3 and get('/teacher/classes',b)['total']==1,'A01/A02/T01: API-created accounts and memberships are visible only to responsible teacher')
    request('GET',f'/teacher/classes/{c1}/students',token=b,code=404)
    task=publish(a,c1,'整体联调：双量表与授权复核')
    own=get(f'/student/tasks/{task}',student);bid=own['batchId']
    check(get('/teacher/tasks',a)['records'][0]['totalCount']==3 and get(f'/student/tasks/{task}',other)['batchId']!=bid,'T02/S02: task snapshots three students and assigns independent fixed personal rounds')
    request('POST','/scale/submit',dict(batchId=bid,scaleType='PHQ9',answers=[0]*9),student,1001)
    check(not get('/consent/latest',student)['agreed'],'S01: assigned task cannot bypass current informed consent')
    request('POST','/consent/agree',token=student);request('POST','/consent/agree',token=other)
    check(get('/consent/latest',student)['version']=='2.0','S01: student agreement uses version 2.0')
    intake=save_intake(student,task,narrative=PRIVATE,duration='DECLINED',impact='DECLINED',helpSeeking='DECLINED')
    check(not intake['shareSummary'] and intake['duration']=='DECLINED','S03: optional private context and refusal to answer do not enable sharing')
    partial=submit(student,bid,'PHQ9',[2,2,2,2,1,1,1,0,1])
    check(not partial['batchComplete'] and partial['safetyConcern'] and partial['reviewRequired'],'S03/S04: one PHQ9 produces partial report with independent safety flag')
    recovered = get(f'/scale/batch/{bid}', student)
    check(recovered['assessmentId'] == partial['id'] and recovered['safetyConcern'] is True,
          'S03/S04: batch recovery retains the saved report and safety flag')
    report=submit(student,bid,'GAD7',[0]*7)
    check(report['batchComplete'] and report['focusDirection']=='DEPRESSION' and report['safetyConcern'],'S04: completed round preserves separate symptom direction and safety concern')
    check(get(f'/assessment/{report["id"]}',student)['id']==report['id'],'S04: student can reopen own persisted complete report')
    for token,code in [(admin,403),(a,403),(other,404)]:request('GET',f'/assessment/{report["id"]}',token=token,code=code)
    check(True,'S04: administrator teacher and other student cannot read the full report')
    second_bid=get(f'/student/tasks/{task}',other)['batchId'];save_intake(other,task)
    gad_only = submit(other, second_bid, 'GAD7', [0] * 7)
    other_result = next(row for row in get(f'/teacher/tasks/{task}/results', a)['records']
                        if row['studentId'] == accounts['student-b']['id'])
    other_batch = get(f'/scale/batch/{second_bid}', other)
    check(all(row['safetyConcern'] is None for row in (gad_only, other_result, other_batch)),
          'S03/S04/T03: batch, student report and teacher result preserve unknown safety without PHQ9')
    submit(other, second_bid, 'PHQ9', [0] * 9)
    rows=get(f'/teacher/tasks/{task}/results',a)['records'];mine=next(row for row in rows if row['studentId']==accounts['student-a']['id'])
    check(not mine['summaryShared'] and mine['duration'] is None and mine['impact'] is None,'T03: default-off sharing hides duration and impact while preserving basic task results')
    check(PRIVATE not in json.dumps(rows,ensure_ascii=False) and all('answers' not in row and 'aiSummary' not in row and 'helpSeeking' not in row for row in rows),'T03: teacher projection excludes narrative answers AI and help choices')
    stats=statistics(a,task)
    check((stats['publishedCount'],stats['visibleCount'],stats['completedCount'],stats['notStartedCount'])==(3,3,2,1),'T06: task statistics agree with two completed students and one unstarted student')
    check(stats['focusCounts']['DEPRESSION']==1 and stats['focusCounts']['BELOW_CUTOFFS']==1 and stats['safetyCounts']['FLAGGED']==1,'T06: task categories and independent safety bucket reflect saved reports')
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':True},student)
    shared=next(row for row in get(f'/teacher/tasks/{task}/results',a)['records'] if row['studentId']==accounts['student-a']['id'])
    check(shared['summaryShared'] and shared['duration']=='DECLINED' and shared['impact']=='DECLINED','T03: explicit per-task sharing preserves declined answers instead of reporting no impact')
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':False},student)
    hidden=next(row for row in get(f'/teacher/tasks/{task}/results',a)['records'] if row['studentId']==accounts['student-a']['id'])
    check(not hidden['summaryShared'] and hidden['impact'] is None,'T03: revocation removes shared context on the next query')
    check(get(f'/assessment/{report["id"]}',student)['intakeSnapshot']==report['intakeSnapshot'],'S04: sharing changes do not rewrite original report context snapshot')
    risk=get('/risk/page',a,taskId=task)['records'][0];rid=risk['id'];basis=evidence(a,rid)
    check(basis['evidenceStatus']=='AVAILABLE' and basis['phq9Score']==12 and basis['gad7Score']==0 and basis['safetyConcern'],'T04: alert evidence uses completed historical source set with independent safety flag')
    check(PRIVATE not in json.dumps(basis,ensure_ascii=False) and 'narrative' not in basis and 'helpSeeking' not in basis,'T04: alert evidence does not disclose private intake or unshared choices')
    review(a,basis,'NEEDS_VERIFICATION','虚构联调：信息仍待核实')
    pending=evidence(a,rid)
    check(pending['status']=='PENDING' and pending['reviewSuggestion']=='NEEDS_VERIFICATION' and statistics(a,task)['pendingRecordCount']==1,'T05/T06: saving needs-verification keeps one pending record and student')
    request('POST',f'/risk/{rid}/review',dict(expectedVersion=basis['reviewVersion'],reviewSuggestion='SUPPORT_PROVIDED',reviewRemark='过期表单'),a,409)
    check(evidence(a,rid)['reviewRemark']=='虚构联调：信息仍待核实','T05: stale review cannot overwrite the saved processing note')
    sid=accounts['student-a']['id']
    request('PUT',f'/admin/classes/{c2}/students/{sid}',dict(expectedClassId=c1),admin)
    request('GET',f'/risk/{rid}/evidence',token=a,code=404)
    check(evidence(b,rid)['status']=='PENDING','A02/T04: current responsible teacher takes over historical pending alert after transfer')
    request('GET',f'/teacher/tasks/{task}/results',token=b,code=404)
    request('GET',f'/teacher/tasks/{task}/statistics',token=b,code=404)
    check(get(f'/teacher/tasks/{task}/results',a)['total']==2 and statistics(a,task)['visibleCount']==2,'T03/T06: old task results exclude transferred student and new teacher gains no old task scope')
    check(get(f'/student/tasks/{task}',student)['batchId']==bid and get(f'/assessment/{report["id"]}',student)['id']==report['id'],'S02/S04: class transfer preserves assigned personal round and full report')
    review(b,evidence(b,rid),'SUPPORT_PROVIDED','虚构联调：已提供支持信息')
    done=evidence(b,rid)
    check(done['status']=='REVIEWED' and done['safetyConcern'],'T05: completion locks processing while retaining saved safety concern')
    request('POST',f'/risk/{rid}/review',dict(expectedVersion=done['reviewVersion'],reviewSuggestion='NEEDS_VERIFICATION',reviewRemark='试图覆盖'),b,409)
    request('PUT',f'/admin/classes/{c1}/students/{sid}',dict(expectedClassId=c2),admin)
    stats=statistics(a,task)
    check(stats['visibleCount']==3 and stats['pendingRecordCount']==0 and stats['safetyCounts']['FLAGGED']==1,'T05/T06: completed alert leaves pending counts while safety bucket persists within current scope')
    # 知识和资源都由真实维护接口发布，再从学生接口检查公开状态。
    material=dict(title='虚构考试压力知识',category='考试压力',manifestations='虚构测试：考试压力与放松主题。',
        assessmentGuide='虚构专业评估说明，仅验证系统联动。',applicability='仅软件测试，不用于实际咨询。',sourceName='虚构验收来源',sourceUrl='https://example.org/test-knowledge')
    knowledge=request('POST','/admin/knowledge',material,admin);kid=knowledge['id']
    check(get('/knowledge/search',student,keyword='考试压力')==[],'A03/S05: new unreviewed knowledge is not public')
    knowledge=request('POST',f'/admin/knowledge/{kid}/review',dict(expectedRevision=knowledge['revision'],reviewerName='虚构专业审核人',reviewedOn=date.today().isoformat(),reviewEvidence='E2E-TEST-ONLY'),admin)
    check(not knowledge['enabled'] and get('/knowledge/search',student,keyword='考试压力')==[],'A03/S05: recording review alone does not publish knowledge')
    knowledge=request('PUT',f'/admin/knowledge/{kid}/status',dict(expectedRevision=knowledge['revision'],enabled=True),admin)
    answer=request('POST','/knowledge/ask',{'content':'考试压力'},student)
    check(len(answer['sources'])==1 and answer['sources'][0]['articleId']==kid and answer['degraded'],'S05: Mock-mode answer cites the explicitly reviewed enabled knowledge')
    request('POST','/chat/send',{'content':PRIVATE},student)
    own_chat=get('/chat/history',student)
    check(any(row['content']==PRIVATE for row in own_chat) and get('/chat/history',other)==[],'S05: supporting chat persists only for the student and does not mix into another account')
    for token in (admin,a,b):request('GET','/chat/history',token=token,code=403)
    knowledge=request('PUT',f'/admin/knowledge/{kid}',dict(material,title='虚构考试压力修订',expectedRevision=knowledge['revision']),admin)
    check(not knowledge['enabled'] and get('/knowledge/search',student,keyword='考试压力')==[],'A03/S05: revising an enabled knowledge entry immediately removes it from student search')
    check(request('POST','/knowledge/ask',{'content':'考试压力'},student)['insufficient'],'S05: no enabled matching version produces insufficient-material result')
    history=get(f'/admin/knowledge/{kid}/versions',admin)
    check(history['total']==2 and history['records'][1]['reviewerName']=='虚构专业审核人','A03: previous professional review stays bound to previous content version')
    knowledge=request('POST',f'/admin/knowledge/{kid}/review',dict(expectedRevision=knowledge['revision'],reviewerName='虚构专业审核人二',reviewedOn=date.today().isoformat(),reviewEvidence='E2E-TEST-V2'),admin)
    request('PUT',f'/admin/knowledge/{kid}/status',dict(expectedRevision=knowledge['revision'],enabled=True),admin)
    resource_body=dict(resourceName='虚构校内联调资源',contact='虚构联调办公室，请勿用于实际求助',description='只验证目录联动，无真实联系方式。')
    resource=request('POST','/admin/resources',resource_body,admin);resource_id=resource['id']
    check(not resource['enabled'] and get('/student/resources',unused)['total']==0,'A04/S06: new resource is disabled and an unconsented student can read empty directory')
    def enable(row):return request('PUT',f'/admin/resources/{row["id"]}/status',dict(expectedRevision=row['revision'],enabled=True,verificationBasis='虚构校内确认 E2E-TEST',verifiedOn=date.today().isoformat()),admin)
    resource=enable(resource)
    public=get('/student/resources',unused)['records'][0]
    check(public['id']==resource_id and set(public)=={'id','resourceName','contact','description','verifiedOn'},'A04/S06: enabled resource uses minimal student projection without consent or internal basis')
    resource=request('PUT',f'/admin/resources/{resource_id}',dict(resource_body,contact='虚构修改后的办公室',expectedRevision=resource['revision']),admin)
    check(not resource['enabled'] and get('/student/resources',unused)['total']==0,'A04/S06: resource edit automatically withdraws it from student directory')
    resource=enable(resource)
    check(get('/student/resources',unused)['records'][0]['contact']=='虚构修改后的办公室','A04/S06: reverified revised resource becomes public with its current contact')
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':True},student)
    request('POST','/consent/withdraw',token=student)
    request('POST','/knowledge/ask',{'content':'考试压力'},student,1001)
    check(get('/student/resources',student)['total']==1,'S01/S05/S06: withdrawn consent blocks knowledge ask while help directory stays available')
    request('POST','/consent/agree',token=student)
    renewed=next(row for row in get(f'/teacher/tasks/{task}/results',a)['records'] if row['studentId']==sid)
    check(not renewed['summaryShared'] and renewed['duration'] is None,'S01/T03: renewed consent does not restore withdrawn task sharing')
    # 新入班学生不补进发布快照；主学生停用再启用不复活旧会话。
    late=create(admin,'student-late','STUDENT');late_token=h.login('student-late',v.ADMIN_PASSWORD)
    request('PUT',f'/admin/classes/{c1}/students/{late["id"]}',dict(expectedClassId=None),admin)
    check(get('/student/tasks',late_token)['total']==0 and statistics(a,task)['publishedCount']==3 and statistics(a,task)['visibleCount']==3,'A02/T02/T06: joining after publication does not expand previous task roster or statistics')
    request('PUT',f'/admin/users/{sid}/status',{'enabled':False},admin)
    request('GET','/auth/me',token=student,code=401)
    request('PUT',f'/admin/users/{sid}/status',{'enabled':True},admin)
    request('GET','/auth/me',token=student,code=401)
    student=h.login('student-a',v.ADMIN_PASSWORD)
    check(get(f'/assessment/{report["id"]}',student)['id']==report['id'],'A01/S04: reenable requires a fresh login and preserves historical report')
    audit=get('/admin/audit-logs',admin,size=50)['records'];audit_text=json.dumps(audit,ensure_ascii=False)
    check(any(row['action']=='创建账号' for row in audit) and any(row['action']=='学生移班' for row in audit) and any(row['action']=='启用求助资源' for row in audit),'A05: actual cross-module management actions are queryable through safe summaries')
    check(all('detail' not in row and 'ip' not in row and row['action'] not in ('发布筛查任务','风险审核','保存待核实记录') for row in audit) and PRIVATE not in audit_text,'A05: real task review and private narrative chat remain excluded from administrator audit projection')
    for token in (student,a,b):request('GET','/admin/audit-logs',token=token,code=403)
    check(True,'A05: both teacher roles and student cannot query administrator audit logs')
    for token in (admin,student):
        request('POST','/teacher/tasks',dict(classId=c1,title='越权',deadline=(datetime.now()+timedelta(days=1)).strftime('%Y-%m-%d %H:%M:%S')),token,403)
    check(True,'T02: administrator and student cannot start screening by direct API')
    browser_tasks=[publish(a,c1,f'浏览器联调任务 {index:02d}') for index in range(1,23)]
    check(get('/student/tasks',student,page=3)['total']==23 and get('/teacher/tasks',a,page=3)['total']==23,'S02/T02: real task list spans three pages for browser pagination verification')
    fixture=dict(taskId=task,classId=c1,secondClassId=c2,studentId=accounts['student-a']['id'],reportId=report['id'],password=v.ADMIN_PASSWORD,
        batchId=bid,browserTaskId=browser_tasks[-1],riskId=rid,knowledgeId=kid,resourceId=resource_id,accounts={name:row['id'] for name,row in accounts.items()},note='虚构隔离验收，无医学有效性或真实资料核实含义')
    (h.RUN/'ui-fixture.json').write_text(json.dumps(fixture,ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
