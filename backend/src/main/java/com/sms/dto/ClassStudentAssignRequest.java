package com.sms.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class ClassStudentAssignRequest {
    // null 表示操作时看到学生尚未分班；服务端拒绝覆盖已经变化的归属。
    @Positive(message = "原班级 ID 不正确")
    private Long expectedClassId;
}
