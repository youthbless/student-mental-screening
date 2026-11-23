# 专业审核清单

状态为待审核。此清单供专业人员核对演示版本。正式使用前确认审核人、机构、日期和具体版本，再填写审核结论。

## 量表和流程

| 看什么 | 核对什么 |
| --- | --- |
| [题目与选项](../backend/src/main/java/com/sms/common/ScaleCatalog.java) | 中文版本、过去两周的说明、选项语义、适用对象和使用授权 |
| [知情同意](../frontend/src/views/student/Consent.vue) | 成年自我声明、自愿参与、数据用途、模型收到哪些数据、如何撤回 |
| [规则和报告](modules-student.md#screening-report) | 分层、界值、未知信息、复核条件、误报与漏报、提示是否易懂 |
| [教师预警与复核](modules-teacher.md#teacher-review) | 安全关注后的处置时限、值守人员、联系与转介 |
| [知识与资源](modules-admin.md#knowledge-management) | 审核人、来源、适用范围、联系方式、有效期和替代渠道 |
| [模型调用](architecture-overview.md#3-模型调用) | 外发数据、回答边界、误导风险和人工检查 |

当前题目版本为 `questionnaire-demo-20261016-v1`，规则版本为 `screening-demo-20261016-v1`。安全项由固定规则提示，处置由负责人确认。需要改题目或标准时，另行记录版本并验证。

参考资料可用来核对原量表和评估流程。项目的中文版本、目标人群和实际使用条件需独立审核。

- [PHQ-9 原研究](https://pubmed.ncbi.nlm.nih.gov/11556941/)
- [GAD-7 原研究](https://jamanetwork.com/journals/jamainternalmedicine/fullarticle/410326)
- [NICE 成人抑郁识别与评估](https://www.nice.org.uk/guidance/ng222/chapter/Recommendations)
- [成人基层医疗安全筛查路径](https://pubmed.ncbi.nlm.nih.gov/35618222/)

## 逐条审核知识内容

| 记录项 | 由审核方填写 |
| --- | --- |
| 条目、当前版本和适用对象 | ID、标题、版本、状态、适用及排除范围 |
| 来源和正文 | 来源日期、链接、事实、措辞、诊断或用药边界 |
| 审核结论 | 可接受／需修改／不适用／无法判断，附依据 |
| 签署与跟进 | 审核人、资质、机构、日期、负责人及复核期限 |

管理员只登记实际审核结果。系统核对版本和引用范围。审核人核对资质、来源和答案是否有依据。
