package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RiskRecordVO {

    private Long id;

    private Long userId;

    /** 脱敏后的姓名 */
    private String realName;

    private String studentNo;

    private String level;

    private String reason;

    private String status;

    private String reviewRemark;

    /** 脱敏后的审核人姓名 */
    private String reviewerName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
}
