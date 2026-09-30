package com.sms.common.aspect;

import com.sms.common.annotation.AuditLogAnnotation;
import com.sms.entity.AuditLog;
import com.sms.mapper.AuditLogMapper;
import com.sms.security.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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

    @AfterReturning("@annotation(com.sms.common.annotation.AuditLogAnnotation)")
    public void afterAuditMethod(JoinPoint joinPoint) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            AuditLogAnnotation annotation = method.getAnnotation(AuditLogAnnotation.class);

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
                if (!sb.isEmpty()) sb.append(", ");
                // 排除含敏感字段（password/secret/token/key）的参数，防止明文落盘
                String className = arg.getClass().getSimpleName();
                if (containsSensitiveField(arg)) {
                    sb.append(className).append("(***sensitive***)");
                } else {
                    String s = arg.toString();
                    if (s.length() > 200) s = s.substring(0, 200) + "...";
                    sb.append(s);
                }
            }
        }
        return !sb.isEmpty() ? sb.toString() : null;
    }

    /**
     * 判断对象是否包含敏感字段（password/secret/token/key/apiKey）
     */
    private boolean containsSensitiveField(Object arg) {
        try {
            for (java.lang.reflect.Field field : arg.getClass().getDeclaredFields()) {
                String name = field.getName().toLowerCase();
                if (name.contains("password") || name.contains("secret")
                        || name.contains("token") || name.contains("key")
                        || name.contains("apikey")) {
                    return true;
                }
            }
        } catch (Exception ignored) {
            // 反射失败时保守处理，视为敏感
            return true;
        }
        return false;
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
