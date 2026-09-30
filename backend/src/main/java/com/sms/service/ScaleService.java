package com.sms.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.common.ScaleCatalog;
import com.sms.common.enums.RiskLevel;
import com.sms.common.enums.ScaleType;
import com.sms.dto.Question;
import com.sms.dto.ScaleSubmitRequest;
import com.sms.entity.Assessment;
import com.sms.entity.RiskRecord;
import com.sms.entity.ScaleRecord;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.RiskRecordMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.service.llm.AnalysisResult;
import com.sms.service.llm.LlmService;
import com.sms.vo.AssessmentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScaleService {

    private final ScaleRecordMapper scaleRecordMapper;
    private final AssessmentMapper assessmentMapper;
    private final RiskRecordMapper riskRecordMapper;
    private final ConsentService consentService;
    private final RiskEngine riskEngine;
    private final LlmService llmService;

    public ScaleService(ScaleRecordMapper scaleRecordMapper,
                        AssessmentMapper assessmentMapper,
                        RiskRecordMapper riskRecordMapper,
                        ConsentService consentService,
                        RiskEngine riskEngine,
                        LlmService llmService) {
        this.scaleRecordMapper = scaleRecordMapper;
        this.assessmentMapper = assessmentMapper;
        this.riskRecordMapper = riskRecordMapper;
        this.consentService = consentService;
        this.riskEngine = riskEngine;
        this.llmService = llmService;
    }

    public List<Question> questions(String scaleType) {
        return ScaleCatalog.questions(parseType(scaleType));
    }

    /**
     * 提交量表：保存作答 → 风险引擎分级 → LLM 生成摘要建议 → 生成评估报告 → 必要时生成预警记录。
     */
    @Transactional
    public AssessmentVO submit(Long userId, ScaleSubmitRequest req) {
        if (!consentService.hasAgreed(userId)) {
            throw new BizException(ResultCode.CONSENT_REQUIRED);
        }
        ScaleType type = parseType(req.getScaleType());
        List<Integer> answers = req.getAnswers();
        validateAnswers(type, answers);

        int totalScore = answers.stream().mapToInt(Integer::intValue).sum();
        String severity = severity(type, totalScore);

        // 1. 保存作答记录
        ScaleRecord record = new ScaleRecord();
        record.setUserId(userId);
        record.setScaleType(type.name());
        record.setAnswers(JSONUtil.toJsonStr(answers));
        record.setTotalScore(totalScore);
        record.setSeverity(severity);
        record.setCreatedAt(LocalDateTime.now());
        scaleRecordMapper.insert(record);

        // 2. 风险引擎：当前量表等级 + 综合另一量表，取较高者
        RiskLevel current = riskEngine.evaluate(type, totalScore, answers);
        RiskLevel other = evaluateOther(userId, type);
        RiskLevel combined = RiskLevel.max(current, other);

        // 3. LLM 生成摘要与建议（AI 不判风险）
        AnalysisResult ai = llmService.analyze(type.getName(), totalScore,
                ScaleCatalog.buildAnswerText(type, answers));

        // 4. 保存评估报告
        Assessment assessment = new Assessment();
        assessment.setUserId(userId);
        assessment.setScaleRecordId(record.getId());
        assessment.setAiSummary(ai.getSummary());
        assessment.setAiSuggestion(ai.getSuggestion());
        assessment.setRiskLevel(combined.name());
        assessment.setCreatedAt(LocalDateTime.now());
        assessmentMapper.insert(assessment);

        // 5. 非绿级生成预警记录（允许升级：已有 PENDING 时若等级更高则更新）
        if (combined != RiskLevel.GREEN) {
            RiskRecord existingPending = getPendingRisk(userId);
            String crisisReason = riskEngine.crisisReason(type, answers);
            String reason = crisisReason != null ? crisisReason
                    : "量表综合得分达到" + combined.name() + "级预警阈值";
            if (existingPending != null) {
                // 允许升级：更新等级和原因
                if (combined.ordinal() > RiskLevel.valueOf(existingPending.getLevel()).ordinal()) {
                    existingPending.setLevel(combined.name());
                    existingPending.setReason(reason);
                    existingPending.setAssessmentId(assessment.getId());
                    riskRecordMapper.updateById(existingPending);
                }
            } else {
                RiskRecord rr = new RiskRecord();
                rr.setUserId(userId);
                rr.setAssessmentId(assessment.getId());
                rr.setLevel(combined.name());
                rr.setStatus("PENDING");
                rr.setReason(reason);
                rr.setCreatedAt(LocalDateTime.now());
                riskRecordMapper.insert(rr);
            }
        }

        return toVO(assessment, record);
    }

    private void validateAnswers(ScaleType type, List<Integer> answers) {
        if (answers.size() != type.getQuestionCount()) {
            throw new BizException("作答题目数量不匹配，应为 " + type.getQuestionCount() + " 题");
        }
        for (Integer a : answers) {
            if (a == null || a < 0 || a > 3) {
                throw new BizException("作答分值须在 0-3 之间");
            }
        }
    }

    private RiskLevel evaluateOther(Long userId, ScaleType currentType) {
        ScaleType otherType = currentType == ScaleType.GAD7 ? ScaleType.PHQ9 : ScaleType.GAD7;
        ScaleRecord other = scaleRecordMapper.selectOne(new LambdaQueryWrapper<ScaleRecord>()
                .eq(ScaleRecord::getUserId, userId)
                .eq(ScaleRecord::getScaleType, otherType.name())
                .orderByDesc(ScaleRecord::getId)
                .last("LIMIT 1"));
        if (other == null) {
            // 无另一量表历史数据时，视为安全（GREEN），不影响当前量表评级
            return RiskLevel.GREEN;
        }
        return riskEngine.evaluate(otherType, other.getTotalScore(), parseAnswers(other.getAnswers()));
    }

    private RiskRecord getPendingRisk(Long userId) {
        return riskRecordMapper.selectOne(new LambdaQueryWrapper<RiskRecord>()
                .eq(RiskRecord::getUserId, userId)
                .eq(RiskRecord::getStatus, "PENDING")
                .orderByDesc(RiskRecord::getId)
                .last("LIMIT 1"));
    }

    private List<Integer> parseAnswers(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        return JSONUtil.parseArray(json).toList(Integer.class);
    }

    private String severity(ScaleType type, int score) {
        if (type == ScaleType.GAD7) {
            if (score >= 15) return "SEVERE";
            if (score >= 10) return "MODERATE";
            if (score >= 5) return "MILD";
            return "NONE";
        }
        if (score >= 20) return "SEVERE";
        if (score >= 15) return "MODERATELY_SEVERE";
        if (score >= 10) return "MODERATE";
        if (score >= 5) return "MILD";
        return "NONE";
    }

    private ScaleType parseType(String s) {
        try {
            return ScaleType.valueOf(s.toUpperCase());
        } catch (Exception e) {
            throw new BizException("未知量表类型：" + s);
        }
    }

    private AssessmentVO toVO(Assessment a, ScaleRecord r) {
        AssessmentVO vo = new AssessmentVO();
        vo.setId(a.getId());
        vo.setScaleType(r.getScaleType());
        vo.setTotalScore(r.getTotalScore());
        vo.setSeverity(r.getSeverity());
        vo.setAiSummary(a.getAiSummary());
        vo.setAiSuggestion(a.getAiSuggestion());
        vo.setRiskLevel(a.getRiskLevel());
        vo.setCreatedAt(a.getCreatedAt());
        return vo;
    }
}
