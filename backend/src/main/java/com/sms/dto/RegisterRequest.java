package com.sms.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Data
public class RegisterRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(max = 50, message = "用户名最多 50 个字符")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 64, message = "密码须为 8–64 个字符")
    private String password;

    @NotBlank(message = "真实姓名不能为空")
    @Size(max = 50, message = "姓名最多 50 个字符")
    private String realName;

    @NotBlank(message = "学号不能为空")
    @Size(max = 50, message = "学号最多 50 个字符")
    private String studentNo;
}
