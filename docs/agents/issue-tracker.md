# 问题跟踪：GitHub

本项目的问题和需求规格记录在 GitHub Issues 中，使用 `gh` 命令行工具操作。仓库是 `youthbless/student-mental-screening`，对应 Git 的 `origin` 远程仓库。命令可能选错远程仓库时，明确指定 `--repo youthbless/student-mental-screening`。使用前需要安装并登录 `gh`。

## 常用操作

- **创建问题**：`gh issue create --title "..." --body "..."`。多行正文使用文件输入，例如 `--body-file <文件路径>`。
- **查看问题**：`gh issue view <编号> --json number,title,body,labels,comments`。
- **列出问题**：`gh issue list --state open --json number,title,body,labels,comments --jq '[.[] | {number, title, body, labels: [.labels[].name], comments: [.comments[].body]}]'`，按需要添加 `--label` 和 `--state` 筛选。
- **建立子问题**：使用 `gh issue create --parent <父问题编号> ...`，或事后使用 `gh issue edit <父问题编号> --add-sub-issue <子问题编号>`（需 `gh` 2.94 及以上）。旧版本可用 `gh api --method POST repos/<仓库所有者>/<仓库名>/issues/<父问题编号>/sub_issues -F sub_issue_id=<子问题数据库ID>`。如无法使用子问题，在子问题正文开头写 `Part of #<父问题编号>`。
- **评论问题**：`gh issue comment <编号> --body "..."`。
- **添加或移除标签**：`gh issue edit <编号> --add-label "..."` 或 `--remove-label "..."`。
- **关闭问题**：`gh issue close <编号> --comment "..."`。

## 是否将外部 PR 作为待分类请求

**PRs as a request surface: no.** 默认不把外部 PR 视为功能请求；如果项目以后需要，可将此标记改为 `yes`。`triage` 技能读取这个标记。

启用后，使用相同标签和状态处理 PR，并使用 `gh pr` 对应操作：

- **查看 PR**：`gh pr view <编号> --comments` 和 `gh pr diff <编号>`。
- **列出待分类的外部 PR**：`gh api --paginate 'repos/{owner}/{repo}/pulls?state=open' --jq '.[] | select(.author_association | IN("OWNER","MEMBER","COLLABORATOR") | not) | {number, title, author: .user.login, author_association, labels: [.labels[].name]}'`。
- **评论、添加或移除标签、关闭**：使用 `gh pr comment`、`gh pr edit --add-label` / `--remove-label`、`gh pr close`。

问题和 PR 共用编号；单独出现的 `#42` 可能是任一类型。可先用 `gh pr view 42` 判断，若不是 PR，再使用 `gh issue view 42`。

## 技能要求发布或读取工单时

- “发布到问题跟踪系统”：创建 GitHub Issue。
- “读取相关工单”：按上面的查看问题命令读取。

## Wayfinder 操作

`wayfinder` 使用一个问题作为地图，以子问题作为工单。

- **地图**：一个标有 `wayfinder:map` 的 Issue，正文包含 Notes、Decisions-so-far 和 Fog；可用 `gh issue create --label wayfinder:map` 创建。
- **子工单**：使用 GitHub 子问题关联地图；如果不可用，则在地图任务列表中添加子工单，并在子工单正文开头写 `Part of #<地图编号>`。类型标签为 `wayfinder:<type>`，其中类型包括 `research`、`prototype`、`grilling`、`task`。领取后将工单指派给执行者。
- **阻塞关系**：优先使用 GitHub 原生问题依赖：`gh api --method POST repos/<仓库所有者>/<仓库名>/issues/<子问题编号>/dependencies/blocked_by -F issue_id=<阻塞问题数据库ID>`。这里使用数据库 ID，而不是问题编号或节点 ID；可通过 `gh api repos/<仓库所有者>/<仓库名>/issues/<编号> --jq .id` 获取。`issue_dependencies_summary.blocked_by` 反映仍未关闭的阻塞项。不可用时，在正文写 `Blocked by: #<编号>, #<编号>`；所有阻塞项关闭后才视为解除阻塞。
- **查找可执行工单**：列出地图下未关闭的子工单，排除仍被阻塞或已被指派的工单，按地图顺序选择第一项。
- **领取**：`gh issue edit <编号> --add-assignee @me`；这是该会话的首次写入。
- **完成**：评论结果并关闭工单，再将上下文引用追加到地图的 Decisions-so-far。
