package com.sms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class AdminUserCreateRequest {
    @NotBlank(message = "用户名不能为空")
    @Size(max = 50, message = "用户名最多 50 个字符")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 64, message = "密码须为 8–64 个字符")
    @ToString.Exclude
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名最多 50 个字符")
    private String realName;

    @NotBlank(message = "请选择角色")
    @Pattern(regexp = "STUDENT|COUNSELOR|ADMIN", message = "角色只能为学生、教师或管理员")
    private String role;

    @Size(max = 50, message = "学号最多 50 个字符")
    private String studentNo;

    @Size(max = 20, message = "联系方式最多 20 个字符")
    private String phone;
}
