package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class KnowledgeSaveRequest {
    @PositiveOrZero(message = "修订号不正确")
    private Long expectedRevision;
    @NotBlank(message = "标题不能为空") @Size(max = 120, message = "标题最多 120 字")
    private String title;
    @NotBlank(message = "类别不能为空") @Size(max = 80, message = "类别最多 80 字")
    private String category;
    @NotBlank(message = "常见表现不能为空") @Size(max = 5000, message = "常见表现最多 5000 字")
    private String manifestations;
    @NotBlank(message = "专业评估说明不能为空") @Size(max = 5000, message = "专业评估说明最多 5000 字")
    private String assessmentGuide;
    @NotBlank(message = "适用范围不能为空") @Size(max = 1000, message = "适用范围最多 1000 字")
    private String applicability;
    @NotBlank(message = "来源名称不能为空") @Size(max = 200, message = "来源名称最多 200 字")
    private String sourceName;
    @NotBlank(message = "来源网址不能为空") @Size(max = 1000, message = "来源网址最多 1000 字")
    private String sourceUrl;
}
