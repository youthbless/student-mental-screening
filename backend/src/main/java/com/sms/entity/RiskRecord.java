package com.sms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("risk_record")
public class RiskRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long assessmentId;

    /** RED / YELLOW */
    private String level;

    private String reason;

    /** PENDING / REVIEWED */
    private String status;

    private Long reviewerId;

    private String reviewRemark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
