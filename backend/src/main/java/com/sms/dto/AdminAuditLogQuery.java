package com.sms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

@Data
public class AdminAuditLogQuery {
    @Min(value=1,message="页码须大于 0")
    private int page=1;
    @Min(value=1,message="每页至少 1 条") @Max(value=50,message="每页最多 50 条")
    private int size=10;
    @Positive(message="操作人账号 ID 不正确")
    private Long operatorId;
    @Size(max=50,message="操作人搜索词最多 50 字")
    private String operatorKeyword;
    @Size(max=100,message="操作类型不正确")
    private String action;
    @DateTimeFormat(iso=DateTimeFormat.ISO.DATE)
    private LocalDate startDate;
    @DateTimeFormat(iso=DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
