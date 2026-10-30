package com.sms.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/** API 仅在所有启动检查与初始化完成后接收业务请求。 */
@Component
public class ReadinessInterceptor implements HandlerInterceptor {
    private volatile boolean ready;

    @EventListener(ApplicationReadyEvent.class)
    public void applicationReady() {
        ready = true;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (ready) return true;
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Retry-After", "2");
        response.getWriter().write("{\"code\":503,\"message\":\"服务正在启动，请稍后重试\",\"data\":null}");
        return false;
    }
}
