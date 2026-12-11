package com.sms.service.teacher;

import com.sms.service.shared.RiskEngine;
import com.sms.common.enums.RiskRecordLevel;
import com.sms.utils.DesensitizeUtil;
import com.sms.mapper.projection.RiskEvidenceRow;
import com.sms.vo.RiskRecordVO;
import java.util.Objects;

/** 仅向负责教师提供量表分数和安全标记，不查询或返回私人复核理由。 */
final class TeacherAlertViewFactory {
    private TeacherAlertViewFactory() {}
    static RiskRecordVO create(RiskEvidenceRow row) {
        var vo=new RiskRecordVO();
        RiskRecordLevel level=RiskRecordLevel.parse(row.getLevel());
        vo.setId(row.getId()); vo.setUserId(row.getUserId());
        vo.setRealName(DesensitizeUtil.maskName(row.getRealName())); vo.setStudentNo(row.getStudentNo());
        vo.setClassId(row.getClassId()); vo.setClassName(row.getClassName());
        vo.setTaskId(row.getTaskId()); vo.setTaskTitle(row.getTaskTitle()); vo.setRuleVersion(row.getRuleVersion());
        vo.setLevel(row.getLevel()); vo.setStatus(row.getStatus()); vo.setReviewRemark(row.getReviewRemark());
        vo.setReviewSuggestion(row.getReviewSuggestion()); vo.setReviewVersion(row.getReviewVersion());
        vo.setReviewUpdatedAt(row.getReviewUpdatedAt()); vo.setReviewEvidenceChanged(row.getReviewEvidenceChanged());
        vo.setReviewerName(DesensitizeUtil.maskName(row.getReviewerName()));
        vo.setCreatedAt(row.getCreatedAt()); vo.setReviewedAt(row.getReviewedAt());
        if (row.getRuleVersion()==null) {
            vo.setEvidenceStatus("LEGACY");
            vo.setReason("旧版预警，生成时的规则参数未完整记录；需人工核实，不按现行界值补算。");
        } else if (!RiskEngine.VERSION.equals(row.getRuleVersion())) {
            vo.setEvidenceStatus("UNSUPPORTED_VERSION");
            vo.setReason("该规则版本尚不支持解释；保留原处理提示，需人工核实。");
        } else if (!Boolean.TRUE.equals(row.getSourceValid())
                || !Objects.equals(row.getRuleVersion(),row.getAssessmentRuleVersion())
                || !Boolean.TRUE.equals(row.getReviewRequired())
                || level == null
                || row.getSafetyConcern()==null
                || (Boolean.TRUE.equals(row.getSafetyConcern()) && row.getPhq9Score()==null)
                || ((level == RiskRecordLevel.SAFETY) != Boolean.TRUE.equals(row.getSafetyConcern()))) {
            vo.setEvidenceStatus("UNAVAILABLE");
            vo.setReason("该条预警的来源或版本依据不完整；保留处理提示，请人工核实。");
        } else {
            vo.setEvidenceStatus("AVAILABLE"); vo.setEvidenceCreatedAt(row.getEvidenceCreatedAt());
            vo.setPhq9Score(row.getPhq9Score()); vo.setPhq9Severity(row.getPhq9Severity());
            vo.setPhq9QuestionnaireVersion(row.getPhq9QuestionnaireVersion()); vo.setPhq9SubmittedAt(row.getPhq9SubmittedAt());
            vo.setGad7Score(row.getGad7Score()); vo.setGad7Severity(row.getGad7Severity());
            vo.setGad7QuestionnaireVersion(row.getGad7QuestionnaireVersion()); vo.setGad7SubmittedAt(row.getGad7SubmittedAt());
            vo.setReviewCutoff(RiskEngine.REVIEW_CUTOFF);
            vo.setPhq9CutoffHit(row.getPhq9Score()==null?null:row.getPhq9Score()>=RiskEngine.REVIEW_CUTOFF);
            vo.setGad7CutoffHit(row.getGad7Score()==null?null:row.getGad7Score()>=RiskEngine.REVIEW_CUTOFF);
            // 无 PHQ-9 来源时不把安全 false 当成已回答安全项。
            vo.setSafetyConcern(row.getPhq9Score()==null?null:row.getSafetyConcern());
            vo.setReviewRequired(row.getReviewRequired());
            vo.setReason(Boolean.TRUE.equals(vo.getSafetyConcern())
                    ? "PHQ-9 安全关注项非零，需及时进一步安全评估；不等同于当前即刻危险。"
                    : "本轮需要人工复核；这里只展示教师可见的量表依据，请联系学生核实。");
        }
        return vo;
    }
}
