package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ScaleResultVO {
    private Long id;
    private String scaleType;
    private String questionnaireVersion;
    private Integer totalScore;
    private String severity;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
