package com.sms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminUserStatusRequest {
    @NotNull(message = "请指定启用或停用")
    private Boolean enabled;
}
