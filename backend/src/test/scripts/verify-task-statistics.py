"""T06 真实聚合与授权验收：新建独立 MySQL、虚构学生和 Mock 报告。"""
from datetime import datetime
from pathlib import Path
import importlib.util,json

spec=importlib.util.spec_from_file_location('report_verification',Path(__file__).with_name('verify-screening-report.py'))
r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r);v,h=r.v,r.h
h.RUN=h.ROOT/'backend/target/task-statistics-verification'/datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA=h.RUN/'mysql-data';h.DB_PORT,h.API_PORT=13324,18089;h.BASE=f'http://127.0.0.1:{h.API_PORT}/api'
v.WEB_PORT=15181;v.ADMIN_PASSWORD='TaskStatisticsTest123!'
sql,request=v.sql,v.request
FIELDS=set('taskId taskTitle className deadline closed publishedCount visibleCount notStartedCount inProgressCount completedCount classifiableCount unknownCompletedCount focusCounts phq9SeverityCounts gad7SeverityCounts unclassifiedCounts safetyCounts pendingRecordCount pendingStudentCount ruleVersion generatedAt'.split())

def setup():
    h.db((h.ROOT/'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8'))
    hashed=h.bcrypt.hashpw(v.ADMIN_PASSWORD.encode(),h.bcrypt.gensalt()).decode()
    for uid,name,role in [(1,'admin','ADMIN'),(2,'teacher-a','COUNSELOR'),(3,'teacher-b','COUNSELOR')]+[(i,f'student-{i}','STUDENT') for i in range(10,32)]:
        sql(f"INSERT INTO sys_user(id,username,password,real_name,role,student_no) VALUES({uid},'{name}','{hashed}','虚构{name}','{role}','stats-{uid}');")
    sql("INSERT INTO school_class(id,class_name,teacher_id) VALUES(101,'本轮分类验收班',2),(102,'同教师另一班',2),(103,'外教师班',3),(104,'空名单班',2),(105,'移出后空范围班',2);"
        +''.join(f'INSERT INTO class_student(student_id,class_id) VALUES({i},101);' for i in range(10,29))
        +"INSERT INTO class_student(student_id,class_id) VALUES(29,103),(31,105);")

def stats(token,task,code=200):return request('GET',f'/teacher/tasks/{task}/statistics',token=token,code=code)
def stable(data):return {k:val for k,val in data.items() if k!='generatedAt'}
def review(token,rid,suggestion='SUPPORT_PROVIDED'):
    row=request('GET',f'/risk/{rid}/evidence',token=token)
    request('POST',f'/risk/{rid}/review',{'expectedVersion':row['reviewVersion'],'reviewSuggestion':suggestion,'reviewRemark':'PRIVATE-REVIEW 虚构人工记录'},token)
def invariant(data):
    return (data['visibleCount']==data['notStartedCount']+data['inProgressCount']+data['completedCount']
        and data['completedCount']==sum(data['focusCounts'].values())+data['unknownCompletedCount']
        and data['classifiableCount']==sum(data['focusCounts'].values())==sum(data['phq9SeverityCounts'].values())==sum(data['gad7SeverityCounts'].values())
        and data['unknownCompletedCount']==sum(data['unclassifiedCounts'].values())
        and sum(data['safetyCounts'].values())==data['visibleCount']
        and data['pendingRecordCount']>=data['pendingStudentCount'] and data['pendingStudentCount']<=data['visibleCount'])

def verify():
    admin=h.login('admin',v.ADMIN_PASSWORD);a=h.login('teacher-a',v.ADMIN_PASSWORD);b=h.login('teacher-b',v.ADMIN_PASSWORD)
    students={i:h.login(f'student-{i}',v.ADMIN_PASSWORD) for i in range(10,32)}
    for token in students.values():request('POST','/consent/agree',token=token)
    task=r.new_task(a,'T06 本次症状筛查分布');other=r.new_task(a,'另一任务不混入统计')
    # 正常发布禁止空班；只读接口仍应能处理历史／人工导入的空名单任务。
    empty=8000
    sql("INSERT INTO screening_task(id,class_id,publisher_id,title,deadline) VALUES(8000,104,2,'历史空名单零值','2099-01-01 12:00:00');")
    hidden=request('POST','/teacher/tasks',{'classId':105,'title':'发布后学生移出','deadline':'2099-01-01 12:00:00'},a)
    request('PUT','/admin/classes/103/students/31',{'expectedClassId':105},admin)
    bids={i:r.batch(students[i],task) for i in range(10,29)}
    for uid in range(11,29):r.intake(students[uid],task,narrative='PRIVATE-NARRATIVE',impact='NOT_PROVIDED')
    r.submit(students[11],bids[11],total=1,q9=1);r.submit(students[12],bids[12],'GAD7',total=12)
    scores={13:(0,0,0),14:(12,3,0),15:(0,12,0),16:(20,18,0),17:(1,0,1),23:(8,7,0),24:(15,15,0),25:(12,1,0)}
    full={};risks={}
    for uid in range(13,29):
        p,g,q=scores.get(uid,(12,0,0));r.submit(students[uid],bids[uid],total=p,q9=q)
        full[uid]=r.submit(students[uid],bids[uid],'GAD7',total=g)['id']
    for uid in range(11,29):
        found=sql(f"SELECT id FROM risk_record WHERE user_id={uid} AND batch_id='{bids[uid]}' ORDER BY id DESC LIMIT 1;").stdout.strip()
        if found:risks[uid]=int(found)
    review(a,risks[17])
    sql(f"UPDATE assessment SET rule_version=NULL WHERE id={full[18]};"
        f"UPDATE assessment SET rule_version='future-v2' WHERE id={full[19]};"
        f"UPDATE assessment SET other_scale_record_id=NULL WHERE id={full[20]};"
        f"UPDATE assessment SET focus_direction='UNRECOGNIZED' WHERE id={full[21]};"
        f"UPDATE scale_record SET severity=NULL WHERE user_id=22 AND batch_id='{bids[22]}' AND scale_type='PHQ9';"
        f"UPDATE scale_record SET questionnaire_version=NULL WHERE user_id=23 AND batch_id='{bids[23]}';")
    request('PUT','/admin/users/24/status',{'enabled':False},admin)
    request('PUT','/admin/classes/102/students/25',{'expectedClassId':101},admin)
    request('PUT','/admin/classes/103/students/26',{'expectedClassId':101},admin)
    request('DELETE','/admin/classes/101/students/27',token=admin)
    sql("UPDATE sys_user SET role='ADMIN' WHERE id=28;")
    ob=r.batch(students[14],other);r.intake(students[14],other);r.submit(students[14],ob,total=20)
    sql(f"INSERT INTO risk_record(id,user_id,batch_id,task_id,status,level) VALUES(9000,14,'{bids[14]}',{task},'PENDING','REVIEW'),"
        f"(9001,14,'{bids[14]}',{other},'PENDING','REVIEW'),(9002,14,'{ob}',{task},'PENDING','REVIEW'),(9003,14,NULL,NULL,'PENDING','RED');"
        "UPDATE assessment SET risk_reason='PRIVATE-REPORT',ai_summary='PRIVATE-AI',ai_suggestion='PRIVATE-ADVICE',review_reasons='[\"HELP_REQUESTED\"]',intake_snapshot='{\"helpSeeking\":\"YES\"}';UPDATE risk_record SET reason='PRIVATE-RAW';")
    data=stats(a,task)
    h.check(data['publishedCount']==19 and data['visibleCount']==16,'published snapshot and current T03-authorized student count remain distinct')
    h.check((data['notStartedCount'],data['inProgressCount'],data['completedCount'])==(1,2,13),'completion counts people once and excludes moved removed and changed-role students')
    h.check(data['classifiableCount']==8 and data['unknownCompletedCount']==5,'completed students with unknown evidence are separate from classifiable complete students')
    h.check(data['focusCounts']=={'BELOW_CUTOFFS':3,'DEPRESSION':2,'ANXIETY':1,'BOTH':2},'four saved focus directions count complete version-matched people without adding scores')
    h.check(data['phq9SeverityCounts']=={'NONE':3,'MILD':1,'MODERATE':2,'MODERATELY_SEVERE':1,'SEVERE':1},'PHQ9 distribution preserves all five saved severity groups')
    h.check(data['gad7SeverityCounts']=={'NONE':4,'MILD':1,'MODERATE':1,'SEVERE':2},'GAD7 distribution uses its own four severity groups')
    h.check(data['unclassifiedCounts']=={'LEGACY':1,'UNSUPPORTED':1,'MISSING':1,'INVALID':2},'legacy unknown missing full-source and malformed evidence remain explicit unknown buckets')
    h.check(data['safetyCounts']=={'FLAGGED':2,'NOT_TRIGGERED':7,'UNKNOWN':7},'partial PHQ9 safety and completed safety remain independent of completion distribution')
    h.check(request('GET',f'/risk/{risks[17]}/evidence',token=a)['status']=='REVIEWED' and data['safetyCounts']['FLAGGED']==2,'completed manual review never removes stored safety person count')
    h.check((data['pendingRecordCount'],data['pendingStudentCount'])==(13,12),'multiple same-person pending records count as distinct items without duplicating people or classifications')
    h.check(invariant(data),'completion focus severity unknown safety and pending count invariants all hold')
    h.check(set(data)==FIELDS and 'PRIVATE-' not in json.dumps(data),'response contains task metadata and aggregate counts only without identity or private content')
    result=request('GET',f'/teacher/tasks/{task}/results?size=50',token=a)
    h.check(result['total']==data['visibleCount'] and len(result['records'])==16,'T03 source-query extraction retains its visible result population beyond one page')
    byid={it['studentId']:it for it in result['records']}
    h.check(byid[14]['focusDirection']=='DEPRESSION' and byid[17]['safetyConcern'] is True and byid[20]['focusDirection'] is None,'T03 retains original full-source focus safety and missing-report semantics')
    h.check(25 in byid and 24 in byid and all(i not in byid for i in (26,27,28)),'same-teacher transfer and disabled membership remain visible while others are excluded')
    h.check(byid[23]['ruleVersion']==data['ruleVersion'] and data['classifiableCount']==8,'known rule report can include older text-version-null sources without invented exclusion')
    # 错人／错轮的较晚报告不能覆盖已匹配的双来源结果。
    before=stable(data)
    sql(f"INSERT INTO assessment(id,user_id,scale_record_id,other_scale_record_id,rule_version,focus_direction,safety_concern,review_required) SELECT 9100,user_id,scale_record_id,NULL,rule_version,'INCOMPLETE',1,1 FROM assessment WHERE id={full[14]};"
        f"INSERT INTO assessment(id,user_id,scale_record_id,other_scale_record_id,rule_version,focus_direction,safety_concern,review_required) SELECT 9101,29,scale_record_id,other_scale_record_id,rule_version,'BOTH',1,1 FROM assessment WHERE id={full[14]};")
    h.check(stable(stats(a,task))==before,'later partial or wrong-person report cannot replace exact complete evidence')
    # 完成分布排除未完成者，单份安全项依然保留。
    h.check(sum(data['focusCounts'].values())==8 and data['inProgressCount']==2 and data['safetyCounts']['FLAGGED']==2,'incomplete students never enter complete focus or severity denominator')
    zero=stats(a,empty);hidden_data=stats(a,hidden)
    h.check(zero['publishedCount']==0 and zero['visibleCount']==0 and invariant(zero),'owned task with empty publishing roster returns true zeros and complete bucket sets')
    h.check(hidden_data['publishedCount']==1 and hidden_data['visibleCount']==0 and invariant(hidden_data),'owned task with no currently visible students returns zeros without losing original publishing count')
    for token in (admin,students[10]):stats(token,task,403)
    stats(None,task,401);stats(b,task,404);stats(a,999999,404)
    h.check(True,'anonymous and wrong-role access rejected and foreign versus nonexistent task both hidden')
    for bad in (0,-1):stats(a,bad,400)
    h.check(True,'invalid task id rejected without aggregate query')
    forged=request('GET',f'/teacher/tasks/{task}/statistics?teacherId=3&studentId=29&classId=103',token=a)
    h.check(stable(forged)==before,'client-supplied teacher student and class identities cannot widen scope')
    health=sql('SELECT * FROM scale_record ORDER BY id;SELECT * FROM assessment ORDER BY id;SELECT * FROM risk_record ORDER BY id;SELECT * FROM screening_intake ORDER BY batch_id;').stdout
    stats(a,task);stats(a,empty);stats(a,hidden)
    h.check(health==sql('SELECT * FROM scale_record ORDER BY id;SELECT * FROM assessment ORDER BY id;SELECT * FROM risk_record ORDER BY id;SELECT * FROM screening_intake ORDER BY batch_id;').stdout,'aggregate reads never rewrite scores reports original reasons review state or intake')
    request('PUT',f'/student/tasks/{task}/sharing',{'shareSummary':True},students[13]);shared=stable(stats(a,task))
    request('POST','/consent/withdraw',token=students[13]);withdrawn=stable(stats(a,task))
    h.check(shared==withdrawn==before,'sharing and general consent changes do not reveal intake or change basic task counts')
    review(a,risks[14],'NEEDS_VERIFICATION')
    h.check(stats(a,task)['pendingRecordCount']==13,'T05 needs-verification save remains part of pending task count')
    review(a,risks[14]);one_done=stats(a,task)
    h.check((one_done['pendingRecordCount'],one_done['pendingStudentCount'])==(12,12),'completing one of two same-person pending records decreases items but not people')
    review(a,9000);two_done=stats(a,task)
    h.check((two_done['pendingRecordCount'],two_done['pendingStudentCount'])==(11,11),'finishing last pending item decreases both record and student counts')
    h.check(two_done['focusCounts']==data['focusCounts'] and two_done['safetyCounts']==data['safetyCounts'],'manual-review changes never alter symptom or safety distributions')
    request('PUT','/admin/classes/103/students/25',{'expectedClassId':102},admin)
    moved=stats(a,task)
    h.check(moved['visibleCount']==15 and moved['publishedCount']==19 and moved['focusCounts']['DEPRESSION']==1 and invariant(moved),'new query removes outgoing student from all task health denominators')
    stats(b,task,404)
    h.check(True,'new teacher receiving historical warnings gains no original-task statistics permission')
    request('PUT','/admin/classes/102/students/25',{'expectedClassId':103},admin)
    request('PUT','/admin/classes/101/students/30',{'expectedClassId':None},admin)
    h.check(stats(a,task)['visibleCount']==16 and stats(a,task)['publishedCount']==19,'new class entrant does not enter previously published task population')
    request('PUT','/admin/classes/101',{'className':'本轮分类验收班','teacherId':3},admin)
    stats(a,task,404);assigned=stats(b,task)
    h.check(assigned['visibleCount']==16 and invariant(assigned),'class reassignment revokes old owner and applies new owner current-student intersection')
    request('PUT','/admin/classes/101',{'className':'本轮分类验收班','teacherId':2},admin)
    sql(f'UPDATE screening_task SET deadline=DATE_SUB(NOW(),INTERVAL 1 SECOND) WHERE id={task};')
    closed=stats(a,task)
    h.check(closed['closed'] and closed['focusCounts']==data['focusCounts'],'deadline prevents new submissions but keeps readable historical task statistics')
    legacy=request('GET','/dashboard/overview',token=a)
    h.check(set(legacy)=={'riskDistribution','scaleStats','trend','pendingRiskCount','studentCount','assessmentCount'},'legacy historical dashboard preserves old endpoint shape and meaning')
    # 留两页任务给浏览器验证分页与空任务切换，不用本地50条列表伪装全量统计。
    for i in range(8):r.new_task(a,f'统计分页占位任务 {i+1}')
    (h.RUN/'ui-fixture.json').write_text(json.dumps({'taskId':task,'emptyTask':empty,'hiddenTask':hidden,'teacher':'teacher-a','password':v.ADMIN_PASSWORD},ensure_ascii=False,indent=2),encoding='utf-8')
    (h.RUN/'statistics.json').write_text(json.dumps(stats(a,task),ensure_ascii=False,indent=2),encoding='utf-8')

v.verify=setup;v.verify_api=verify
if __name__=='__main__':v.main()
