package com.sms.service.llm;

import java.util.List;

/**
 * 兜底模板：LLM 不可用（未接入或调用失败）时返回确定性内容，保证流程不中断。
 * Mock 实现直接复用，Doubao 实现失败时也回退到这里。
 */
public final class FallbackTemplates {

    private FallbackTemplates() {
    }

    public static String empathyFallback() {
        return "我在这里陪着你。谢谢你愿意把感受告诉我，我认真听你说。"
                + "你最近是不是感觉有些辛苦？可以多和我聊聊，我在听。";
    }

    /**
     * 共情聊天与知识问答共用的固定安全提示。由关键词命中后直接返回，不经过模型。
     */
    public static String empathyCrisis() {
        return "你刚才的描述可能涉及人身安全风险。请先确保自己处于安全环境，立即联系身边可信任的人、"
                + "辅导员或学校心理中心；如果存在立即危险，请拨打 110 或 120，或前往就近急诊。"
                + "全国心理援助热线：12356。这是固定安全提示，不是 AI 诊断，也不能替代紧急救助。";
    }

    public static AnalysisResult analyzeFallback(String scaleType, int totalScore) {
        AnalysisResult r = new AnalysisResult();
        String name = "GAD-7".equals(scaleType) ? "焦虑" : "抑郁";
        if (totalScore >= 15) {
            r.setSummary("本次" + name + "筛查量表得分较高，提示近期可能存在较明显的情绪困扰。");
            r.setSuggestion("建议你近期多关注自身情绪变化，尽量保证规律作息与适当运动。"
                    + "如果这些感受持续或加重，建议尽快联系学校心理中心或信任的老师聊聊，寻求专业支持。");
        } else if (totalScore >= 10) {
            r.setSummary("本次" + name + "筛查量表得分处于中等范围，提示存在一定的情绪困扰。");
            r.setSuggestion("可以尝试与朋友倾诉、保持适度运动、规律作息，也可以预约学校心理中心做进一步了解。");
        } else {
            r.setSummary("本次" + name + "筛查量表总分较低；请结合本轮其他结果与实际感受理解，单份量表不能排除其他困扰。");
            r.setSuggestion("继续保持良好的生活习惯，关注自身情绪变化，必要时可随时寻求帮助。");
        }
        return r;
    }

    public static AnalysisResult crisisAnalysis(String reason) {
        AnalysisResult result = new AnalysisResult();
        result.setSummary("本轮作答出现需要优先关注的自伤相关信号：" + reason
                + "。量表总分较低也不能忽略这一信号，需由专业人员进一步评估。");
        result.setSuggestion("请尽快联系学校心理中心、辅导员或信任的人，让他们陪伴并提供支持。"
                + "若担心自己或他人即将受到伤害，请立即拨打 110 或 120，或前往就近急诊。"
                + "本提示用于辅助求助，不构成医学诊断。");
        return result;
    }

    public static LlmService.KnowledgeReply knowledgeFallback(List<LlmService.KnowledgeMaterial> materials) {
        if (materials == null || materials.isEmpty()) {
            return new LlmService.KnowledgeReply("当前没有可用的已审核知识资料。", List.of(), true);
        }
        StringBuilder answer = new StringBuilder("以下为已审核知识资料原文：\n");
        for (int i = 0; i < materials.size(); i++) {
            LlmService.KnowledgeMaterial material = materials.get(i);
            answer.append("\n").append(i + 1).append(". ").append(material.title())
                    .append("（").append(material.category()).append("）\n");
            answer.append("常见表现：").append(material.manifestations()).append("\n");
            answer.append("专业评估说明：").append(material.assessmentGuide()).append("\n");
            answer.append("适用范围：").append(material.applicability()).append("\n");
        }
        answer.append("\n以上内容仅供了解一般心理知识，不构成诊断；如需个体评估，请联系学校心理中心或专业人员。");
        List<Long> ids = materials.stream().map(LlmService.KnowledgeMaterial::articleId).toList();
        return new LlmService.KnowledgeReply(answer.toString(), ids, true);
    }
}
