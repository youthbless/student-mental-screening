package com.sms.service.student;

import com.sms.service.shared.RiskEngine;
import java.text.Normalizer;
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
            "自伤", "自尽", "上吊", "吞药", "跳河", "烧炭", "寻死",
            "suicide", "selfharm", "killmyself", "suicidal", "overdose");

    private CrisisKeywords() {
    }

    public static boolean matches(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = normalize(text);
        for (String term : TERMS) {
            if (normalized.contains(term.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 危机匹配专用归一化：先做 NFKC 兼容折叠（全角、兼容字形），再只保留字母与数字，
     * 标点、空白、控制与格式字符（含零宽空格）一律去掉，避免插入零宽字符或改用全角写法这类变形绕过固定提示。
     * 与 {@link KnowledgeRetriever#normalize} 的检索归一化分开，不改动知识检索的打分口径。
     */
    static String normalize(String text) {
        String folded = Normalizer.normalize(text, Normalizer.Form.NFKC);
        return folded.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
    }
}
