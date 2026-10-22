package com.sms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminUserRoleRequest {
    @NotBlank(message = "请选择角色")
    @Pattern(regexp = "STUDENT|COUNSELOR|ADMIN", message = "角色只能为学生、教师或管理员")
    private String role;

    @Size(max = 50, message = "学号最多 50 个字符")
    private String studentNo;
}
