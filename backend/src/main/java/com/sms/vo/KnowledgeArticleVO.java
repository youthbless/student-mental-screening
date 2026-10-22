package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class KnowledgeArticleVO {
    private Long id;
    private Integer currentVersion;
    private Long revision;
    private Boolean enabled;
    private String title;
    private String category;
    private String manifestations;
    private String assessmentGuide;
    private String applicability;
    private String sourceName;
    private String sourceUrl;
    private Long createdBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
    private String reviewerName;
    private LocalDate reviewedOn;
    private String reviewEvidence;
    private Long reviewRecordedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewRecordedAt;
}
