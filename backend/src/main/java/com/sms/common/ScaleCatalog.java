package com.sms.common;

import com.sms.common.enums.ScaleType;
import com.sms.dto.Question;

import java.util.Arrays;
import java.util.List;

/**
 * 量表题目目录（PHQ-9 / GAD-7）。作为前后端单一数据源，前端通过接口获取。
 */
public final class ScaleCatalog {
    /** 仅标识当前题目文本的演示版本；不表示已完成中文量表专业审核。 */
    public static final String VERSION="questionnaire-demo-20261016-v1";

    private ScaleCatalog() {
    }

    private static final List<String> OPTIONS = Arrays.asList(
            "完全不会", "好几天", "一半以上的天数", "几乎每天");

    private static final List<String> PHQ9_TEXTS = Arrays.asList(
            "做事时提不起劲或没有兴趣",
            "感到心情低落、沮丧或绝望",
            "入睡困难、睡不安稳或睡眠过多",
            "感觉疲倦或没有活力",
            "食欲不振或吃太多",
            "觉得自己很糟，或觉得自己很失败，或让自己或家人失望",
            "对事物专注有困难，例如阅读报纸或看电视时",
            "动作或说话速度缓慢到别人已经察觉？或正好相反——烦躁或坐立不安、动来动去的情况更胜于平常",
            "有不如死掉或用某种方式伤害自己的念头");

    private static final List<String> GAD7_TEXTS = Arrays.asList(
            "感觉紧张、焦虑或急切",
            "不能停止或控制担忧",
            "对各种各样的事情担忧过多",
            "很难放松下来",
            "由于不安而无法静坐",
            "变得容易烦恼或急躁",
            "感到似乎将有可怕的事情发生而害怕");

    public static List<Question> questions(ScaleType type) {
        List<String> texts = type == ScaleType.GAD7 ? GAD7_TEXTS : PHQ9_TEXTS;
        List<Question> result = new java.util.ArrayList<>(texts.size());
        for (int i = 0; i < texts.size(); i++) {
            result.add(new Question(i + 1, texts.get(i), OPTIONS));
        }
        return result;
    }

    /**
     * 将题目与得分组织为文本，用于 LLM 提示词。
     */
    public static String buildAnswerText(ScaleType type, List<Integer> answers) {
        List<String> texts = type == ScaleType.GAD7 ? GAD7_TEXTS : PHQ9_TEXTS;
        StringBuilder sb = new StringBuilder();
        int n = Math.min(texts.size(), answers == null ? 0 : answers.size());
        for (int i = 0; i < n; i++) {
            sb.append((i + 1)).append(". ").append(texts.get(i))
                    .append(" —— 得分 ").append(answers.get(i)).append("\n");
        }
        return sb.toString();
    }
}
