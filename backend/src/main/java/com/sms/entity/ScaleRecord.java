package com.sms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("scale_record")
public class ScaleRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String batchId;

    private String scaleType;
    private String questionnaireVersion;

    /** 各题得分 JSON 数组，如 [0,1,2,0,...] */
    private String answers;

    private Integer totalScore;

    private String severity;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
