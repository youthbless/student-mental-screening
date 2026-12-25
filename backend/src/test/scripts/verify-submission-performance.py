"""在刚启动的 verify-end-to-end.py --serve 隔离环境内运行一次。"""
from concurrent.futures import ThreadPoolExecutor
from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path
from statistics import mean
from threading import Barrier
from time import perf_counter
import json
import sys

spec = spec_from_file_location("acceptance", Path(__file__).with_name("verify-end-to-end.py"))
api = module_from_spec(spec)
spec.loader.exec_module(api)
run = Path(sys.argv[1])
output = run / "submission-performance.json"
if output.exists():
    sys.exit("该目录已有并发结果，请使用新启动的隔离环境。")
fixture = json.loads((run / "ui-fixture.json").read_text(encoding="utf-8"))
if not fixture.get("batchId"):
    sys.exit("旧验收目录缺少批次标识，请重新启动隔离环境。")
password = fixture["password"]
# 每次建库的任务编号可能相同，先核对随机分配的个人批次再创建测试数据。
student = api.h.login("student-a", password)
if api.get(f"/student/tasks/{fixture['taskId']}", student)["batchId"] != fixture["batchId"]:
    sys.exit("目录与当前运行的隔离环境不匹配，已停止。")
admin = api.h.login("admin", password)
teacher = api.h.login("teacher-a", password)
group = api.request("POST", "/admin/classes", {
    "className": "并发验收班", "teacherId": fixture["accounts"]["teacher-a"]
}, admin)["id"]
students = []
for index in range(10):
    name = f"load-{index:02d}"
    student = api.create(admin, name, "STUDENT")
    api.request("PUT", f"/admin/classes/{group}/students/{student['id']}", {"expectedClassId": None}, admin)
    token = api.h.login(name, password)
    api.request("POST", "/consent/agree", token=token)
    students.append(token)

def timed_submit(job):
    token, batch, gate = job
    gate.wait(timeout=15)
    start = perf_counter()
    result = api.submit(token, batch, "PHQ9", [0] * 9)
    elapsed = (perf_counter() - start) * 1000
    assert result["batchComplete"] is False
    return round(elapsed, 2)

results = []
for concurrency in (1, 5, 10):
    samples = []
    with ThreadPoolExecutor(max_workers=concurrency) as pool:
        for turn in range(5):
            task = api.publish(teacher, group, f"并发{concurrency}第{turn+1}轮")
            gate = Barrier(concurrency)
            jobs = []
            for token in students[:concurrency]:
                batch = api.get(f"/student/tasks/{task}", token)["batchId"]
                api.save_intake(token, task)
                jobs.append((token, batch, gate))
            samples.extend(pool.map(timed_submit, jobs))
            for token, batch, _ in jobs:
                records = api.get(f"/scale/batch/{batch}", token)["records"]
                assert [item["scaleType"] for item in records] == ["PHQ9"]
    results.append(dict(concurrency=concurrency, count=len(samples), mean_ms=round(mean(samples), 2),
                        p95_ms=sorted(samples)[(95 * len(samples) - 1) // 100], samples_ms=samples))
    print(results[-1], flush=True)
with output.open("x", encoding="utf-8") as file:
    json.dump(results, file, indent=2)
