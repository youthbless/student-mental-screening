package com.sms.service;

import java.util.List;
import java.util.Locale;

/**
 * 知识问答与共情聊天共用的危机关键词。只做确定性字面匹配，不调用模型，也不进入 RiskEngine。
 */
public final class CrisisKeywords {

    /** 明确危机表述走固定提示，不交由模型判断或生成。 */
    private static final List<String> TERMS = List.of(
            "自杀", "轻生", "想死", "不想活", "活不下去", "结束生命", "结束自己",
            "伤害自己", "自残", "割腕", "跳楼", "死了算了", "活着没意思", "去死",
            "suicide", "selfharm", "killmyself");

    private CrisisKeywords() {
    }

    public static boolean matches(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = KnowledgeRetriever.normalize(text);
        for (String term : TERMS) {
            if (normalized.contains(term.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
