package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class HelpResourceSaveRequest {
    @PositiveOrZero(message = "修订号不正确")
    private Long expectedRevision;
    @NotBlank(message = "资源名称不能为空") @Size(max = 80, message = "资源名称最多 80 字")
    private String resourceName;
    @NotBlank(message = "联系方式不能为空") @Size(max = 200, message = "联系方式最多 200 字")
    private String contact;
    @NotBlank(message = "求助说明不能为空") @Size(max = 1000, message = "求助说明最多 1000 字")
    private String description;
}
