package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class AdminAuditLogVO {
    private Long id;
    private Long userId;
    private String operatorUsername;
    private String operatorRealName;
    private Boolean operatorExists;
    private String action;
    @JsonFormat(pattern="yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    private String targetType;
    private String targetId;
    private String contentVersion;
    private String revision;
    private Boolean enabled;
}
