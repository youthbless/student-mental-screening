package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.LocalDate;

@Data
public class HelpResourceStatusRequest {
    @NotNull(message = "缺少修订号，请刷新") @PositiveOrZero(message = "修订号不正确")
    private Long expectedRevision;
    @NotNull(message = "请选择启用状态")
    private Boolean enabled;
    @Size(max = 500, message = "核对依据最多 500 字")
    private String verificationBasis;
    @PastOrPresent(message = "核对日期不能晚于今天")
    private LocalDate verifiedOn;
}
