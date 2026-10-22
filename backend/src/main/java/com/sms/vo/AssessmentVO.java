package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class AssessmentVO {

    private Long id;

    private String scaleType;

    private Integer totalScore;

    private String severity;

    private String aiSummary;

    private String aiSuggestion;

    private String riskLevel;
    private String ruleVersion;
    private String focusDirection;
    private Boolean safetyConcern;
    private Boolean reviewRequired;
    private List<String> reviewReasons;
    private java.util.Map<String,String> intakeSnapshot;

    private String batchId;

    private boolean batchComplete;

    private String riskReason;

    private List<ScaleResultVO> sources;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
