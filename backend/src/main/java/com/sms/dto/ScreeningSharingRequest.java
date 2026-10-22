package com.sms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScreeningSharingRequest {
    @NotNull private Boolean shareSummary;
}
