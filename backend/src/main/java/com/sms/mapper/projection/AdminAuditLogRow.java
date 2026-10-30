package com.sms.mapper.projection;

import lombok.Data;
import java.time.LocalDateTime;

/** SQL 只读取元信息及有界数字提取结果，不传递 detail/ip 原文。 */
@Data
public class AdminAuditLogRow {
    private Long id;
    private Long userId;
    private String operatorUsername;
    private String operatorRealName;
    private Boolean operatorExists;
    private String action;
    private LocalDateTime createdAt;
    private String accountTarget;
    private String classTarget;
    private String knowledgeTarget;
    private String resourceTarget;
    private String contentVersion;
    private String revision;
    private Boolean enabled;
}
