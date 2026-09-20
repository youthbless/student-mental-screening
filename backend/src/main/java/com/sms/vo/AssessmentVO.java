package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AssessmentVO {

    private Long id;

    private String scaleType;

    private Integer totalScore;

    private String severity;

    private String aiSummary;

    private String aiSuggestion;

    private String riskLevel;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
