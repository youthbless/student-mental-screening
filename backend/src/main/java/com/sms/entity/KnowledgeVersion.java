package com.sms.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("knowledge_version")
public class KnowledgeVersion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long articleId;
    private Integer version;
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
    private String reviewerName;
    private LocalDate reviewedOn;
    private String reviewEvidence;
    private Long reviewRecordedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewRecordedAt;
}
