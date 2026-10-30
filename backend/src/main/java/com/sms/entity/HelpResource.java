package com.sms.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("help_resource")
public class HelpResource {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String resourceName;
    private String contact;
    private String description;
    private Boolean enabled;
    private Long revision;
    private String verificationBasis;
    private LocalDate verifiedOn;
    private Long verifiedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifiedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
