package com.sms.vo;

import lombok.Data;

import java.time.LocalDate;

@Data
public class KnowledgeEntryVO {
    private Long articleId;
    private Integer version;
    private String title;
    private String category;
    private String manifestations;
    private String assessmentGuide;
    private String applicability;
    private String sourceName;
    private String sourceUrl;
    private String reviewerName;
    private LocalDate reviewedOn;
}
