# 项目工作交接

项目工作开始前阅读本文件，并结合当前代码、工作区状态和模块文档核实可能变化的信息。每次项目工作结束或暂停时，在末尾追加一条交接：写明日期、完成内容、验证结果、数据影响、未完成事项及下一步；未验证或失败的项目如实标注。不要记录密码、密钥、令牌、个人数据或数据库备份内容。

## 项目与约定

- 用户使用中文；当前目标为本机毕业答辩演示。用户已要求自主连续处理能确认的技术问题，遇到信息不足或需要人工决定时再询问。
- 原始需求附件为 `C:/Users/Kevin/.codex/visualizations/2026/10/13/01a13434-c9d3-7540-aa63-935853c94bd0/usecase-design/index.md`；项目文档与该附件需随相关工作同步。该附件位于工作区外，修改受当前环境权限限制。
- 工作区有大量已有未提交变更和未跟踪文件；先核对现状，保留与本次任务无关的内容。
- 软件功能、医学专业审核和真实部署是不同状态。筛查规则由固定版本引擎决定，模型只做辅助；不得把演示测试写成临床有效性证明。
- 实际项目进度和验收证据以 [README](../README.md)、[整体验收](overall-acceptance.md)、[部署清单](deployment-readiness.md)及相关模块文档为准。专业审核待办见 [审核材料](professional-review-package.md)。

## 交接记录

### 2026-10-28：创建交接文件

- 完成：创建本文件，在项目根目录 `AGENTS.md` 增加读取和追加交接的入口。
- 当前已记录的上一轮结果：登录及注册按直接连接地址限流；后端全量测试 221 项、前端测试 87 项，独立数据库 13 个模块共 505 项及跨模块接口 45 项通过。测试范围和版本以 [整体验收](overall-acceptance.md) 为准；不代表重新验收过全部浏览器流程或真实模型。
- 数据影响：本次只修改文档，没有操作业务数据库。此前本机业务库已迁移 A04，并录入一项四川公共心理援助资源；公开来源和电话接通验证的边界见 [求助资源](modules-admin.md#help-resources)。
- 待办：专业人员尚未审核量表、规则和知识内容；真实热线尚未做电话接通测试；正式部署环境及完整恢复验证尚未确认。旧运行进程可能未加载最新代码，启动状态需现场核查。
- 下一步：根据用户的下一项请求继续，先检查当前工作区和相关文档；完成或暂停后在本文件追加交接。

### 2026-10-28：按当前源码绘制系统架构图

- 完成：新增 [系统架构图](system-architecture.md)，以 Mermaid 展示三角色 Vue 前端、Spring Boot 单体后端的 Controller-Service-Mapper 分层、规则引擎、可切换 LLM 适配、MySQL 及公共支持；补充权限、知识检索、模型边界和代码依据。
- 验证：核对当前路由、依赖、配置、鉴权及代表性业务调用；按当前 `schema.sql` 核对 16 张表。对图与源码关系作静态检查；未重新运行应用、构建或业务测试，未验证真实模型连接及正式部署。
- 数据影响：仅新增架构文档并追加本次交接，没有修改业务代码、配置或业务数据库；保留工作区已有变更和删除。
- 未完成事项：无本次绘图范围内的功能待办；正式部署与专业审核仍按既有文档跟进。
- 下一步：若业务结构变化，更新此图及相应代码依据；答辩或论文可采用图中的现有分层与职责说明。

### 2026-10-28：将架构展示调整为带说明的目录树

- 完成：按用户示例调整 [系统架构文档](system-architecture.md)，以实际前后端目录树作为主要展示，保留分层调用图作为补充；标明各目录职责、Pinia 状态管理及教师复用管理目录页面的情况。
- 验证：重新列出前端源文件与目录、后端 Java 包、资源和测试目录；确认当前没有独立的前端 `assets/`、`components/`，没有按示例虚构目录。省略依赖、构建产物及部分业务类。
- 数据影响：仅更新架构文档与本次交接，未操作业务数据库。
- 未完成事项：无本次目录展示范围内待办；未运行构建或业务测试。
- 下一步：项目目录或职责变化时同步更新目录树。

### 2026-10-28：将架构文档移至桌面

- 完成：按用户要求，将原 `docs/system-architecture.md` 移至 `C:/Users/Kevin/Desktop/system-architecture.md`，保留文件原内容。
- 验证：目标原先无同名文件；移动后桌面文件存在、项目原路径不存在，前后 SHA-256 一致。
- 数据影响：只移动文档并追加交接，未操作业务数据库。
- 未完成事项：无；文档中的相对链接仍按原项目目录编写。
- 下一步：后续编辑架构文档使用桌面路径；如需从桌面直接跳转代码，可再将文档相对链接改为项目绝对路径。

### 2026-10-28：绘制项目架构包图

- 完成：在会话中按实际前端目录模块与 `com.sms` Java 包绘制 Mermaid 包依赖图，区分前端、后端和外部资源，展示主要依赖方向；明确 `RiskEngine` 是 `service` 内的类，`service.llm` 是子包，DTO、VO、Entity 不构成连续执行流水线。
- 验证：重新核对包目录、Java import、前端导入和路由、Axios 请求、规则调用及 LLM 条件实现；图仅保留主要依赖，不是完整 import 清单。未运行构建或业务测试。
- 数据影响：只追加本次交接；没有修改业务代码、业务数据库或桌面架构文档。
- 未完成事项：无本次包图范围内待办。
- 下一步：可按会话中的包和依赖关系在建模工具中重绘；后续包结构变动时重新核对依赖。

### 2026-10-28：依据附件绘制三个用例的模块类图

- 完成：读取桌面 Word 附件中的三个用例规约、BCE 类图和序列图，在会话中绘制按前端、控制器、服务、数据访问和实体划分的三个概念设计类图；新增的接口控制器和 Mapper 为设计细化，不声称与源码类名完全一致。
- 验证：核对三个用例的原图、交互和主要字段，并核对当前任务与复核服务；附件读取前后 SHA-256 一致。未运行应用或测试，未创建 PowerDesigner 原生模型。
- 数据影响：仅追加交接，未修改附件、业务代码或数据库。
- 未完成事项：原规约的草稿续答、任务起始时间等设计与现有实现存在差异，若要作为实现说明需另行对齐。
- 下一步：需要 PowerDesigner 可编辑模型时，可依据本次类图另建独立 OOM 并复核操作、关联及布局。

### 2026-10-28：依据交接重新了解项目

- 完成：阅读交接、整体验收、部署清单、领域模型及相关架构决策，检查工作区状态，并抽查筛查规则、AI 调用及数据库建表；指出 README 的“客观分”“合规”等表述和领域文档旧术语可能引起误解，历史架构文档链接已因移动而失效。
- 验证：前端测试 87 项通过；验收证据文件记录 13 个模块 505 项、跨模块 45 项、教师统计 35 项，属于此前隔离环境结果，并非本次重跑。当前 PATH 未找到 `mvn.cmd`，后端测试未重跑；未重新检查浏览器、真实模型或实际运行服务。此次为项目概览与重点抽查，未逐项审查全部未提交代码。
- 数据影响：仅追加本条交接；未操作业务数据库，未修改业务代码或清理已有变更。
- 未完成事项：后端当前环境测试、完整代码审查、专业审核及真实部署验证仍未完成；保留既有未提交修改、删除和生成文件。
- 下一步：根据用户选择的问题或模块逐项深入，必要时先定位 Maven 并在隔离环境验证；涉及文档调整时核对最新规则和实际用途。

### 2026-10-28：审查当前未提交代码

- 完成：按当前工作区相对 HEAD 的已跟踪修改、删除和未跟踪代码开展规范及规格审查；重点核对认证、跨域、知识问答、求助资源与管理员审计。发现本机跨域默认信任范围、知识问答与聊天共享限流、问答失败标记及模型解析异常日志的风险，具体条件和建议见本次会话；未修改业务代码。
- 验证：前端测试 87 项通过；后端 Maven 测试 221 项通过；前端生产构建成功，仍有大分块提示。沙箱内构建和 Maven 分别遇到路径权限错误和访问拒绝，沙箱外重跑成功。未进行跨源攻击、真实模型或浏览器端到端复现；异常日志内容泄露属于条件性风险，未做运行时复现。
- 数据影响：仅追加本条交接；测试及构建更新本地生成产物，未操作业务数据库。
- 未完成事项：所列问题尚未修复；本次为当前工作区变更审查，不代表全部既有代码无缺陷或通过正式安全、专业审核。
- 下一步：按用户决定逐项处理并验证，优先明确跨域配置及知识问答的限流和失败反馈。

### 2026-10-28：处理代码审查发现

- 完成：默认跨域来源收紧到本机两个 5173 地址；知识问答与聊天独立限流，危机关键词在同意和参数校验后先返回固定提示；问答请求失败不再标为资料不足；豆包响应及异常内容不写入相关失败日志。同步 README、部署及知识问答说明，并更新知识问答隔离验收脚本的限流预期。
- 验证：后端全量测试 223 项通过（含跨域、限流及模拟敏感标记日志测试），前端 87 项通过，前端构建成功，仍有大分块提示；验收脚本语法检查通过，`git diff --check` 通过。未重跑隔离数据库接口验收、真实豆包或浏览器端到端流程。
- 数据影响：未操作业务数据库，无数据库迁移；测试及构建更新本地生成产物。已有环境变量或 `.env` 的 CORS 配置会覆盖新默认值，旧运行进程需重启后才生效。
- 未完成事项：真实部署来源及外部服务日志需现场核验；危机关键词识别仍非完整安全评估，且固定提示仍要求有效同意。
- 下一步：需要使用其他前端端口时显式配置准确来源；如需接口验收，在隔离数据库重跑更新后的知识问答脚本。

### 2026-10-28：按简化原则审视项目

- 完成：按用户更新的防过度防御、入口单次校验、拒绝提前抽象和控制复杂度原则，静态抽查知识问答、资源、日志、任务及筛查相关代码和模块约定；识别请求重复校验、知识问答不可通过界面触发的清空并发保护，以及管理员集合锁等需要权衡的复杂度。具体判断和边界见本次会话。
- 验证：阅读相关 DTO、Controller、Service、前端及测试、领域文档；未运行测试或做概率测量。本次是重点抽查，不代表已逐行覆盖整个项目。
- 数据影响：只追加本条交接，未修改业务代码或数据库。
- 未完成事项：候选简化尚未实施；并发概率没有实际使用数据，资源、知识修订保护涉及既有约定，不能未经核对直接删除。
- 下一步：按用户决定逐模块讨论和简化，选定单一校验边界并同步对应测试与文档；涉及功能或并发语义变化时先说明影响。

### 2026-10-28：简化管理员日志查询校验

- 完成：移除日志查询服务内与 HTTP 请求对象重复的页码、每页数量、操作人 ID 和关键词长度检查，保留入口 `@Valid` 校验及服务内操作白名单、日期范围和顺序判断；更新模块说明，改用 HTTP 绑定测试验证无效请求不进入服务。
- 验证：后端 Maven 全量测试 223 项通过；入口测试覆盖无效分页、账号 ID、关键词以及有效分页。未重新运行隔离数据库验收或前端测试。
- 数据影响：日志查询仍只读，未操作业务数据库，无结构或迁移变化；测试更新本地生成产物。
- 未完成事项：其他模块的重复校验及并发简化候选未处理；直接调用该服务须传入已校验查询对象。
- 下一步：根据用户意愿再选择一个模块处理，不跨模块批量修改。

### 2026-10-28：简化其他模块的入口校验

- 完成：逐项调整知识问答、教师任务发布、求助资源、知识内容管理：移除服务层与 HTTP 请求对象重复的基础字段校验，保留业务规则及权限、修订和并发控制；知识问答界面移除请求中无法通过按钮触发的清空序号保护。同步模块文档和 HTTP 入口测试；模型降级职责未调整。
- 验证：最终后端全量测试 225 项、前端测试 87 项通过，前端构建成功且仍有大分块提示；`git diff --check` 通过。未重跑隔离数据库接口验收、浏览器端到端或真实模型调用。
- 数据影响：未操作业务数据库，无数据库迁移；测试及构建更新本地生成产物。直接调用上述服务需要传入通过入口校验的请求。
- 未完成事项：项目其他未审视的重复校验、模型降级职责及管理员全局锁等候选仍需逐项评估；未宣称全项目简化完成。
- 下一步：按后续需求选择模块，涉及并发或降级语义变更前核对实际场景和影响。

### 2026-10-29：按真实项目结构重画三个用例模块类图

- 完成：重新核对当前前后端目录、三个用例的页面、Controller、Service、Mapper、DTO、VO 与实体，在桌面 `C:/Users/Kevin/Desktop/system-architecture.md` 写入三张 Mermaid UML 类图；保留原目录树和架构总览，补充附件概念与实现对应、图例和源码定位，并修复移动后失效的相对链接。
- 主要修正：复核内容由 `RiskRecord` 保存，不新增复核记录类；固定量表由 `ScaleCatalog` 与 `RiskEngine` 支持；发布名单由 Mapper 直接写入快照表，没有独立名单实体。说明当前无任务开始时间、可选量表方案和服务器作答草稿，避免将附件设计当成已实现功能。
- 验证：静态核对 38 次图中类出现及 118 个成员名称、41 个文件链接；用 Mermaid 11.4.1 成功解析并渲染三张类图及原总览图，查看渲染图并缩短参数展示。桌面写入后与已验证稿 SHA-256 一致；原 DOCX 附件哈希仍为 `98D325E348D7DC647E79717690F20E118F52545826E860E8A035AAA7C3120B1D`。未运行应用或业务测试。
- 数据影响：只更新用户指定的桌面 Markdown 和本条交接；核对脚本、渲染图片及原 Markdown 备份位于本会话 visualization 目录的 `module-diagram-check/`。未改 Word 附件、业务代码、配置或业务数据库，保留工作区已有改动。
- 未完成事项及下一步：本次绘图完成；后续类或依赖变化时同步桌面文档。附件与代码的差异已说明，未据此修改原规约或实现。

### 2026-10-29：用属性表与序列图完善三个用例的类设计

- 完成：更新桌面 `C:/Users/Kevin/Desktop/system-architecture.md`，每个用例按属性定义表、方法设计序列图、消息与方法归属表、类图汇总组织；列出核心属性类型、可见性、含义及注入引用，保留原类图与架构总览。
- 验证：重新查看附件三个原始序列图并对照当前源码，核对题目加载、规则与模型调用、复核版本更新和任务名单快照；新增三张序列图通过 Mermaid 11.4.1 渲染并检查布局。桌面写入与已验证稿哈希一致，原 Word 附件 SHA-256 保持不变。未运行应用或业务测试。
- 数据影响：仅更新桌面 Markdown、会话内生成稿和本条交接；未修改附件、业务源码或数据库。改前 Markdown 已备份到会话 visualization 目录 `module-diagram-check/system-architecture.before-attribute-sequence.md`。
- 未完成事项：无本次文档范围内待办；图展示核心交互，辅助授权和部分响应转发用注释说明，不宣称覆盖全部调用。
- 下一步：实现变化时同步属性表、序列图消息、方法归属和类图汇总。

### 2026-10-29：按源码校正桌面系统架构与类设计文档

- 完成：逐类核对桌面 `C:/Users/Kevin/Desktop/system-architecture.md` 与当前工作区源码，修正 12 处与代码不符或缺失的内容；补入初筛用例的 `batch` 查询链与账号行锁、`REVIEW_CUTOFF` 界值常量、实体与 `AssessmentVO` 的缺失字段；补入复核用例的 `list/page` 与「已复核不可覆盖」约束；补入发布用例的管理员集合锁与教师账号行锁；文末追加「本次核对修订」表说明每处改动的源码依据。
- 验证：静态核对 Controller、Service、Mapper、DTO、VO、实体与三个 Vue 页面；确认 `pom.xml` 版本为 Spring Boot 3.2.5、Java 17、MyBatis-Plus 3.5.5，`schema.sql` 共 16 张表，`llm.provider` 默认 `mock`，前端 5173 代理至后端 8080；7 个 Mermaid 代码块括号与配色结构检查通过，全部 Markdown 表格列数一致。未启动应用、未连接业务数据库、未重跑测试或接口验收，类图未做渲染验证。
- 数据影响：仅修改桌面该 Markdown 并追加本条交接；未改业务代码、配置、数据库或原 Word 附件。
- 未完成事项：类图未用 Mermaid CLI 实际渲染（本机无可用渲染器）；运行时行为、并发锁效果与真实模型调用均未验证。
- 下一步：类或依赖变化时同步该文档；如需渲染确认，可在有 Mermaid CLI 的环境解析三个 classDiagram 与四个 sequence/flowchart。

### 2026-10-29：按三个核心用例新增类设计文档

- 完成：新建 `docs/class-design.md`，从三个核心用例（完成心理状态初筛、复核结果并填写建议、发布筛查任务）出发做类设计：用例抽名词／动词得到候选类，按边界—控制—实体三层归类，给出候选类取舍表、三层类职责表、DTO/VO 说明、三个用例的关键方法前置／后置／异常规约、类间关系与多重性表、设计取舍说明、三层协作总图与实体关系类图、类与源文件对应、论文呈现建议与自查项。
- 主要结论：实体为扁平 `@Data` 类、类间无对象引用；`scale_record`／`assessment`／`risk_record` 三表无外键，外键只在班级、任务、名单快照、补充信息等结构表；名单快照无 Java 实体；复核只保留最近一次，不建复核历史实体。
- 顺带核对：`RiskLevel` 枚举仍为历史红黄绿且仅看板统计使用；`severity` 代码返回 5 档（含 `MODERATELY_SEVERE`）而 `schema.sql` 注释只列 4 档；角色鉴权实际用字符串比较而非 `Role` 枚举。三项已写入文档第 10 节待核实项。
- 引用关系：桌面 `system-architecture.md` 增补一行指向本文档，两份文档分工为「逐用例类图与消息」对「类识别与方法规约」。
- 验证：核对全部相关 Controller、Service、Mapper、DTO、VO、实体、三个 Vue 页面与 `schema.sql`；Markdown 表格列数全部一致，2 个 Mermaid 代码块括号平衡。尝试安装 mermaid 做实际渲染校验，安装超时未完成，故两张类图未做渲染验证。
- 数据影响：仅新增 `docs/class-design.md`、桌面文档增补一行、追加本条交接与同日记忆日志；未改业务代码、配置或数据库。
- 未完成事项：类图渲染校验、并发压测与实际运行验证均未做。
- 下一步：若需交图，可在有 Mermaid CLI 的环境渲染第 7 节两张图；`schema.sql` 中 `severity` 注释建议后续修正为 5 档。

### 2026-10-29：类表改为合并单元格式并补四张模块类图

- 完成：重写 `docs/class-design.md`。类表由 Markdown 表格改为带 `rowspan` 的 HTML 表格（类／属性／类型／说明，类名蓝底白字纵合并，表头深蓝），共 5 张：表 3-1 边界类（3 类 13 行）、表 3-2 控制类注入引用（6 类 26 行）、表 3-3 控制类主要方法（6 类 16 个方法）、表 3-4 实体类属性（9 个实体 53 行）、表 3-5 传输对象（6 类）。新增第 7 节四张类图：7.1／7.2／7.3 为三个核心用例的模块类图，7.4 为由 9 个实体归纳的实体模块类图（账号与班级、任务与筛查、报告与预警、审计四组，含多重性）。
- 结构：保留第 1、2 节类识别与取舍，第 4 节方法规约（Markdown 表）、第 5 节类间关系、第 6 节设计说明、第 8 节源文件映射、第 9 节论文呈现建议、第 10 节待核实项。
- 验证：脚本模拟 HTML 表格网格，5 张表逐行宽度均为 4 列且 rowspan 连续，无越界或断裂；Markdown 表列数全部一致；4 个 Mermaid 代码块花括号平衡（11/11、11/11、12/12、13/13），命名空间统一用 ASCII 以免解析失败。仍未做实际渲染：本机无 mermaid CLI，`npm i mermaid` 一次尝试超时后未重试。
- 数据影响：仅覆盖 `docs/class-design.md` 与追加本条交接、同日记忆日志；未改业务代码、配置或数据库。
- 未完成事项：四张类图未渲染校验；HTML 表格样式依赖支持内联样式的渲染器（Typora／VS Code 预览／Word 粘贴），部分平台会丢弃配色但保留合并结构。
- 下一步：需要交 Word 时，在该表格上右键复制粘贴到 Word，合并单元格与列数会保留，配色按学校模板统一。

### 2026-10-29：整体代码架构走查并重构 RiskEngine 可读性

- 完成：只读走查全部后端 156 个类、前端 27 个文件、`schema.sql`（16 张表）与测试目录，输出架构/可读性/优化三级问题清单；随后按用户确认执行第一项——仅重构 `RiskEngine`，把单个 28 行的 `evaluate` 拆为 `collectFindings`／`isSafetyItemPositive`／`buildReasons`／`focusDirection`／`explain`／`scoreLine`／`scaleLabel`，引入 `Findings` record 与理由码、关注方向常量，补充类与方法级说明。
- 行为保持：公开成员 `VERSION`、`REVIEW_CUTOFF`、`evaluate`、`severity` 签名不变；5 个 `reviewReasons` 码与 4 个 `focusDirection` 值逐字保留（前端 `utils/screening.js` 依赖这些码）；解释文案与拼接顺序不变。
- 验证：在项目外临时目录复制重构前实现，与新实现在 61492 组输入（PHQ-9 分数 0–27 × 第 9 题 0–3 × GAD-7 分数 × 影响/求助选项 × 四种量表组合，另加异常作答、未知量表类型、同类型重复共 4 例）上逐字段比对，最终差异 0。该比对首次运行曾发现文案偏差（把「自报明显生活学习影响」误写为「学习生活」），修正后归零。后端全量测试 225 项通过，`mvn -o -pl backend compile` 与 `git diff --check` 通过；临时目录已删除，改后仅 `RiskEngine.java` 一个文件变更。
- 数据影响：未改数据库、配置、前端或文档（除本条），无迁移；未启动应用、未连接业务数据库、未跑前端测试。
- 未完成事项：走查清单中的其余项均未修改，待用户逐项确认——A1 `ScaleService.submit` 在事务与用户行锁内调用模型（豆包超时 30s）；A2 全局异常统一返回 HTTP 200；A3 前端 router→api→request→router 循环依赖；A4 `RateLimiter` 静态且每请求全表扫描；A5 `DashboardService` 返回 `Map` 而非 VO；A6 `ChatController` 直接返回实体；A7 `allow-circular-references: true` 无实际循环；可读性（两种代码风格并存、`Role` 枚举 28 处未用、分页校验重复 10 处、LIKE 转义重复 9 处）；索引（`audit_log` 除主键零索引、`risk_record` 缺复合索引）；测试缺口（37 个测试类无 `@SpringBootTest`，注解 SQL 零覆盖）。
- 下一步：按用户选择继续第二项（抽 `PageQuery`／`SqlLike`，纯重构）或第三项（加索引，需先备份）；A1 涉及提交时序，动手前确认。


### 2026-10-29：按已通过的用例文档新增《类设计与算法设计》Word 章

- 输入基线：`C:/Users/Kevin/Desktop/毕业设计文档/用例规约、类图、序列图文档.docx`（三个用例的规约、BCE 顺序图与类图，共 9 张图）。只读取，未修改，文件时间戳仍为 10-21。
- 产出：`C:/Users/Kevin/Desktop/毕业设计文档/类设计与算法设计.docx`（24 页、13 张表、1 张图），以及同目录 `图4-1 系统模块类图.png`。
- 结构：4.1 模块类图（表 4-1 模块归属、图 4-1 模块类图、表 4-2 类间关系）；4.2 属性表（表 4-3 参与者、4-4 初筛、4-5 复核、4-6 发布、4-7 实体、4-8 值对象）；4.3 由序列图导出方法（表 4-9 至 4-11 逐条消息对应，表 4-12 按类汇总）；4.4 算法设计（算法 4-1 至 4-8，表 4-13 复杂度）；4.5 与已通过文档的对应关系。
- 关键约定：消息→方法五条规则（消息名即方法名、括号即参数、虚线即返回、自调用即私有、alt 反馈即显示结果）；同名不同参处理为重载（获取方案、显示复核信息、获取报告）；数据访问方法按"定义变量→连接数据库→数据处理→断开连接"四步写，并说明 MyBatis 下②④由框架承担。
- 图：用 PIL 绘制模块类图（3 个业务模块 + 数据实体模块 + 2 个参与者，四色原型配色），画布 2440×1400，插入文档时缩放到 16cm，字号 46px 以保证缩到 16cm 后仍可读。
- 校验：Word COM 导出 PDF 后逐页目视检查 5 轮，修正了列宽（tblLayout=fixed + gridCol/tcW）、首行跨页重复（tblHeader）、行不拆页（cantSplit）、图宽（16cm）；确认合并单元格（类名纵向合并）在 docx 中生效。
- 数据影响：新增桌面两份文件；未改业务代码、配置与数据库；未改动原附件。
- 未完成：未逐字校对全文（仅抽页检查）；文档无封面、目录与页码（按章节片段交付，合入论文时由模板统一）。

### 2026-10-29：抽 PageParams／SqlLike 收敛分页校验与 LIKE 转义（重构第二项）

- 完成：新增 `common/PageParams.java`（`validate(page, size)`，页码≥1、每页 1–50）与 `common/SqlLike.java`（`escape(value)` 转义 `\ % _`、`contains(keyword)` 生成 `%kw%`）。13 处分页校验收敛到 `PageParams.validate`，9 处 LIKE 转义收敛到 `SqlLike`；删除 `validatePage`／`pageSize`／`escapeLike` 三个私有薄壳与各 Service 内联实现，`AdminClassService`、`TeacherClassService`、`TeacherTaskResultService` 不再需要的 `StringUtils` import 一并移除。
- 有意保留三处差异：`ChatController.history` 是静默钳制（非法值回落到 page=1／size=20）而非报错；`AdminUserService.list` 把分页与关键字长度合并成一条提示，且关键字上限为 50 字（其余为 80）；`AssessmentService.list` 使用另一套文案。三者文案或语义与其他处不同，改动即行为变更，已在 `PageParams` 类注释中写明原因。
- 验证：在项目外临时目录复刻重构前 4 种表达式（`isBlank` 版、`hasText` 版、`StudentKnowledgeService` 的 `isEmpty` 版、`escape` 裸值版）与分页判断，与新实现在 99 个用例（39 个关键字输入 × 4 种形态 + 6×10 组 page/size）上逐值比对，最终差异 0。首次比对发现一处真实差异：`String.trim()` 不去除全角空格 `U+3000`，而 `StringUtils.hasText` 视为空白，故 `StudentKnowledgeService` 改回 `isEmpty` 判空、仅复用 `SqlLike.escape`，并在该行加注释说明，避免后续被顺手统一成行为变更。后端全量测试 225 项通过，`mvn -o -pl backend compile` 通过。
- 数据影响：新增 2 个类、修改 10 个 Service；未改数据库、配置、前端或接口契约，无迁移。前端直接展示后端 `message`，文案已逐字保留。
- 未完成事项：走查清单其余项未动——A1 `ScaleService.submit` 在事务与行锁内调用模型；A2 全局异常统一 HTTP 200；A3 前端 router→api→request→router 循环依赖；A4 `RateLimiter` 静态且每请求全表扫描；A5 `DashboardService` 返回 `Map`；A6 `ChatController` 返回实体；A7 `allow-circular-references: true`；`Role` 枚举 28 处未用；索引缺失；无 `@SpringBootTest`。
- 下一步：第三项加索引（`audit_log` 的 `(user_id, created_at)`、`(created_at)`，`risk_record` 的 `(task_id, user_id, batch_id, status)`）需先备份库；`Role` 枚举替换与前端循环依赖可另开一轮。

### 2026-10-29：产出列表查询索引迁移（第三项，DDL 待用户执行）

- 完成：新增 `db/migrations/20261029_list_indexes.sql`，同步更新 `schema.sql` 两处表定义。`audit_log` 从仅主键补两条二级索引：`idx_audit_user_time (user_id, created_at)`（管理端按操作者过滤+时间倒序）、`idx_audit_time (created_at)`（无操作者时免 filesort）；`risk_record` 用 `idx_risk_user_task_batch_status (user_id, task_id, batch_id, status)` 替换单列 `idx_risk_user`——前缀 user_id 继续服务教师预警列表 JOIN 与看板计数，四列全等值命中统计待办子查询（每任务-学生一次的 pending_count）。
- 设计依据（逐条 SQL 核实过）：不建 audit_log 的 action 索引，因 `WHERE BINARY l.action IN (...)` 前缀使索引失效，且 IN 的 25 种动作覆盖全部取值、选择性为零；risk_record 前导列选 user_id 而非 task_id，因 `RiskRecordMapper.EVIDENCE_QUERY` 从 class_student 侧按 `r.user_id` 关联，task_id 前导会使单列场景无法复用复合索引。未动的表：`assessment`（idx_assessment_user 覆盖每学生子查询）、`scale_record`（uk_scale_batch_type 已覆盖三列关联）、`screening_task_student`（主键已覆盖）。
- 状态：**迁移脚本已产出但未对任何数据库执行**。本机 MySQL 在 3306 运行，连接密码走 `${DB_PASSWORD}` 环境变量，无凭据亦不应代执行；执行步骤（备份→执行→SHOW INDEX 验证）写在迁移文件注释里。schema.sql 仅影响新装库，已有库必须走迁移文件。
- 数据影响：仅新增 1 个 SQL 文件、修改 schema.sql 两处；未连接数据库、未执行 DDL、未改 Java 代码。
- 已知后续优化（未做）：`AuditLogMapper` 的 `DATE(l.created_at) >= ?` 不可走索引范围扫描，需改写为 `l.created_at >= ?` 才能吃满新索引，属 SQL 行为改写，另行确认；`WHERE BINARY l.action` 同理。
- 下一步：用户备份后自行执行迁移并 SHOW INDEX 验证；之后可继续走查清单其余项（A1 事务内调模型、A3 前端循环依赖、Role 枚举统一等）。

### 2026-10-29：索引迁移已在本地库执行并验证

- 执行：用户确认后，用 `.env` 中的本地开发库凭据（root，未写入任何文档）连接本机 MySQL 8.0，先 mysqldump 全库备份至 `backend/target/index-backup-20261029/student_mental_before_indexes.sql`（16 张表、以 `-- Dump completed` 结尾，stderr 为空），再执行 `db/migrations/20261029_list_indexes.sql`，exit=0。
- 迁移前基线与 `schema.sql` 一致：`audit_log` 仅 PRIMARY（39 行）、`risk_record` 仅 PRIMARY+idx_risk_user（1 行）。迁移后 SHOW INDEX 确认：`idx_audit_user_time (user_id, created_at)`、`idx_audit_time (created_at)`、`idx_risk_user_task_batch_status (user_id, task_id, batch_id, status)` 全部到位，`idx_risk_user` 已按计划移除。
- EXPLAIN 冒烟：审计日志"按操作者+时间倒序"查询走 `idx_audit_user_time` 且 `Extra=Backward index scan`（免 filesort）；待办统计子查询走 `idx_risk_user_task_batch_status`。四表行数（audit_log 39 / risk_record 1 / assessment 7 / sys_user 3）迁移前后一致，无数据变化。
- 说明：本地库数据量小（39/1 行），性能收益在此量级无感知，索引设计针对的是演示数据增长后（千行级审计日志、多班预警）的查询路径；EXPLAIN 已证明索引被优化器实际采用。未启动应用（索引对 Java 代码透明，MySQL 层已验证）。
- 回滚方式：恢复用 `backend/target/index-backup-20261029/student_mental_before_indexes.sql`；仅回退索引也可执行反向 ALTER（DROP 三索引、重建 idx_risk_user），迁移文件注释中已说明重复执行会报 1061。

### 2026-10-29：打断前端 router→api→request→router 循环依赖（A3）

- 完成：新增 `frontend/src/utils/authSession.js`，把导航守卫的用户缓存（原 router 内 `authCache` 变量）与 401 统一处理（原 request.js 内散落的 removeItem+clearAuthCache+push）下沉为零依赖模块；router 初始化后经 `setLoginRedirect(() => router.push('/login'))` 注入跳转实现，request.js 改调 `handleUnauthorized()`，store/user.js 的 `clearAuthCache` 改从本模块导入。router 的 `clearAuthCache` 导出删除。
- 依赖图：原 `router→api→request→router` 三角环拆为全部单向：`router→api→request→authSession`、`router→authSession`；源码中 `from '@/router'` 引用清零（业务跳转均走 `useRouter()`，不依赖 router 单例）。
- 测试同步：workflows.test.js 两处 stub 由 `'@/router'` 改为 `'@/utils/authSession'`——request.js 独立测试的 link 分支提供 `handleUnauthorized`；loadScript 的模块表用闭包实现真实缓存语义（getCachedUser/setCachedUser 可变状态、`options.clearAuthCache` 注入保留，771 行 logout 计数断言不变），`'@/router'` 桩删除，若有遗漏会因"未配置的模块"立即暴露。
- 验证：`npm test` 87 项全部通过（0 fail）；`npm run build` 成功（2264 模块，无 circular 警告）；grep 确认回边为零。
- 行为保持：401 时"清 sms_user → 清守卫缓存 → 跳 /login → 弹错误消息 → reject"顺序不变；守卫"null 时请求 /auth/me、catch 时清缓存回登录"不变；跳转仍是 SPA 内 router.push（未退化为整页跳转）。
- 数据影响：前端 4 个源文件 + 1 个测试文件；后端、数据库、配置未动。

### 2026-10-29：按序完成走查清单剩余六项（A7/A6/DATE/Role/A2/A1）

- **A7 循环依赖开关**：删 `application.yml` 的 `allow-circular-references: true`。225 项测试通过后，再打包 `java -jar` 实测容器启动——首次因 63685 端口被开发实例占用失败，换 `SERVER_PORT=18080` 后 `Started SmsApplication in 5.722s`，Bean 创建阶段无 `BeanCurrentlyInCreation`，实证开关可安全移除（单测全 Mockito 不启容器，仅跑测试不足以证明这一点）。
- **A6 ChatMessageVO**：新增 `vo/ChatMessageVO`（id/role/content/createdAt），`ChatController.history` 改为流式映射，不再下发 `userId`。前端 Chat.vue 只消费 id/role/content，契约无感。
- **DATE() 改写**：`AuditLogMapper` 日期过滤从 `DATE(l.created_at) >= ?` 改为 `l.created_at >= ?` / `l.created_at <= CONCAT(?, ' 23:59:59')`。**未用 `+1 天` 开区间方案**：实测 `DATE_ADD('9999-12-31', INTERVAL 1 DAY)` 溢出返回 NULL，会把脚本断言的"9999-12-31 上界含 38 行"全部过滤掉；CONCAT 方案无溢出。本地库 4 组边界（含 9999 上界）新旧写法计数全部一致；EXPLAIN 显示日期条件进入 `idx_audit_user_time` 索引扫描。
- **Role 枚举统一**：`Role` 增加 `matches(String)`（null 语义与字符串 equals 一致）；Java 逻辑里 11 处 `"STUDENT"/"COUNSELOR"` 字面量替换为 `Role.X.matches(...)`，`AdminUserService` 的 `List.of(...).contains(...)` 改为 `Arrays.stream(Role.values()).noneMatch(...)`。注解里的 17 处与 SQL 字符串里的 8 处按约束保留（注解需编译期常量、SQL 文本无法引用枚举）。
- **A2 HTTP 状态码**：`GlobalExceptionHandler` 改为 `ResponseEntity<Result<Void>>`，code 落在 400-599 映射对应 HTTP 状态（401/403/404/400/500），业务码 1001 起与 200 保持 HTTP 200（业务拒绝不等于传输失败，body.code 仍是业务结论）；`AuthInterceptor` 无需改动（统一抛 BizException）。前端 `request.js` 错误分支配套：401 触发 `handleUnauthorized`，有后端 message 则原样展示，503/网络异常兜底不变；成功分支 401 处理保留为双保险。启动实测：无 token → HTTP 401（原 200）、错误密码 → HTTP 200 + code 1003、body 结构不变。Python 验证脚本断言的是 body.code（`api()` 捕获 HTTPError 也读 body），不受影响。前端测试新增 401/400 路径断言。
- **A1 LLM 移出事务与行锁**：`ScaleService.submit` 拆为两段——事务 A（`TransactionTemplate` 编程式事务，READ_COMMITTED 口径不变）：校验、FOR UPDATE 行锁、规则判定、落库 scale_record/assessment/risk_record，AI 字段先写兜底模板；事务 A 提交、锁释放后调 LLM，再按主键单条 UPDATE 补写真实摘要建议（并同步内存对象供 VO 返回）。不用 self-injection（会在删掉 A7 开关后构成自我循环引用），不用 `+1` 事务模板。安全线索场景不调模型的逻辑、重复提交防护（行锁+唯一键）、review_version 乐观锁口径全部保留。**语义改进需知**：拆分前豆包挂掉会回滚整个提交（学生看到失败）；现在提交成功、AI 显示兜底文本——与 `LlmService` 内部失败的既有降级口径一致。并发正确性：两份量表并发提交时第二份在事务 A 内即可看到第一份已提交的作答（行锁串行化范围覆盖判定所需读取），合并评估不受拆分影响。
- **测试**：`ScaleServiceTest` 构造改传透传 `TransactionTemplate`（匿名子类直执行 callback，不起 Spring 事务），`initTables` 补 `Assessment.class`（LambdaUpdateWrapper 需要 TableInfo 缓存）。最终后端 225 项、前端 87 项全部通过；`java -jar` 启动冒烟 `Started SmsApplication in 5.943s`。
- 数据影响：未动数据库结构（本轮仅查询验证）；未向业务表写入任何数据；改动均为代码与配置。
- 走查清单至此全部闭环（A1-A7 + Role + DATE + 索引 + 前两项重构）。

### 2026-10-29：新增 utils 包，工具类从 common 归位（包结构调整）

- 完成：新建 `com.sms.utils` 包，4 个纯工具类迁入：`SqlLike`、`PageParams`（原在 `common`，上轮重构时因尚无 utils 包而暂放 common）、`DesensitizeUtil`（原在 `common`）、`EncryptionUtil`（原孤悬在 `common/security/` 子包，该子包随之删除）。`security/` 包保留未动——AuthInterceptor/JwtUtil/UserContext/RequireRole/RateLimiter 是同一关注点，拆散到 config/utils 会破坏鉴权链路的可发现性。
- 分工口径（写给后续维护者）：common = 项目契约（Result/ResultCode/BizException/枚举/领域常量 ScaleCatalog、AdminAuditActions、AOP 审计），改动即改契约；utils = 与业务无关的通用零件（删掉业务上下文仍成立），换个项目可原样搬走。判别法：问"该类是否依赖任何业务口径"——PageParams.validate 的 1–50 口径虽是全项目统一约定，但校验本身是纯数值判断，属工具。
- 影响：13 个主代码文件 + 1 个测试文件的 import 更新（其中 4 个通配 `com.sms.common.*` 的文件补显式 `com.sms.utils.*` 导入）；纯包移动，零行为变更，无数据库/配置/接口契约改动。
- 验证：后端全量测试 225 项通过（BUILD SUCCESS）；`java -jar` 启动冒烟 `Started SmsApplication in 6.016s`；grep 确认旧包引用（含 `com.sms.common.security`）残留为零。README/ADR 未引用受影响路径，无需同步。

### 2026-10-29：文档同步包结构调整（README + 桌面架构文档）

- 完成：① README「目录结构」下新增「后端包结构（com.sms）」小节，以表格列出 10 个包的职责，并写明 common 与 utils 的分工口径（common=契约改动即改接口行为，utils=删掉业务上下文仍成立的通用零件）。② 桌面 `system-architecture.md` 三处同步：包树中 common 注释去掉"加密脱敏"、新增 utils 行、EncryptionUtil 类路径由 `common/security` 改为 `utils`；修改前已备份到 `/tmp/system-architecture-backup-20261029.md` 并核对 SHA-256 一致。
- 有意不改：`docs/history/early-fixes.md`（原 `docs/post-fix-review.md`）中 `common/security/EncryptionUtil.java` 是 2026-09-28 历史审视报告的新增文件清单，当时路径属实，该文档文首已有历史记录说明，按"历史记录不重写"惯例保留；`docs/agent.md` 历史交接条目同理不改。
- 验证：全仓库文档 grep 过时引用仅剩上述历史记录一处（有意保留）；README/桌面文档修改后均人工复核渲染结构。

### 2026-10-29：整理项目结构图

- 完成：依据当前工作区的前端、后端、资源、测试和文档目录，在会话中提供可编辑的 Mermaid 项目结构图。
- 验证：检查实际目录及工作区状态；图为目录概览，省略依赖、构建产物和具体业务文件。未运行应用或测试。
- 数据影响：仅追加本条交接；未修改业务代码、配置或数据库。
- 未完成事项及下一步：本次结构图已完成；目录变更后可按实际结构更新。

### 2026-10-29：将项目结构图调整为带职责注释的目录树

- 完成：按用户提供的文本目录树样式，在会话中重新整理前端、后端、测试及文档结构，使用实际目录与代表性类名。
- 验证：核对前端入口和 Pinia 依赖、后端包目录、资源文件、认证控制器及 UserMapper；当前使用 mapper 数据访问包，未将示例中的 assets、components、repository、service/impl 或 XML 映射目录当作已有结构。未运行应用或业务测试。
- 数据影响：仅追加本条交接；未修改业务代码、配置、数据库或桌面文档。
- 未完成事项及下一步：本次格式调整完成；目录树省略多数业务文件及生成产物，后续随目录变化同步。

### 2026-10-30：核对系统架构包图

- 完成：对照当前后端包目录及控制器、服务、鉴权、Mapper、DTO、VO 源码，评估用户提供的包图依赖关系和范围。
- 验证：核对典型类的实际引用；未启动应用或运行测试。
- 数据影响：仅追加本条交接；未修改业务代码、配置或数据库。
- 未完成事项及下一步：如需绘制完整系统架构包图，可补充前端与外部系统，并按展示范围选择依赖关系。

### 2026-10-30：提供系统架构包图绘制方案

- 完成：根据现有前后端目录及主要依赖，提供可编辑 Mermaid 包图和 PowerDesigner 绘制说明，区分包依赖与跨系统交互。
- 验证：核对前端包目录、接口封装及路由引用，后端主要依赖与 LLM 服务；未运行应用或测试。
- 数据影响：仅追加本条交接；未修改业务代码、配置或数据库。
- 未完成事项及下一步：图为主要依赖的简化表示，正式绘制时可根据版面调整布局。

### 2026-10-30：简化系统架构包图

- 完成：按用户要求在会话中提供精简架构包图，只展示前端、后端核心包和主要关系。
- 验证：沿用本次会话已核对的实际包结构及引用；未运行应用或测试。
- 数据影响：仅追加本条交接；未修改业务代码、配置或数据库。
- 下一步：可按图在 PowerDesigner 中绘制并调整布局。

### 2026-10-30：审查当前全部未提交修改

- 完成：以 HEAD 为基线审查已跟踪变更、删除及未跟踪文件，分别核对项目规范和相关需求；发现量表提交后 AI 文本补写失败会造成已提交却返回失败、管理页面 HTTP 冲突的持久提示丢失中文指引，以及 ADR 中事务描述过期。未修改业务代码。
- 验证：前端 87 项测试通过；前端构建沙箱内因 realpath EPERM 失败，沙箱外构建通过；后端 Maven 测试沙箱内启动受限，沙箱外通过；git diff --check 通过。未进行真实模型、浏览器端到端或独立数据库故障注入验证。
- 数据影响：仅追加本条交接；未操作业务数据库。
- 未完成事项及下一步：按用户决定逐项修复审查发现，特别验证提交后补写失败和 HTTP 409 提示路径。

### 2026-10-30：修复筛查提交后的 AI 补写失败

- 完成：筛查落库事务提交后，AI 文本补写发生数据库异常时返回原兜底报告，避免已提交作答却被告知提交失败；日志不记录数据库异常正文。更新 ADR 的事务范围描述，新增补写异常的服务单测。
- 验证：沙箱外运行后端全量 Maven 测试通过；本次修改文件 git diff --check 通过。单测使用模拟 Mapper，未进行真实数据库故障注入或浏览器端到端验证。
- 数据影响：未操作业务数据库、未修改数据库结构；已有数据保持原状。
- 未完成事项及下一步：管理页面 HTTP 409 持久提示问题尚未修复；待用户确认下一模块后处理。

### 2026-10-30：修复 HTTP 错误的表单提示

- 完成：前端请求拦截器将后端错误消息写入原 Axios 错误对象后继续抛出，使资源、知识等表单可持续展示中文处理指引；无后端消息时使用已有中文兜底。保留原错误对象和响应信息，401 会话清理不变。
- 验证：前端 87 项测试通过，包含 HTTP 409 消息、原错误对象和网络故障兜底断言；沙箱外前端构建通过，修改文件 git diff --check 通过。未执行浏览器端到端验证。
- 数据影响：未修改后端或数据库，未操作业务数据。
- 未完成事项及下一步：本次审查提出的两项行为问题及 ADR 过期描述均已处理；如需进一步验证，可在浏览器中实际触发版本冲突。

### 2026-10-30：提交当前项目版本

- 完成：整理当前项目源码、测试、迁移和文档，准备提交并推送至 GitHub origin 的 master；本机临时预览、缓存和验收输出不纳入版本。
- 验证：提交前核对工作区和远程；此前本版本后端 226 项测试、前端 87 项测试及前端构建通过。未在本次重复运行数据库、浏览器或真实模型验证。
- 数据影响：未操作业务数据库；Git 提交和推送不执行数据库迁移。
- 未完成事项及下一步：推送结果以 Git 远程实际状态为准；浏览器端到端及真实数据库故障注入尚未验证。

### 2026-11-02：ADR-004 标明被取代，补总架构图，教师页迁出 admin

- 完成：ADR-004 状态改为已被 ADR-013 与 `RiskEngine`（`screening-demo-20261016-v1`）取代，红黄绿原文保留，文首加醒目 supersession；总结表同步。ADR-001、ADR-002 各加一句说明，不改原决定正文：RED 举例属历史颜色，对话不进预警。新增 `docs/architecture-overview.md`，Mermaid 画出教师发任务 → 学生同意/量表 → RiskEngine → assessment/risk_record → 教师复核，以及 LlmService 报告文案、共情聊天、知识问答不进预警、不覆盖规则。README 开篇与筛查规则、`docs/class-design.md` 的风险分级取舍、答辩问答和待核实项各改一句，指向 ADR-013；类与源文件路径改为 `views/teacher/RiskList.vue`。
- 完成：`Dashboard.vue`、`RiskList.vue` 从 `frontend/src/views/admin/` 迁到 `frontend/src/views/teacher/`。`router/index.js` 的教师路由改为新路径；管理员路由仍指向 `views/admin` 下的账号、班级、知识、资源、日志。`/admin/dashboard`、`/admin/risks` 重定向保留。测试里的加载路径和 `api/index.js` 注释一并更新。未改页面模板、接口或权限。
- 验证：前端测试 87 项通过；`npm run build` 成功（2264 模块，仍有大分块提示），产物含独立的 Dashboard、RiskList 分块。路由文件中的 18 个页面路径均存在。总架构图 Mermaid 经 mermaid 11.4.1 `parse` 通过。未启动浏览器，未连接业务库，未跑后端测试；页面行为未改，只核对目录与打包能否解析。
- 数据影响：无数据库、无配置、无 RiskEngine / ScaleService 改动。`frontend/node_modules` 与 `frontend/dist` 为本地安装和构建产物，不入库。`docs/history/reviews-2026-09.md` 的前端审查一节（原 `code-review-frontend.md`）仍引用 2026-09-30 审查时的 `views/admin` 路径，按历史记录保留。
- 未完成事项：未做浏览器端到端点击；未重跑后端测试。
- 下一步：合并后若目录再变，同步总架构说明第 4 节与类设计源文件表。

### 2026-11-02：删除已提交文档中的真实密钥

- 完成：`docs/history/reviews-2026-09.md` 的安全检查一节（原 `security-check.md`）里 2026-09-30 检查记下的数据库密码、JWT 签名密钥、加密种子和豆包 API Key 已改为 `<REDACTED>`，并写明这些值必须视为已泄露、必须轮换；旧 `ENCRYPTION_KEY` 下的数据需要重新加密或另行规划恢复。`docs/history/reviews-2026-09.md` 的修复报告一节（原 `FIX-REPORT.md`）里重复写出的数据库密码原值已删除。全库检索后，这四项真实取值没有出现在其他已跟踪的 Markdown、配置或注释中。`.env.example` 仍只有空占位。`.gitignore` 在原有 `.env`、`.env.local`、`.env.production` 之外，补上 `.env.*`（仍跟踪 `.env.example`）、常见私钥与证书文件名、凭据文件，以及 Spring 的 `application-local.yml`。
- 验证：按环境变量赋值、方舟 Key 形态和长随机串扫描已跟踪文本，确认这四项原值不再出现；`git check-ignore` 确认 `.env` 及常见变体被忽略，`.env.example` 仍可跟踪。未运行应用或测试，未连接数据库，未轮换任何密钥。
- 数据影响：只改文档和 `.gitignore`。历史提交里仍可能保留旧取值，所以轮换必须由环境负责人完成。本次没有连接数据库，也没有重新加密已有数据。
- 未完成事项：`DB_PASSWORD`、`JWT_SECRET`、`ENCRYPTION_KEY`、`DOUBAO_API_KEY` 的轮换，以及旧密文的重新加密或恢复方案，均未执行。
- 下一步：合并后由负责人轮换上述四项，并处理依赖旧加密种子的数据。

### 2026-11-02：四项加固（危机拦截、会话失效、字段加密、注册与 CI）

- 完成：共情聊天在调用模型前复用知识问答的危机关键词，命中后保存固定安全提示并跳过模型，不创建教师预警。登录响应不再带 JWT；登出按相同 Path、Secure、HttpOnly、SameSite 清除 Cookie，并递增 tokenVersion。量表作答和评估 AI 摘要/建议用现有 AES-GCM 加密，密文绑定用户 ID；版本前缀选择密钥，v1 仍是 ENCRYPTION_KEY。无版本前缀的旧明文仍可读。学生自助注册默认关闭，可用 SMS_REGISTRATION_ENABLED 打开。新增 GitHub Actions，跑后端测试、前端测试和前端构建。未改 RiskEngine 计分，也未把模型调用放回量表提交事务。
- 验证：后端 Maven 测试 238 项通过；前端测试 89 项通过；前端生产构建成功，仍有既有大分块提示。未启动浏览器，未连接业务库，未调用真实模型。
- 数据影响：没有执行数据库迁移，也没有改业务库。新提交的作答和 AI 文本会写成密文；已有明文行保持原样，读取时仍按明文处理。已有 v1 密文不重写。
- 未完成事项：规则说明、补充信息快照里的选项码、教师复核备注仍是明文。旧聊天和补充信息密文没有用户绑定，新写入才绑定。共情危机命中不生成教师待办。浏览器里实际登录、注册开关和聊天拦截未点击验证。
- 下一步：合并后由环境负责人按 PR 说明轮换加密种子：保留现有 ENCRYPTION_KEY 作为 v1，新种子只放入 ENCRYPTION_KEY_V2，不要把种子写入仓库。

### 2026-11-02：把四项加固合入已涂销密钥的 master

- 完成：`docs/agent.md` 是与 master 的唯一冲突。两边交接都保留：先记密钥涂销，再记四项加固。`.gitignore`、`docs/history/reviews-2026-09.md` 的安全检查一节（原 `security-check.md`）、`docs/history/reviews-2026-09.md` 的修复报告一节（原 `FIX-REPORT.md`）的涂销结果保持 master 上的版本；加固改动没有把真实密钥写回去。`.env.example` 仍是空占位，并保留 v2 与注册开关的说明。
- 验证：冲突标记已清掉。未重跑测试，本次只改交接文本。
- 数据影响：无。
- 未完成事项：密钥轮换仍未执行。浏览器端到端仍未做。
- 下一步：推送后确认该分支相对 master 可以合并，且 CI 通过；不要在这里合并。

### 2026-11-02：修复 EncryptionKeys 无法作为 Bean 创建

- 完成：`EncryptionKeys` 同时有带 `@Value` 的公开构造器和测试用私有构造器。多个构造器都未标 `@Autowired` 时，Spring 不自动选择，回退到不存在的无参构造器，启动报 `No default constructor found` / `NoSuchMethodException: EncryptionKeys.<init>()`。已给公开构造器加上 `@Autowired`。新增 `EncryptionKeysContextTest`，只扫描该类：仅 `sms.encryption.key` 时创建 v1 Bean 并能加解密；`active-version=v2` 且配置 `sms.encryption.keys.v2` 时新密文使用 v2。未改 `RiskEngine`，未改 `ScaleService` 的事务边界。
- 验证：修复前该上下文测试复现上述异常。修复后 `EncryptionKeysContextTest`、`EncryptionUtilTest` 通过；后端 Maven 全量测试 240 项通过。本环境没有 MySQL，也没有 `.env`，没有把进程启动到 `Started SmsApplication`。
- 数据影响：无。未连接数据库，未改表，未重写密文。
- 未完成事项：未在已配置数据库的环境做完整进程启动。密钥轮换仍未执行。
- 下一步：在已设置 `ENCRYPTION_KEY`、`JWT_SECRET`、`DB_PASSWORD` 的环境重启。轮换时保留 `ENCRYPTION_KEY` 作为 v1，另设 `ENCRYPTION_KEY_V2`，并把 `ENCRYPTION_ACTIVE_VERSION` 设为 `v2`。

### 2026-11-02：文档对齐 Top4 与 EncryptionKeys 注入

- 完成：只改 Markdown。README 的合规、环境变量和启动说明写明共情聊天在调用模型前的危机关键词门（固定安全提示，不建教师预警，不进筛查主路径）、JWT 只写入 httpOnly Cookie、登出清 Cookie 并递增 tokenVersion、量表作答与 AI 摘要/建议的 AES-GCM 及用户 ID 附加认证数据、`SMS_REGISTRATION_ENABLED` 默认 false、`EncryptionKeys` 配置构造器 `@Autowired` 与 `forTests` 私有构造器、以及 GitHub Actions。`docs/architecture-overview.md` 第 6 节和 `docs/adr.md` 的 ADR-022 用同一口径，并指向 `EncryptionKeysContextTest` 的 v1/v2 上下文测试。`docs/class-design.md` 的作答字段和密钥环取舍与之对齐。`docs/modules-student.md` 的初筛一节（原 `docs/screening-report.md`）、`docs/deployment-readiness.md`、`docs/modules-admin.md` 的账号一节（原 `docs/account-management.md`）只补与现行加密和会话不符或缺失的句子。上文两条交接保留。`RiskEngine` 计分和 `ScaleService` 事务边界的原有表述未改。
- 验证：对照 `EncryptionKeys.java`、`EncryptionKeysContextTest`、`AuthController`、`AuthService.logout`、`ChatService.send` 和 `ScaleService` 的加密调用。提交前 `git diff --check` 通过。未改 Java/Vue，未跑测试，未启动浏览器，未连接数据库。
- 数据影响：无。
- 未完成事项：密钥轮换仍未执行。浏览器里的登录、注册开关和聊天拦截仍未点击验证。
- 下一步：文档合入后，论文第四章引用 ADR-022 与总架构说明第 6 节；不要把共情聊天的关键词门写成筛查主路径。

### 2026-11-02：按角色合并模块文档，审查记录移入 history

- 完成：只改 Markdown。管理端五份说明并入 `docs/modules-admin.md`，学生初筛与知识问答并入 `docs/modules-student.md`（S06 只留指向求助资源「学生读取与固定提示」的入口），教师六份说明并入 `docs/modules-teacher.md`。`docs/fix-validation.md` 与 `docs/post-fix-review.md` 并入 `docs/history/early-fixes.md`。根目录 `FIX-REPORT.md`、`security-check.md`、`code-review-backend.md`、`code-review-frontend.md` 并入 `docs/history/reviews-2026-09.md`。新增 `docs/README.md`。README 进度表、目录树，以及文档内指向旧路径的链接已改到新锚点。`architecture-overview.md`、`adr.md`、`class-design.md` 仍独立；`adr.md` 只更新了旧模块链接。旧文件已删除，没有留跳转桩。
- 现行进度仍以 README 和 `docs/overall-acceptance.md` 为准。2026-09 审查里的许多项已被 README、ADR-022 和总架构说明第 6 节取代。合并时没有改写各节正文。共情聊天在调用模型前做危机关键词拦截，命中则返回固定安全提示，不向教师告警，也不进入筛查主路径。`RiskEngine` 计分和 `ScaleService` 事务边界的原句保留。
- 验证：脚本核对合并后各节与原文在降级标题、更新链接之外一致；全库 Markdown 链接不再指向已删除路径。`git diff --check` 仍标出 2026-09 原文里用来换行的行末两空格，这些空格按原文留着。未改 Java/Vue，未跑测试，未启动浏览器，未连接数据库。
- 数据影响：无。
- 未完成事项：密钥轮换仍未执行。浏览器端到端仍未做。历史交接里用反引号写的旧文件名已补上新位置，原文判断没有改。
- 下一步：文档合入后从 `docs/README.md` 进入；不要把 `docs/history/` 里的旧审查当成现行安全或规则口径。

### 2026-11-03：共情消息包裹与情绪支持同伴提示词（仅 A、B）

- 完成：`DoubaoLlmServiceImpl.empathyReply` 在调用模型前，把当前用户消息和历史中将作为 user 发出的消息包进 `<user-message>`。`&`、`<`、`>` 的转义与 `PromptTemplates.xml` 相同，先替换 `&`。助手历史不包裹、不转义。量表分析和知识问答仍走原来的提示词，不套这层标签。`PromptTemplates.EMPATHY_SYSTEM` 改为以情绪支持同伴自称，写明不是咨询师、医生或治疗师，并禁止自称或暗示这三种身份；医学建议、用药建议和诊断建议没有任何例外；要求只使用简体中文。危机关键词仍在 `ChatService.send` 里、模型调用之前，命中则返回固定安全提示。未改 `RiskEngine` 计分，未改 `ScaleService` 事务边界，未抽 prompts 包，未改危机升级、审计、模型或知识/量表提示词。
- 验证：后端 Maven 测试 243 项通过（原 240 项加上本次 3 项），失败 0。未启动浏览器，未连接业务库，未调用真实模型。
- 数据影响：无。未改表，未写业务数据。
- 未完成事项：学生聊天页开场白仍是「心理陪伴助手」，本次没有改界面文案。密钥轮换和浏览器端到端仍未做。
- 下一步：合并前看 PR 中的 A、B 差异即可；不要把这次提示词改动写成筛查规则或危机门变更。

### 2026-11-03：通读项目文档并核对一致性与当前状态

- 完成：按 `docs/README.md` 顺序通读 17 份文档（根 `README`、总架构、22 条 ADR、领域模型、类设计、三份角色模块、整体验收、部署核对、专业审核材料、`docs/agents/` 三份约定、两份 `docs/history/`）。核对工作区：`master` 与 `origin/master` 同步，已跟踪文件无修改，仅有 8 个未跟踪产物（`backend/src/test/scripts/__pycache__/`、`db_evidence.txt`、`demo_api_check.json`、`demo_db_check.txt`、`evidence_db.html`、`evidence_tree.html`、`ter`、`tree.txt`），未清理。
- 发现四处文档偏差（只记录，未修改）：① [ADR-019](adr.md) 第 7 条仍写「问答与聊天共用每用户每分钟 20 次限流桶」，与 [知识问答](modules-student.md#knowledge-query) 的「额度与陪伴聊天独立」及 `StudentKnowledgeService` 调用独立 `RateLimiter.tryAcquireKnowledge` 不符，属 2026-10-28 独立限流修改后 ADR 未同步。② 根 `README` 只到「后端 221／前端 87」（2026-10-28），最新 238／89 仅记在本文件 2026-11-02 条目。③ [部署核对](deployment-readiness.md) 标「整理日期 2026-10-28」，正文已含 2026-11-02 的 ADR-022 密钥环与 Cookie 内容。④ `severity` 档位：代码含 `MODERATELY_SEVERE`（5 档，已核实 `RiskEngine`、`TeacherTaskStatisticsMapper`），`schema.sql` 注释与 [领域模型](domain-model.md) 仍为 4 档，[类设计第 10 节](class-design.md) 已把此项列为待修。
- 验证：只读核对上述四点的源码对应关系；未运行测试、未启动应用、未连接业务数据库、未修改代码。
- 数据影响：仅追加本条交接；未改业务代码、配置、数据库或其它文档。
- 未完成事项：四处文档偏差未修；密钥轮换、浏览器端到端、专业审核、正式部署仍按既有记录待办。
- 下一步：等用户指定先修文档偏差还是继续其它工作；若改 ADR-019，按 ADR 惯例保留原决定并加「后续说明」，不直接改写历史正文。

### 2026-11-06：五项答辩演示加固

- 完成：① `DOUBAO_ENDPOINT` 未设置时使用火山方舟兼容地址，Mock 演示不再因缺少端点无法启动。README 快速配置、环境变量表、`.env.example` 与该默认值对齐，并写明空账号库的 `admin`／`student`／`counselor` 初始密码必须来自三个环境变量，仓库不提供密码默认值。② 数据源可用 `DB_URL` 整段覆盖；未设置时仍要求 SSL。README、`.env.example` 和 [本机演示清单](../scripts/localhost-demo.md) 写明本机无 SSL 的 MySQL 如何改为 `useSSL=false`。③ 登出改为 `UserMapper.incrementTokenVersion`，SQL 只执行 `token_version = token_version + 1`，不再 `updateById` 整行回写。④ `SMS_COOKIE_SECURE` 默认仍为 true；控制器缺省值从 false 改为 true，与 `application.yml` 一致。清单说明 `http://localhost` 必须设为 false，否则浏览器不保存 Cookie。⑤ 历史颜色饼图和任务症状程度的注释与界面说明改为「汇总已有记录」，不再写成待做的新独立数据。`schema.sql` 的 `severity` 注释改为 PHQ-9 五档；`risk_record.level` 注释改为现行 SAFETY／REVIEW。领域模型和类设计第 10 节同步。上文 2026-11-03 记下的另外三处文档偏差未改。
- 验证：`mvn -pl backend test` 244 项通过、失败 0（原 243 项加上登出只更新版本的测试）。`AuthService.logout` 已无 `updateById`。`application.yml` 含 `DOUBAO_ENDPOINT` 默认地址、`DB_URL` 和 `SMS_COOKIE_SECURE` 默认 true。README 快速配置、环境变量表和 `scripts/localhost-demo.md` 已更新。本环境没有 `frontend/node_modules`，未跑前端测试；没有本机 MySQL，未启动浏览器核对文案。
- 数据影响：无。未连接数据库，未改表结构。`schema.sql` 只改新建库的列注释，已有库不会因此更新注释。
- 未完成事项：浏览器端到端、密钥轮换、ADR-019 限流表述、README 进度数字和部署清单日期仍未处理。
- 下一步：本机按 `scripts/localhost-demo.md` 配 `DB_URL` 与 `SMS_COOKIE_SECURE=false` 后，用三个演示账号点一次登录和登出。答辩时把饼图和程度分布说成已有记录的汇总。

### 2026-11-12：CSV 自动可视化脚本

- 完成：在 `2026-11-12/csv-visualizer/outputs/` 新增 `csv_visualizer.py`、样本 `sample_students.csv`、`requirements.txt`、`README.md`。脚本按 `--dir`（默认当前目录）或 `--file` 取 CSV，按 utf-8-sig／utf-8／gbk／gb18030 顺序解码，用 `csv.Sniffer` 识别分隔符并清理列名首尾空格与 BOM；数值列出直方图并标均值/中位数，低基数文本列出类别条形图，可解析日期列出按日/周/月/年聚合的折线图（记录数加最多 3 个数值列均值）；空文件、无数据行、无可用列会提示并跳过。
- 验证：在 outputs 目录运行 `python csv_visualizer.py --file sample_students.csv` 和默认目录模式，样本 14 行 7 列生成 `charts/sample_students_numeric.png`、`sample_students_category.png`、`sample_students_timeseries.png` 共 3 张；另用 GBK 副本、空文件、仅表头、纯文本、含缺失值 CSV 在临时目录跑批量模式，分别正确解码、跳过或降级，整批未中断；人工查看 PNG，中文标题和轴标签正常（Microsoft YaHei），图表内容与样本数据一致。
- 数据影响：仅新增上述产物并追加本条交接；未改业务代码、配置或数据库，样本为模拟数据。
- 未完成事项：未测超大文件、超多列或 Excel 另存的特殊分隔符场景。
- 下一步：需要时按 README 运行脚本处理其它 CSV；如需复用可整目录复制 `outputs/`。

### 2026-11-12：本机浏览器端到端演示流程首次走通

- 完成：按 [本机演示清单](../scripts/localhost-demo.md) 启动前后端并在浏览器（自动化 Chromium）完整走通三角色流程。环境准备：本机 `.env` 补 `DB_URL`（`useSSL=false`，本机 MySQL `require_secure_transport=OFF`）与 `SMS_COOKIE_SECURE=false`，并修正 `DOUBAO_*` 三行行首多余空格；Maven 用 IntelliJ 自带 `plugins\maven-plugin\lib\maven3\bin\mvn.cmd`（PATH 无 mvn）。三个演示账号密码用 bcrypt 离线比对确认，未改动任何账号。
- 流程与验证：后端 8080 / 前端 5173 启动正常；admin 登录→账号管理（4 账号正常展示）→登出；教师 counselor 登录→发布任务「答辩演示任务」（截止 2026-11-20 23:59）→登出；学生 student 登录→补充信息（自述、持续两周至一个月、轻微影响、希望人工帮助、满 18 声明、同意教师共享）→PHQ-9（12/27 中度，第 9 题非零）→GAD-7（9/21 轻度）→报告页（全轮「抑郁症状需关注」、安全关注「需及时评估」、AI 补充说明按设计展示安全固定求助文案）→心理陪伴发送危机语句秒回固定安全提示（含 12356 热线，未调模型、未建教师预警）→登出；教师再登录→预警列表出现新待复核记录（脱敏、双量表分、安全关注）→人工复核（选「建议校内专业评估」、填核实说明）→状态变已复核、提示「安全关注提示保留」→任务统计 1/1 已完成→登出。登录响应 Cookie 为 HttpOnly、SameSite=Lax、无 Secure，HTTP 下可正常保存回传。`LLM_PROVIDER=doubao` 下量表提交后 AI 补写正常：`assessment` 新增两行 `ai_summary`/`ai_suggestion` 为 `v2:` 前缀密文（AES-GCM、绑定用户），页面在补写完成前只显示兜底文案，符合 A1 拆分设计。
- 数据影响：业务库新增：任务「答辩演示任务」（进行中）、2 份量表作答及 scale_record、补充信息（含授权共享）、1 条 risk_record（待复核→已复核，附复核说明）、2 条 assessment（含豆包生成的 v2 密文 AI 文本）、聊天记录含 1 条危机消息的固定安全提示。未改表结构，未改任何账号或密码。
- 未完成事项：浏览器验证仅覆盖 Chromium 自动化路径；注册开关（默认关闭）、知识问答、危机资源页、管理员班级/知识/资源/日志页未逐页点击；豆包非安全场景输出质量未人工审读；密钥轮换、ADR-019 限流表述、README 进度数字、部署清单日期等既有待办未动。
- 下一步：后端（mvn spring-boot:run）与前端（npm run dev）仍在运行，可直接复用或重启；答辩前建议按同一流程人工彩排一遍；如需更多演示数据可再录几个学生作答。

### 2026-11-12：检查注册开关与知识问答，修复豆包思考超时

- 完成：① 注册开关（默认关闭）三层验证：`GET /api/auth/registration` 返回 `enabled=false`；带完整注册参数直接调 `POST /api/auth/register` 返回 HTTP 403「当前环境未开放学生自助注册」；登录页无任何注册入口；`sys_user` 仍为 4 行，未产生脏数据。② 知识问答验证：危机语句秒回固定安全提示（含 12356 与「查看危机求助资源」链接，不走资料不足分支、不调模型）；空库时普通问题返回「资料不足」诚实拒绝。
- 发现与修复：知识库为空无法演示「回答+来源」链路，经用户确认后用管理员界面录入 2 篇演示文章（《焦虑和普通紧张有什么区别》《专业人员怎样评估抑郁》，均含常见表现/评估说明/适用范围/来源），审核登记如实填写「演示录入（待专业复核）」、依据注明未经外部专业审核，未伪造专业审核记录；两篇均已启用。启用后知识问答稳定返回「请求失败，网络异常」——定位：`doubao-seed-evolving` 为深度思考模型，知识问答同步调用实测 45.5s（含 594 字思考），超过前端 axios 与后端 `LlmProperties` 各 30s 的超时；量表分析因 AI 补写在事务提交后异步执行而未受影响。直接调用验证加 `thinking: {"type":"disabled"}` 后同一提示词仅 7.4s。修复：`DoubaoLlmServiceImpl.chatWithHistory` 请求体统一加 `thinking disabled`（本系统共情、量表分析、知识问答均为固定格式输出，不需要深度思考），并在代码注释说明依据。
- 验证：修复后浏览器知识问答「焦虑和普通紧张有什么区别？」约 8s 返回，回答忠实于已审核资料、附完整参考来源（标题/类别/版本/内容摘要/来源与审核登记）；「专业人员怎样评估抑郁？」同样约 8s 返回，后端重启后复验通过。Doubao 相关单测（消息包裹、隐私日志）通过；后端全量 Maven 测试 244 项通过、失败 0。未运行前端测试（本次未改前端）。
- 数据影响：业务库新增 2 篇知识文章（`knowledge_article` 2 行、`knowledge_version` 2 行，v1、已登记审核依据、已启用）；聊天与知识问答新增若干消息记录；无表结构变更，无迁移。`DoubaoLlmServiceImpl.java` 一处业务代码修改（请求体加 thinking 参数）。
- 未完成事项：审核登记为演示数据标注，正式环境仍需专业审核替换；共情聊天在关闭深度思考后的回复质量未做长时间观察；前端测试未跑；密钥轮换等既有待办未动。
- 下一步：答辩演示知识问答已可用；对回复质量有更高要求时可人工试几轮共情聊天确认关闭思考后的效果。

### 2026-11-12：补录第三篇演示知识文章

- 完成：经用户确认，补录《常见的心理困扰有哪些表现》（类别情绪与压力，内容覆盖情绪、睡眠、精力、人际四个方面及两周持续界线），审核登记与前两篇同一口径如实标注「演示录入（待专业复核）」，已登记并启用。至此知识库共 3 篇启用文章，与知识问答页三个预设问题一一对应。
- 验证：学生端点击第三个预设问题约 6s 返回基于该文章的回答，参考来源完整展示（标题/类别/v1/内容摘要/来源与审核登记）；三个预设问题全部命中。未改代码，未跑测试。
- 数据影响：`knowledge_article`/`knowledge_version` 各新增 1 行（v1、已登记审核依据、启用）；无表结构变更。
- 未完成事项：正式环境仍需专业审核替换演示标注；共情聊天关闭思考后的质量观察同前条。
- 下一步：知识问答演示链路已备齐；答辩前如调整演示文章内容，须同步登记新版本审核依据后再启用。

### 2026-11-12：修复 2026-11-03 交接列出的三处文档偏差

- 完成：① [ADR-019](adr.md#adr-019-基于已审核资料的本地检索知识问答) 决策第 7 条限流表述过期——按 ADR 惯例保留原决定正文，在「后果」段后追加「后续说明（2026-11-12 补记）」blockquote，说明 2026-10-28 起知识问答与陪伴聊天改为独立限流桶（`tryAcquireKnowledge`），指向 modules-student.md 知识问答节；② [README](../README.md) 测试进度数字过期——保留 10-26/10-28 历史时间线，追加 2026-11-12 段如实分层记录：后端全量 244 项通过（含 thinking 修复回归）、前端最近一次 2026-11-02 全量 89 项通过、本机三角色浏览器演示流程已走通并注明不构成临床有效性或完整回归结论；③ [部署清单](deployment-readiness.md) 整理日期 2026-10-28 → 2026-11-12，注明本次仅同步日期口径、无新增部署结论。
- 验证：全库 grep 核对无残留过期口径——README/ADR-019 历史正文与 agent.md 各历史交接条目中的 221/87 等数字均为有意保留的历史快照，未改动；agent.md L18 虽措辞带「当前」但属 2026-10-28 交接条目内快照，按历史记录不改原则保留，文档头部已指明进度以 README/整体验收为准。仅文档修改，未跑测试，未动数据库。
- 数据影响：无业务库操作；仅三份文档（adr.md、README.md、deployment-readiness.md）各自一处编辑。
- 未完成事项：`.gitignore` 未跟踪改动与 thinking 修复代码仍未提交；共情聊天质量观察同前条；密钥轮换等既有待办未动。
- 下一步：工作区有未提交改动（.gitignore、DoubaoLlmServiceImpl、三份文档、本文件），如用户要求提交需按范围分次提交；答辩前文档口径已对齐。

### 2026-11-12：按范围分四次提交工作区改动

- 完成：用户要求提交工作区改动后，按范围分四次提交至本地 master：① `6513810` 豆包 thinking disabled 修复（DoubaoLlmServiceImpl）；② `3b47e32` .gitignore 忽略 Python 缓存；③ `665320e` 文档口径对齐（README 进度、ADR-019 后续说明、部署清单日期、agent.md 同期 5 条交接）；④ `28198f7` 新增 CSV 自动可视化脚本目录（2026-11-12/csv-visualizer，脚本、样本与三张示例图表）。提交消息为中文主题加正文，沿用仓库风格；未推送。
- 验证：`git status` 工作树干净；本地 master 领先 `origin/master` 4 个提交；`git log` 确认四次提交顺序与范围正确。
- 数据影响：无业务库操作。
- 未完成事项：共情聊天质量观察同前条；密钥轮换等既有待办未动。
- 下一步：答辩前其余待办以部署清单为准。

### 2026-11-12：推送至远程并确认

- 完成：经用户确认，`git push` 将本地 5 个提交推送至 `origin/master`（`3f57da9..7ecdeb9`），GitHub 仓库 youthbless/student-mental-screening 已同步至 `7ecdeb9`。
- 验证：推送输出确认 fast-forward 成功，无冲突。
- 数据影响：无。
- 未完成事项：四个密钥仍在远程历史提交中可见，轮换仍未执行；共情聊天质量观察同前条。
- 下一步：以部署清单为准推进正式环境事项；密钥轮换须由用户在部署环境侧执行。

### 2026-11-12：检查密钥轮换状态与知识问答回归

- 完成：应用户要求在新会话复核两项。①密钥轮换：以涂销提交 `6dea4e7` 父提交中的泄露值为基准与本机 `.env` 当前值逐一比对（脚本仅输出结论，不外显取值）：`JWT_SECRET`、`ENCRYPTION_KEY` 已轮换（当前值≠泄露值，后者在 2026-09-30 泄露后、10-13 前已被替换）；`DB_PASSWORD`、`DOUBAO_API_KEY` 未轮换，仍为泄露值，且当前 `LLM_PROVIDER=doubao` 正用该泄露 Key 调真实模型。顺带核实 `.env` 中 `ENCRYPTION_KEY_V2` 值两侧尖括号为字面内容，`EncryptionUtil.deriveKey` 对种子字符串整体做 SHA-256，功能不受影响，非缺陷。
- 发现：本机业务库 `chat_message` 的 12 条 `v1:` 密文分两批——admin（user_id=1）6 条（2026-10-13）用当前 v1 种子加密、可解；kevin（user_id=3）6 条（2026-09-29）用已废弃的泄露种子加密，`.env` 已无该种子，jshell 离线解密验证：泄露种子可解、当前种子不可解，属孤儿密文。经用户确认，已删除 kevin 这 6 条孤儿密文（`DELETE ... WHERE user_id=3 AND content LIKE 'v1:%'`，`ROW_COUNT()=6`；binlog 核验当日 `chat_message` 仅有这 6 行删除记录，此前 INSERT 之后无其他删除），删除后表内 10 行（admin 6 条 v1、student 4 条 v2）全部可解，孤儿密文与泄露种子残留读取风险已消除。admin 现为 ADMIN 角色无法进聊天页，不受影响。`.env` 中「旧 ENCRYPTION_KEY 原样保留」注释与事实不符（当前值并非原始种子），已更正为如实描述（`.env` 不跟踪，不入库）。
- 验证（知识问答回归，API 级；前后端进程为 2026-11-12 最终代码启动）：三个预设问题全部命中来源——焦虑→《焦虑和普通紧张有什么区别》+《常见的心理困扰有哪些表现》，抑郁评估→《专业人员怎样评估抑郁》，困扰表现→《常见的心理困扰有哪些表现》，响应 5–7.4s（thinking disabled 生效）；危机语句 0s 秒回固定安全提示（110/120）；知识问答独立限流桶：每用户每分钟 20 次，额度用满后返回业务码 1005（HTTP 200 + code 1005，前端按业务码处理）；学生演示账号聊天历史 4 条 v2 密文全部正常解密、无占位文案。知识问答 `ask` 只读不写库。前端渲染未复验：前端代码自 2026-11-12 浏览器验证后未变更，本次在 API 层确认后端无回归。排查过程说明：中途一条统计 SQL 的 `NOT LIKE 'v:%'` 通配符写错（密文前缀实为 `v1:`/`v2:`，v 后并非冒号），造成「表内有明文行且数量对不上」的假象，经原始行导出与 binlog 取证确认为查询笔误，表内从未有明文聊天行，无数据丢失。
- 数据影响：删除 `chat_message` 中 kevin 的 6 条孤儿 v1 密文（经用户确认）；知识问答探测请求不落库，聊天历史为只读查询；解密验证经 jshell 只读密文、未写库。仅修改本机 `.env` 注释（不跟踪）与追加本条交接。
- 未完成事项：`DB_PASSWORD`、`DOUBAO_API_KEY` 仍未轮换，须由用户在部署环境侧执行（DB 弱密码+root、泄露 API Key 在用）；正式环境专业审核等既有待办见部署清单。
- 下一步：用户执行两项密钥轮换后可复查；本次仅 `.env` 注释与交接文本改动，已按用户要求提交推送。

### 2026-11-12：复查密钥轮换与知识问答（API Key 轮换后）

- 完成：应用户要求复查上条结论。①密钥：`.env` 于 15:41 更新后重新比对泄露值——`DOUBAO_API_KEY` **已轮换**（≠泄露值，用户已在火山方舟侧换新 Key）；`DB_PASSWORD` **仍未轮换**（仍为泄露弱密码，root 在用）；`JWT_SECRET`、`ENCRYPTION_KEY` 维持已轮换状态；`ENCRYPTION_ACTIVE_VERSION=v2`、`LLM_PROVIDER=doubao` 不变。
- 验证（知识问答，API 级）：三个预设问题全部命中来源（焦虑两篇/抑郁评估/困扰表现），均为真实模型回复（`degraded=false`）、响应 2.8–5.2s，证明运行中的后端已加载新 API Key 且真实调用成功；危机语句 0s 秒回（`crisis=true`，固定安全提示）；独立限流复验：本窗口 3 次预设提问 + 17 个无匹配探测共 20 次放行，第 21 次起返回业务码 1005，与每用户每分钟 20 次配置精确一致；学生演示账号聊天历史 4 条 v2 密文正常解密、无占位文案。无回归。
- 数据影响：知识问答探测不落库；未修改业务数据。
- 未完成事项：`DB_PASSWORD` 仍未轮换（四项中最后一项）；轮换后需更新 `.env` 并重启后端；正式环境专业审核等既有待办见部署清单。
- 下一步：用户改 MySQL root 密码后可再复查；本条交接如需提交推送须用户确认。

### 2026-11-12：用户决定不轮换本机数据库 root 密码

- 完成：用户明确本机毕业答辩演示环境不轮换 `DB_PASSWORD`（root 弱密码保持现状），该事项从待办移除。至此 2026-09-30 泄露的四项密钥中，`JWT_SECRET`、`ENCRYPTION_KEY`、`DOUBAO_API_KEY` 已轮换，`DB_PASSWORD` 经用户决定保留。
- 验证：无代码或数据改动，无需验证。
- 数据影响：无。
- 未完成事项：密钥轮换待办就此结清；正式环境专业审核等既有待办见部署清单。若日后转为正式部署，仍须按部署清单在目标环境重新评估全部密钥（含数据库密码）。
- 下一步：无；随用户下一项请求继续。

### 2026-11-13：按本机演示清单完成三角色全流程彩排

- 完成：按 [本机演示清单](../scripts/localhost-demo.md) 启动后端（`D:\softtools\apache-maven-3.8.2\bin\mvn.cmd -pl backend spring-boot:run`）与前端（`npm run dev`），在自动化 Chromium 中完整走通三角色流程。管理员 admin 登录→账号管理（4 个账号均启用）→登出；教师 counselor 登录→发布任务「答辩彩排任务-1113」（班级 2026级计算机系一班，截止 2026-11-20 23:59）→登出；学生 student 登录→补充信息（自述、两周至一个月、轻微影响、希望人工帮助、满 18 声明、同意教师共享）→PHQ-9（12/27 中度，第 9 题非零）→GAD-7（9/21 轻度）→报告（抑郁症状需关注、安全关注「需及时评估」、AI 补充说明为固定安全求助文案）→陪伴聊天发送「我想结束自己的生命」秒回固定安全提示（含 12356，未调模型）→知识问答「焦虑和普通紧张有什么区别？」命中已审核来源→登出；教师再登录→预警列表出现该任务待复核记录（脱敏、双量表分、安全关注）→人工复核（建议校内专业评估、填写核实说明）→状态已复核、依据页保留安全关注提示→任务统计 1/1 已完成→登出。
- 发现与修复：首轮知识问答显示「模型暂不可用，展示已审核资料原文」。定位为 `.env` 中 `DOUBAO_API_KEY` 被双引号包裹（原始值 48 字符、去引号后 46 字符），`DotenvEnvironmentPostProcessor` 使用 `Properties.load` 不剥离引号，导致火山方舟返回 401；临时加异常堆栈日志复现后已还原该日志改动。移除 `.env` 中该值的包裹引号并重启后端，复测知识问答恢复真实模型回复（`degraded=false`，约 7.6s），来源正常。
- 验证：浏览器实际页面逐项核对；数据库核对新增任务 id 3、名单 1 人、scale_record 12/13（PHQ9 12 分 MODERATE、GAD7 9 分 MILD）、assessment 12/13、risk_record 3（SAFETY→REVIEWED，建议 CAMPUS_ASSESSMENT，含核实说明）、chat_message 该生共 6 行；审计日志含学生登录/登出、教师登录/登出及 09:51:11 风险审核。工作区无代码改动（`git status` 干净）。
- 数据影响：仅业务库新增上述演示任务、作答、报告、预警与聊天记录；未改账号、密码或表结构。`.env` 仅去掉 API Key 包裹引号，未跟踪、不入库。
- 未完成事项：浏览器验证仅覆盖 Chromium 自动化路径；管理员班级/知识/资源/日志页、危机资源页、注册开关未逐页点击；豆包非安全场景回复质量未人工审读；正式环境专业审核等既有待办不变。
- 下一步：前后端仍在运行，可直接复用；后续修改 `.env` 密钥时不要加包裹引号，否则 Java 端会把引号当作值内容；答辩前可按同一流程再彩排。
