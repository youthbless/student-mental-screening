package com.sms.dto;

import lombok.Data;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

@Data
public class ReviewRequest {

    /** 必须由教师看到的预警版本传回，不能在写入时自动采用最新版本。 */
    @NotNull(message = "请重新打开复核窗口读取当前依据")
    @PositiveOrZero(message = "预警版本不正确")
    private Long expectedVersion;

    @NotBlank(message = "请选择处理建议")
    private String reviewSuggestion;

    @NotBlank(message = "请填写核实说明")
    @Size(max = 500, message = "审核备注最多 500 个字符")
    private String reviewRemark;
}
