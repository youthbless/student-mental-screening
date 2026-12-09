"""在 verify-end-to-end.py --serve 的隔离预览中检查 UI-R01 至 UI-R04。"""

import argparse
import json
import re
from pathlib import Path

from playwright.sync_api import expect, sync_playwright


BASE = "http://127.0.0.1:15185"


def verify(page, password):
    page.goto(BASE + "/login")
    page.get_by_placeholder("用户名").fill("student-b")
    page.get_by_placeholder("密码", exact=True).fill(password)
    page.get_by_role("button", name="登录").click()
    page.wait_for_url("**/student/tasks")

    results = []
    first_title = page.locator(".el-table__body tbody tr").first.locator("td").first
    expect(first_title).to_contain_text("浏览器联调任务")
    current_page = page.locator(".el-pager .is-active")
    page.locator(".el-pager").get_by_text("2", exact=True).click()
    expect(current_page).to_have_text("2")
    second_page_title = first_title.inner_text()
    refresh = page.get_by_role("button", name="刷新")
    error = page.get_by_text("任务加载失败，请刷新重试。")
    page.route("**/api/student/tasks?*", lambda route: route.abort("internetdisconnected"), times=1)
    with page.expect_event("requestfailed", lambda request: "/api/student/tasks?" in request.url):
        refresh.click()
    expect(error).to_be_visible()
    refresh.click()
    expect(error).to_be_hidden()
    expect(first_title).to_contain_text("浏览器联调任务")
    restored_page = current_page.inner_text()
    restored_title = first_title.inner_text()
    results.append(dict(case="UI-R01", passed=restored_page == "2"
                        and restored_title == second_page_title, error_shown=True,
                        restored_page=restored_page, title=restored_title))

    page.get_by_role("button", name="开始作答").first.click()
    page.get_by_text("我确认已年满", exact=False).click()
    page.get_by_role("button", name="保存并进入量表").click()
    questions = page.locator(".question")
    expect(questions).to_have_count(9)
    task_id = page.url.split("/")[-2]
    task = page.request.get(f"{BASE}/api/student/tasks/{task_id}").json()["data"]
    batch = task["batchId"]
    batch_url = f"{BASE}/api/scale/batch/{batch}"
    submit = page.get_by_role("button", name="提交并生成报告")
    progress = page.get_by_text(re.compile(r"^本轮已完成"))
    accepted = []

    def lose_reply(route):
        response = route.fetch()
        accepted.append(response.json()["code"])
        route.abort("connectionreset")

    for question in questions.all():
        question.locator("label.option").first.click()
    page.route("**/api/scale/submit", lose_reply, times=1)
    with page.expect_event("requestfailed", lambda request: request.url.endswith("/api/scale/submit")):
        submit.click()
    expect(submit).not_to_have_class(re.compile("is-loading"))
    saved = [row["scaleType"] for row in page.request.get(batch_url).json()["data"]["records"]]
    shown_progress = progress.inner_text()
    submit_enabled = submit.is_enabled()
    results.append(dict(case="UI-R02", passed=accepted == [200] and saved == ["PHQ9"]
                        and "1 / 2" in shown_progress and not submit_enabled,
                        server_codes=accepted, saved=saved, progress=shown_progress,
                        submit_enabled=submit_enabled))

    page.reload()
    expect(questions.first).to_be_visible()
    shown_progress = progress.inner_text()
    question_count = questions.count()
    results.append(dict(case="UI-R03", passed="1 / 2" in shown_progress and question_count == 7,
                        progress=shown_progress, visible_questions=question_count))

    for question in questions.all():
        question.locator("label.option").first.click()
    submit.click()
    page.wait_for_url("**/student/report")
    saved = [row["scaleType"] for row in page.request.get(batch_url).json()["data"]["records"]]
    results.append(dict(case="UI-R04", passed=sorted(saved) == ["GAD7", "PHQ9"],
                        path="/student/report", saved=saved))
    return results


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_dir", type=Path, help="跨模块验收输出目录")
    args = parser.parse_args()
    fixture = json.loads((args.run_dir / "ui-fixture.json").read_text(encoding="utf-8"))
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(channel="chrome")
        results = verify(browser.new_page(viewport={"width": 1280, "height": 800}), fixture["password"])
        browser.close()
    result = json.dumps(results, ensure_ascii=False, indent=2)
    (args.run_dir / "screening-recovery.json").write_text(result + "\n", encoding="utf-8")
    print(result)
    return 0 if all(row["passed"] for row in results) else 1


if __name__ == "__main__":
    raise SystemExit(main())
