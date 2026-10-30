package com.sms.common.aspect;

import com.sms.common.annotation.AuditLogAnnotation;
import com.sms.entity.AuditLog;
import com.sms.common.Result;
import com.sms.vo.LoginResponse;
import com.sms.mapper.AuditLogMapper;
import com.sms.security.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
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

    @AfterReturning(pointcut="@annotation(com.sms.common.annotation.AuditLogAnnotation)",returning="result")
    public void afterAuditMethod(JoinPoint joinPoint,Object result) {
        try {
            if (!(result instanceof Result<?> response) || response.getCode()!=200) return;
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            AuditLogAnnotation annotation = method.getAnnotation(AuditLogAnnotation.class);
            if(annotation==null)return;
            String action=annotation.action();
            Long userId;
            if("用户登录".equals(action)||"学生注册".equals(action)) {
                // 公开认证接口没有 UserContext，只采用成功认证结果中的身份，不猜请求用户名。
                if(!(response.getData() instanceof LoginResponse login)||login.getUser()==null||login.getUser().getId()==null)return;
                userId=login.getUser().getId();
            } else if("用户登出".equals(action)) userId=UserContext.getUserId();
            else return;

            AuditLog logEntry = new AuditLog();
            logEntry.setUserId(userId);
            logEntry.setAction(action);
            // 不记录请求参数、返回令牌或代理头；旧 detail/ip 留存但不进入管理员读取投影。
            String peer=request==null?null:request.getRemoteAddr();
            logEntry.setIp(peer!=null&&peer.length()<=50?peer:null);
            logEntry.setCreatedAt(LocalDateTime.now());
            auditLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("认证审计日志写入失败");
        }
    }
}
