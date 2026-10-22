package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class SchoolClassSaveRequest {
    @NotBlank(message = "班级名称不能为空")
    @Size(max = 80, message = "班级名称最多 80 个字符")
    private String className;
    @NotNull(message = "请选择负责教师")
    @Positive(message = "教师账号 ID 不正确")
    private Long teacherId;
}
