package com.sms.service.shared;

import com.sms.entity.AuditLog;
import com.sms.mapper.AuditLogMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** 业务审计日志的公共写入点。detail 由调用方按业务组织，不得包含密码等敏感内容。 */
@Component
public class AuditLogWriter {
    private final AuditLogMapper logs;

    public AuditLogWriter(AuditLogMapper logs) {
        this.logs = logs;
    }

    public void write(Long userId, String action, String detail) {
        write(userId, action, detail, LocalDateTime.now());
    }

    /** 审计时间须与同一业务流程中的其他写入保持一致时，由调用方传入时间。 */
    public void write(Long userId, String action, String detail, LocalDateTime createdAt) {
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setAction(action);
        log.setDetail(detail);
        log.setCreatedAt(createdAt);
        logs.insert(log);
    }
}
