package com.sms.common.aspect;

import com.sms.common.annotation.AuditLog;
import com.sms.entity.AuditLog;
import com.sms.mapper.AuditLogMapper;
import com.sms.security.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.time.LocalDateTime;

@Slf4j
@Aspect
@Component
public class AuditLogAspect {

    private final AuditLogMapper auditLogMapper;
    private final HttpServletRequest request;

    public AuditLogAspect(AuditLogMapper auditLogMapper, HttpServletRequest request) {
        this.auditLogMapper = auditLogMapper;
        this.request = request;
    }

    @AfterReturning("@annotation(com.sms.common.annotation.AuditLog)")
    public void afterAuditMethod(JoinPoint joinPoint) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            AuditLog annotation = method.getAnnotation(com.sms.common.annotation.AuditLog.class);

            com.sms.security.CurrentUser currentUser = UserContext.get();
            Long userId = currentUser != null ? currentUser.getUserId() : null;

            String detail = buildDetail(joinPoint);

            AuditLog logEntry = new AuditLog();
            logEntry.setUserId(userId);
            logEntry.setAction(annotation.action());
            logEntry.setDetail(detail);
            logEntry.setIp(getClientIp(request));
            logEntry.setCreatedAt(LocalDateTime.now());
            auditLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("审计日志写入失败: {}", e.getMessage());
        }
    }

    private String buildDetail(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Object arg : args) {
            if (arg != null && !(arg instanceof HttpServletRequest) && !(arg instanceof HttpServletResponse)) {
                if (sb.length() > 0) sb.append(", ");
                String s = arg.toString();
                if (s.length() > 200) s = s.substring(0, 200) + "...";
                sb.append(s);
            }
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null) return null;
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty()) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
