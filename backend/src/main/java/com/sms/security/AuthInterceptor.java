package com.sms.security;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * 鉴权拦截器：校验 JWT + 角色
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Value("${jwt.header:Authorization}")
    private String header;

    @Value("${jwt.prefix:Bearer }")
    private String prefix;

    private final JwtUtil jwtUtil;

    public AuthInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        String token = resolveToken(request);
        if (!StringUtils.hasText(token)) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }

        CurrentUser user = jwtUtil.parseToken(token);
        UserContext.set(user);

        // 角色校验
        HandlerMethod hm = (HandlerMethod) handler;
        RequireRole rr = hm.getMethodAnnotation(RequireRole.class);
        if (rr == null) {
            rr = hm.getBeanType().getAnnotation(RequireRole.class);
        }
        if (rr != null && !Arrays.asList(rr.value()).contains(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        // 优先从 httpOnly Cookie 读取（更安全，防 XSS）
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("sms_token".equals(c.getName()) && StringUtils.hasText(c.getValue())) {
                    return c.getValue();
                }
            }
        }
        // 回退到 Authorization Header（兼容 API 客户端）
        String value = request.getHeader(header);
        if (StringUtils.hasText(value) && value.startsWith(prefix)) {
            return value.substring(prefix.length());
        }
        return null;
    }
}

