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

    /** 新版为 {@link com.sms.common.enums.RiskRecordLevel} 的名称；RED / YELLOW 仅保留历史语义。 */
    private String level;
    private String batchId;
    private Long taskId;
    private String ruleVersion;

    private String reason;

    /** {@link com.sms.common.enums.RiskRecordStatus} 的名称 */
    private String status;

    private Long reviewerId;

    private String reviewRemark;
    private String reviewSuggestion;
    private Long reviewVersion;
    private Long reviewBasisVersion;
    private LocalDateTime reviewUpdatedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
