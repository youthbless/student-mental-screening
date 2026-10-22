package com.sms.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("screening_intake")
public class ScreeningIntake {
    @TableId(value="batch_id", type=IdType.INPUT)
    private String batchId;
    private Long userId;
    private Long taskId;
    /** 仅本人接口解密，不发送给模型，不进入教师 VO。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    private String narrative;
    private String duration;
    private String impact;
    private String helpSeeking;
    private Boolean adultConfirmed;
    private Boolean shareSummary;
    private String ruleVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
