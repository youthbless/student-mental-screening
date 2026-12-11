package com.sms.service.student;

import cn.hutool.json.JSONUtil;

import com.sms.entity.Assessment;
import com.sms.entity.ScaleRecord;
import com.sms.vo.AssessmentVO;
import com.sms.vo.ScaleResultVO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AssessmentViewFactory {
    private AssessmentViewFactory() {}

    public static AssessmentVO create(Assessment assessment, ScaleRecord current, ScaleRecord other) {
        AssessmentVO vo = new AssessmentVO();
        vo.setId(assessment.getId());
        vo.setScaleType(current == null ? null : current.getScaleType());
        vo.setTotalScore(current == null ? null : current.getTotalScore());
        vo.setSeverity(current == null ? null : current.getSeverity());
        vo.setBatchId(current == null ? null : current.getBatchId());
        List<ScaleResultVO> sources = new ArrayList<>();
        if (current != null) sources.add(scaleResult(current));
        if (other != null) sources.add(scaleResult(other));
        sources.sort(Comparator.comparingInt(s -> "PHQ9".equals(s.getScaleType()) ? 0 : 1));
        vo.setSources(sources);
        vo.setBatchComplete(current != null && current.getBatchId() != null && other != null);
        vo.setRiskReason(assessment.getRiskReason());
        vo.setAiSummary(assessment.getAiSummary());
        vo.setAiSuggestion(assessment.getAiSuggestion());
        vo.setRiskLevel(assessment.getRiskLevel());
        vo.setRuleVersion(assessment.getRuleVersion());
        vo.setFocusDirection(assessment.getFocusDirection());
        boolean hasPhq9 = sources.stream().anyMatch(source -> "PHQ9".equals(source.getScaleType()));
        vo.setSafetyConcern(hasPhq9 ? assessment.getSafetyConcern() : null);
        vo.setReviewRequired(assessment.getReviewRequired());
        vo.setReviewReasons(assessment.getReviewReasons()==null?List.of():JSONUtil.toList(assessment.getReviewReasons(),String.class));
        if (assessment.getIntakeSnapshot()!=null) {
            var snapshot=JSONUtil.parseObj(assessment.getIntakeSnapshot());
            var fields=new java.util.HashMap<String,String>();
            for (String field:List.of("duration","impact","helpSeeking")) fields.put(field,snapshot.getStr(field));
            vo.setIntakeSnapshot(fields);
        }
        vo.setCreatedAt(assessment.getCreatedAt());
        return vo;
    }

    public static ScaleResultVO scaleResult(ScaleRecord record) {
        ScaleResultVO vo = new ScaleResultVO();
        vo.setId(record.getId());
        vo.setScaleType(record.getScaleType());
        vo.setQuestionnaireVersion(record.getQuestionnaireVersion());
        vo.setTotalScore(record.getTotalScore());
        vo.setSeverity(record.getSeverity());
        vo.setCreatedAt(record.getCreatedAt());
        return vo;
    }
}
