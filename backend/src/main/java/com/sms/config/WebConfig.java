package com.sms.config;

import com.sms.security.AuthInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Web MVC 配置：拦截器 + 跨域 + 安全响应头
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final ReadinessInterceptor readinessInterceptor;
    private final String[] corsOrigins;

    public WebConfig(AuthInterceptor authInterceptor, ReadinessInterceptor readinessInterceptor,
                     @Value("${sms.cors.origins:http://localhost:5173,http://127.0.0.1:5173}") String corsOrigins) {
        this.authInterceptor = authInterceptor;
        this.readinessInterceptor = readinessInterceptor;
        // 支持逗号分隔的多个来源，防止 NPE
        this.corsOrigins = (corsOrigins != null && !corsOrigins.isEmpty())
                ? corsOrigins.split(",")
                : new String[]{"http://localhost:5173"};
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(readinessInterceptor).addPathPatterns("/api/**").order(0);
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/login", "/api/auth/register", "/api/auth/registration", "/error")
                .order(1);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(corsOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 安全响应头过滤器：添加 X-Content-Type-Options、X-Frame-Options、CSP 等
     */
    @org.springframework.context.annotation.Bean
    public OncePerRequestFilter securityHeadersFilter() {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request,
                                            HttpServletResponse response,
                                            FilterChain filterChain) throws ServletException, IOException {
                // 防 MIME 类型嗅探
                response.setHeader("X-Content-Type-Options", "nosniff");
                // 防点击劫持
                response.setHeader("X-Frame-Options", "DENY");
                // 内容安全策略
                response.setHeader("Content-Security-Policy",
                        "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:;");
                // HSTS（强制 HTTPS）
                response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
                // 禁用浏览器内置 XSS 过滤器（现代浏览器已废弃，但设置更安全）
                response.setHeader("X-XSS-Protection", "0");
                // 控制 Referrer 信息
                response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
                // 权限策略（限制浏览器功能）
                response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
                filterChain.doFilter(request, response);
            }
        };
    }
}
