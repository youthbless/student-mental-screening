package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ScreeningIntakeRequest {
    @Size(max=500, message="困扰自述最多 500 字")
    private String narrative;
    private String duration;
    private String impact;
    private String helpSeeking;
    @NotNull(message="请确认是否已年满 18 周岁")
    private Boolean adultConfirmed;
    @NotNull(message="请选择是否共享摘要")
    private Boolean shareSummary;
}
