package com.sms.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class ScaleSubmitRequest {

    /** PHQ9 / GAD7 */
    @NotBlank(message = "量表类型不能为空")
    private String scaleType;

    @NotNull(message = "作答结果不能为空")
    @Size(min = 1, message = "作答结果不能为空")
    private List<Integer> answers;
}
