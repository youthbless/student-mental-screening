package com.sms.service.llm;

/**
 * 提示词模板（简单模板）
 */
public final class PromptTemplates {

    private PromptTemplates() {
    }

    /** 共情对话系统提示词 */
    public static final String EMPATHY_SYSTEM =
            "你是一名温和、耐心的心理支持陪伴助手。请以温暖、不评判的语气回应学生，认真倾听并表达理解。"
                    + "请遵守：1) 不给出任何医学诊断或风险结论；2) 不评价对方的对错；"
                    + "3) 若对方表达自伤、自杀等危机信号，温和地鼓励其立即联系辅导员、学校心理中心或拨打心理援助热线，并表达关心；"
                    + "4) 回复简洁自然，像朋友般对话，不要使用列表或长篇说教。";

    /**
     * 量表分析提示词：要求只输出 JSON，且不得判断风险等级
     */
    public static String analyzePrompt(String scaleType, int totalScore, String answerText) {
        return "以下是学生的一份心理量表作答结果，请基于结果生成客观的摘要与建议。"
                + "要求：1) 只输出 JSON，格式为 {\"summary\":\"...\",\"suggestion\":\"...\"}，"
                + "不要输出任何多余文字、解释或 markdown 代码块标记；"
                + "2) summary 用一两句话客观概括量表反映的情绪状态倾向，不做医学诊断；"
                + "3) suggestion 给出温和的自我调节建议，并提醒如有持续困扰可寻求学校心理中心或专业帮助；"
                + "4) 绝对不要对风险等级或严重程度做判断。\n"
                + "量表类型：" + scaleType + "\n"
                + "总分：" + totalScore + "\n"
                + "题目与得分：\n" + answerText;
    }
}
