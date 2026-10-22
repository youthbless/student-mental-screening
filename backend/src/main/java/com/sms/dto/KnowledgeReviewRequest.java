package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.LocalDate;

@Data
public class KnowledgeReviewRequest {
    @NotNull(message = "缺少修订号，请刷新") @PositiveOrZero
    private Long expectedRevision;
    @NotBlank(message = "专业审核人不能为空") @Size(max = 80, message = "审核人最多 80 字")
    private String reviewerName;
    @NotNull(message = "审核日期不能为空") @PastOrPresent(message = "审核日期不能晚于今天")
    private LocalDate reviewedOn;
    @NotBlank(message = "审核依据不能为空") @Size(max = 500, message = "审核依据最多 500 字")
    private String reviewEvidence;
}
