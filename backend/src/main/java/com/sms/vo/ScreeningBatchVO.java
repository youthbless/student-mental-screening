package com.sms.vo;

import lombok.Data;

import java.util.List;

@Data
public class ScreeningBatchVO {
    private String batchId;
    private List<ScaleResultVO> records;
    private boolean complete;
    private Long assessmentId;
    private Boolean safetyConcern;
}
