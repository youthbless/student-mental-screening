package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RiskRecordVO {

    private Long id;

    private Long userId;

    /** 脱敏后的姓名 */
    private String realName;

    private String studentNo;

    private Long classId;

    private String className;

    private String level;
    private Long taskId;
    private String taskTitle;
    private String ruleVersion;

    /** AVAILABLE / LEGACY / UNSUPPORTED_VERSION / UNAVAILABLE */
    private String evidenceStatus;
    private Integer phq9Score;
    private String phq9Severity;
    private String phq9QuestionnaireVersion;
    private LocalDateTime phq9SubmittedAt;
    private Integer gad7Score;
    private String gad7Severity;
    private String gad7QuestionnaireVersion;
    private LocalDateTime gad7SubmittedAt;
    private Integer reviewCutoff;
    private Boolean phq9CutoffHit;
    private Boolean gad7CutoffHit;
    private Boolean safetyConcern;
    private Boolean reviewRequired;
    private LocalDateTime evidenceCreatedAt;

    private String reason;

    private String status;

    private String reviewRemark;
    private String reviewSuggestion;
    private Long reviewVersion;
    private Boolean reviewEvidenceChanged;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewUpdatedAt;

    /** 脱敏后的审核人姓名 */
    private String reviewerName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
}
