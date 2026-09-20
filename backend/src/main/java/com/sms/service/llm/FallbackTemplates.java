package com.sms.service.llm;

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
            r.setSummary("本次" + name + "筛查量表得分较低，整体情绪状态相对平稳。");
            r.setSuggestion("继续保持良好的生活习惯，关注自身情绪变化，必要时可随时寻求帮助。");
        }
        return r;
    }
}
