package com.sms.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

@Data
public class ScaleSubmitRequest {

    @NotBlank(message = "筛查批次不能为空")
    @Pattern(regexp = "(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$",
            message = "筛查批次格式不正确")
    private String batchId;

    /** PHQ9 / GAD7 */
    @NotBlank(message = "量表类型不能为空")
    private String scaleType;

    @NotNull(message = "作答结果不能为空")
    @Size(min = 1, message = "作答结果不能为空")
    private List<Integer> answers;
}
