package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class KnowledgeStatusRequest {
    @NotNull(message = "缺少修订号，请刷新") @PositiveOrZero
    private Long expectedRevision;
    @NotNull(message = "启用状态不能为空")
    private Boolean enabled;
}
