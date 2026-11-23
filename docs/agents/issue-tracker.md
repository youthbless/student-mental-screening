# GitHub 工单

问题和需求放在 `youthbless/student-mental-screening` 的 GitHub Issues。使用已登录的 `gh`。远程仓库不明确时加 `--repo youthbless/student-mental-screening`。

| 操作 | 命令 |
| --- | --- |
| 创建 | `gh issue create --title "标题" --body-file 正文.md` |
| 查看正文、标签和评论 | `gh issue view <编号> --json number,title,body,labels,comments` |
| 查找 | `gh issue list --state open`，可加 `--label` |
| 评论 | `gh issue comment <编号> --body-file 正文.md` |
| 改标签 | `gh issue edit <编号> --add-label "标签"` 或 `--remove-label` |
| 关闭 | `gh issue close <编号> --comment "结果"` |
| 关联子工单 | `gh issue create --parent <父编号>` 或 `gh issue edit <父编号> --add-sub-issue <子编号>` |

子工单命令不可用时，把子工单加入父工单清单，并在子工单正文写 `Part of #<父编号>`。

**PRs as a request surface: no.** 分诊默认只收 Issue。Issue 与 PR 共用编号，类型不明确时先查 `gh pr view <编号>`。

## Wayfinder

1. 创建带 `wayfinder:map` 的 Issue，正文保留 Notes、Decisions-so-far 和 Fog。
2. 用子工单拆分工作，按需加 `wayfinder:research`、`wayfinder:prototype`、`wayfinder:grilling` 或 `wayfinder:task`。
3. 优先用 GitHub 原生依赖。通过 `repos/{owner}/{repo}/issues/{编号}/dependencies/blocked_by` 加依赖时，`issue_id` 用阻塞工单的数据库 ID。否则在正文写 `Blocked by: #<编号>`。
4. 按地图顺序领取首个未关闭、未受阻且无人认领的工单，用 `gh issue edit <编号> --add-assignee @me`。
5. 完成后评论并关闭，再把上下文链接记进地图的 Decisions-so-far。
