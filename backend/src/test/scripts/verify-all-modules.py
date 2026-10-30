"""汇总重跑全部既有隔离验收。各子脚本使用独立库，复用端口的三项串行执行。"""
from concurrent.futures import ThreadPoolExecutor,as_completed
from datetime import datetime
from pathlib import Path
import argparse,contextlib,json,os,re,subprocess,sys,threading

ROOT=Path(__file__).resolve().parents[4]
RUN=ROOT/'backend/target/full-acceptance'/datetime.now().strftime('%Y%m%d-%H%M%S')
SCRIPTS=['account-management','class-management','teacher-access','screening-tasks','screening-report',
 'teacher-results','teacher-alerts','teacher-review','task-statistics','knowledge-management','help-resources','audit-logs','knowledge-query']
shared=threading.Lock()

def verify(name):
    gate=shared if name in ('help-resources','audit-logs','knowledge-query') else contextlib.nullcontext()
    with gate:
        print('START '+name,flush=True)
        logfile=RUN/(name+'.log')
        env=dict(os.environ,PYTHONIOENCODING='utf-8')
        with logfile.open('w',encoding='utf-8') as output:
            result=subprocess.run([sys.executable,'-X','utf8',str(Path(__file__).with_name('verify-'+name+'.py'))],cwd=ROOT,
                stdout=output,stderr=subprocess.STDOUT,env=env,creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
        text=logfile.read_text(encoding='utf-8');match=re.search(r'COMPLETED: (\d+) checks\. Artifacts: ([^\r\n]+)',text)
        item={'module':name,'exitCode':result.returncode,'log':str(logfile),'passed':result.returncode==0 and match is not None}
        if match:
            item.update(checks=int(match[1]),evidence=match[2]);assert (Path(match[2])/'result.json').is_file()
        else:item['failureTail']=text[-3500:]
        print(('PASS ' if item['passed'] else 'FAIL ')+name+(' '+str(item.get('checks',''))),flush=True)
        return item

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--retry-failed',type=Path);args=parser.parse_args()
    RUN.mkdir(parents=True,exist_ok=False);items=[];selected=SCRIPTS
    if args.retry_failed:
        previous=json.loads(args.retry_failed.read_text(encoding='utf-8'))
        assert {it['module'] for it in previous['modules']}==set(SCRIPTS),'resume requires complete 13-module result'
        items=[it for it in previous['modules'] if it['passed']]
        for it in items:assert (Path(it['evidence'])/'result.json').is_file()
        selected=[it['module'] for it in previous['modules'] if not it['passed']]
        assert selected,'no failed modules to retry'
        (RUN/'previous-attempt.json').write_text(json.dumps(previous,ensure_ascii=False,indent=2),encoding='utf-8')
    print('SUITE '+str(RUN),flush=True)
    with ThreadPoolExecutor(max_workers=2) as pool:
        for future in as_completed([pool.submit(verify,name) for name in selected]):
            items.append(future.result())
            summary={'modules':sorted(items,key=lambda it:SCRIPTS.index(it['module'])),'passed':sum(it['passed'] for it in items),
                'totalModules':len(SCRIPTS),'totalChecks':sum(it.get('checks',0) for it in items if it['passed']),
                'previousAttempt':str(args.retry_failed) if args.retry_failed else None}
            (RUN/'module-results.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({key:value for key,value in summary.items() if key!='modules'},ensure_ascii=False),flush=True)
    if summary['passed']!=len(SCRIPTS):raise SystemExit(1)

if __name__=='__main__':main()
