package com.sms.service.shared;

import cn.hutool.json.JSONUtil;
import com.sms.common.enums.IntakeHelpSeeking;
import com.sms.common.enums.IntakeImpact;
import com.sms.common.enums.ScaleType;
import com.sms.entity.ScaleRecord;
import com.sms.entity.ScreeningIntake;
import com.sms.vo.ScreeningDecision;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 固定版本的成人演示规则。数据库旧颜色阈值及模型输出不能覆盖此版本。
 *
 * <p>输出由四部分组成，彼此独立，不合并成单一"健康结论"：
 * <ol>
 *   <li>关注方向 —— 两份量表各自与本版界值比较，不相加；缺一份则为本轮未完成。</li>
 *   <li>安全关注 —— 只看 PHQ-9 第 9 题，不等第二份量表，也不等同于当前即刻危险。</li>
 *   <li>人工复核需求 —— 任一复核理由成立即为真，低分但自报明显影响或主动求助同样计入。</li>
 *   <li>解释文本 —— 逐条说明依据，未知值保持未知。</li>
 * </ol>
 */
@Component
public class RiskEngine {

    public static final String VERSION = "screening-demo-20261016-v1";

    /** 两份量表共用的本版提示界值，只用于产生关注方向与复核理由，不参与严重程度计算。 */
    public static final int REVIEW_CUTOFF = 10;

    private static final String PHQ9 = ScaleType.PHQ9.name();
    private static final String GAD7 = ScaleType.GAD7.name();

    /** PHQ-9 第 9 题（自伤／意念）在作答数组中的下标。 */
    private static final int PHQ9_SAFETY_ITEM_INDEX = 8;
    private static final int PHQ9_QUESTION_COUNT = 9;

    // 复核理由码是前后端契约，前端 REVIEW_TEXT 按这些固定值取中文说明。
    private static final String REASON_DEPRESSION = "DEPRESSION_CUTOFF";
    private static final String REASON_ANXIETY = "ANXIETY_CUTOFF";
    private static final String REASON_SAFETY = "SAFETY_ITEM";
    private static final String REASON_FUNCTIONAL_IMPACT = "FUNCTIONAL_IMPACT";
    private static final String REASON_HELP_REQUESTED = "HELP_REQUESTED";

    private static final String FOCUS_INCOMPLETE = "INCOMPLETE";
    private static final String FOCUS_BELOW_CUTOFFS = "BELOW_CUTOFFS";
    private static final String FOCUS_DEPRESSION = "DEPRESSION";
    private static final String FOCUS_ANXIETY = "ANXIETY";
    private static final String FOCUS_BOTH = "BOTH";

    /** 本轮的判定结论，只承载布尔结果，不参与文案拼接。 */
    private record Findings(boolean depressionAtCutoff,
                            boolean anxietyAtCutoff,
                            boolean safetyConcern,
                            boolean bothCompleted) {
    }

    public ScreeningDecision evaluate(List<ScaleRecord> records, ScreeningIntake intake) {
        Findings findings = collectFindings(records);
        List<String> reasons = buildReasons(findings, intake);
        return new ScreeningDecision(
                focusDirection(findings),
                findings.safetyConcern(),
                !reasons.isEmpty(),
                List.copyOf(reasons),
                explain(records, findings, reasons));
    }

    /** 遍历本轮已有量表得出各部分结论；文案不在这一步生成。 */
    private Findings collectFindings(List<ScaleRecord> records) {
        Set<String> types = new LinkedHashSet<>();
        boolean depression = false;
        boolean anxiety = false;
        boolean safety = false;
        for (ScaleRecord record : records) {
            String type = record.getScaleType();
            int score = record.getTotalScore();
            types.add(type);
            if (PHQ9.equals(type)) {
                depression = score >= REVIEW_CUTOFF;
                safety = isSafetyItemPositive(record);
            } else if (GAD7.equals(type)) {
                anxiety = score >= REVIEW_CUTOFF;
            }
        }
        boolean complete = types.containsAll(Set.of(PHQ9, GAD7));
        return new Findings(depression, anxiety, safety, complete);
    }

    /** PHQ-9 第 9 题非零即提示需进一步安全评估；作答不完整时无法判断，按未触发处理。 */
    private boolean isSafetyItemPositive(ScaleRecord record) {
        List<Integer> answers = JSONUtil.toList(record.getAnswers(), Integer.class);
        return answers.size() == PHQ9_QUESTION_COUNT
                && answers.get(PHQ9_SAFETY_ITEM_INDEX) != null
                && answers.get(PHQ9_SAFETY_ITEM_INDEX) >= 1;
    }

    private List<String> buildReasons(Findings findings, ScreeningIntake intake) {
        List<String> reasons = new ArrayList<>();
        if (findings.depressionAtCutoff()) {
            reasons.add(REASON_DEPRESSION);
        }
        if (findings.anxietyAtCutoff()) {
            reasons.add(REASON_ANXIETY);
        }
        if (findings.safetyConcern()) {
            reasons.add(REASON_SAFETY);
        }
        if (hasFunctionalImpact(intake)) {
            reasons.add(REASON_FUNCTIONAL_IMPACT);
        }
        if (hasRequestedHelp(intake)) {
            reasons.add(REASON_HELP_REQUESTED);
        }
        return reasons;
    }

    /** 关注方向只在本轮两份量表齐全时输出，不用历史或缺失数据补齐。 */
    private String focusDirection(Findings findings) {
        if (!findings.bothCompleted()) {
            return FOCUS_INCOMPLETE;
        }
        if (findings.depressionAtCutoff()) {
            return findings.anxietyAtCutoff() ? FOCUS_BOTH : FOCUS_DEPRESSION;
        }
        return findings.anxietyAtCutoff() ? FOCUS_ANXIETY : FOCUS_BELOW_CUTOFFS;
    }

    private String explain(List<ScaleRecord> records, Findings findings, List<String> reasons) {
        List<String> lines = new ArrayList<>();
        for (ScaleRecord record : records) {
            lines.add(scoreLine(record));
        }
        if (!findings.bothCompleted()) {
            lines.add("本轮未完成，不输出全轮关注方向，不用历史或缺失数据补齐");
        }
        if (findings.safetyConcern()) {
            lines.add("PHQ-9 第 9 题非零，需及时进一步安全评估；不等同于当前即刻危险");
        }
        if (reasons.contains(REASON_FUNCTIONAL_IMPACT)) {
            lines.add("自报明显生活学习影响，建议人工复核，不改变量表得分");
        }
        if (reasons.contains(REASON_HELP_REQUESTED)) {
            lines.add("主动表达求助意愿，建议人工复核，不改变量表得分");
        }
        lines.add("未提供的信息保持未知；未达到界值或安全题为零均不能保证没有风险；本结果不构成诊断");
        return String.join("；", lines);
    }

    private String scoreLine(ScaleRecord record) {
        int score = record.getTotalScore();
        String reached = score >= REVIEW_CUTOFF ? "，达到本版提示界值 10" : "，未达到本版提示界值 10";
        return scaleLabel(record.getScaleType()) + " 总分 " + score + reached;
    }

    private String scaleLabel(String type) {
        return PHQ9.equals(type) ? "PHQ-9" : "GAD-7";
    }

    private boolean hasFunctionalImpact(ScreeningIntake intake) {
        String impact = intake.getImpact();
        return IntakeImpact.MODERATE.matches(impact) || IntakeImpact.SEVERE.matches(impact);
    }

    private boolean hasRequestedHelp(ScreeningIntake intake) {
        return IntakeHelpSeeking.YES.matches(intake.getHelpSeeking());
    }

    /** 症状程度按各自量表区间计算，与关注方向、安全关注相互独立。 */
    public String severity(ScaleType type, int score) {
        if (score >= 20 && type == ScaleType.PHQ9) {
            return "SEVERE";
        }
        if (score >= 15) {
            return type == ScaleType.PHQ9 ? "MODERATELY_SEVERE" : "SEVERE";
        }
        if (score >= 10) {
            return "MODERATE";
        }
        if (score >= 5) {
            return "MILD";
        }
        return "NONE";
    }
}
