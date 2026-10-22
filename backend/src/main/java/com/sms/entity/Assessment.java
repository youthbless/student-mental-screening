package com.sms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("assessment")
public class Assessment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long scaleRecordId;

    /** 保存当时参与合并的记录，后续作答不改变历史报告依据。 */
    private Long otherScaleRecordId;

    private String riskReason;

    private String aiSummary;

    private String aiSuggestion;

    /** 风险等级由风险引擎计算，非 AI 判断 */
    private String riskLevel;
    private String ruleVersion;
    private String focusDirection;
    private Boolean safetyConcern;
    private Boolean reviewRequired;
    private String reviewReasons;
    private String intakeSnapshot;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
