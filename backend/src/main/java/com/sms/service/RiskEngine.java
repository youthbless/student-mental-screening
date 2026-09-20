package com.sms.service;

import com.sms.common.enums.RiskLevel;
import com.sms.common.enums.ScaleType;
import com.sms.config.RiskThreshold;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 风险引擎：纯规则 + 量表阈值，绝不依赖 LLM 输出。
 */
@Component
public class RiskEngine {

    private final RiskThreshold threshold;

    public RiskEngine(RiskThreshold threshold) {
        this.threshold = threshold;
    }

    /**
     * 评估单个量表的等级。
     */
    public RiskLevel evaluate(ScaleType type, int totalScore, List<Integer> answers) {
        RiskLevel base;
        if (type == ScaleType.GAD7) {
            base = totalScore >= threshold.getGad7Red() ? RiskLevel.RED
                    : totalScore >= threshold.getGad7Yellow() ? RiskLevel.YELLOW
                    : RiskLevel.GREEN;
        } else {
            base = totalScore >= threshold.getPhq9Red() ? RiskLevel.RED
                    : totalScore >= threshold.getPhq9Yellow() ? RiskLevel.YELLOW
                    : RiskLevel.GREEN;
        }

        // 危机项：PHQ-9 第 9 题（自伤/自杀意念）得分达标直接判红
        if (type == ScaleType.PHQ9 && answers != null && answers.size() >= 9
                && answers.get(8) != null && answers.get(8) >= threshold.getCrisisQ9()) {
            return RiskLevel.RED;
        }
        return base;
    }

    /**
     * 危机项原因描述（用于预警记录）。
     */
    public String crisisReason(ScaleType type, List<Integer> answers) {
        if (type == ScaleType.PHQ9 && answers != null && answers.size() >= 9
                && answers.get(8) != null && answers.get(8) >= threshold.getCrisisQ9()) {
            return "PHQ-9 第 9 题（自伤/自杀意念）得分 " + answers.get(8) + "，达到危机阈值";
        }
        return null;
    }
}
