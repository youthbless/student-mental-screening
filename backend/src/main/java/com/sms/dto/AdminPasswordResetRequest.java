package com.sms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class AdminPasswordResetRequest {
    @NotBlank(message = "新密码不能为空")
    @Size(min = 8, max = 64, message = "密码须为 8–64 个字符")
    @ToString.Exclude
    private String password;
}
