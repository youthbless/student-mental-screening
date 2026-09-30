package com.sms.controller;

import com.sms.common.Result;
import com.sms.common.ResultCode;
import com.sms.common.annotation.AuditLogAnnotation;
import com.sms.dto.LoginRequest;
import com.sms.dto.RegisterRequest;
import com.sms.security.RateLimiter;
import com.sms.security.UserContext;
import com.sms.service.AuthService;
import com.sms.vo.LoginResponse;
import com.sms.vo.UserVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final int expireHours;
    private final boolean cookieSecure;

    public AuthController(AuthService authService,
                          @Value("${jwt.expire-hours:24}") int expireHours,
                          @Value("${sms.cookie.secure:false}") boolean cookieSecure) {
        this.authService = authService;
        this.expireHours = expireHours;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/login")
    @AuditLogAnnotation(action = "用户登录")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req,
                                        HttpServletResponse response) {
        LoginResponse loginResp = authService.login(req);
        setAuthCookie(response, loginResp.getToken());
        return Result.success(loginResp);
    }

    @PostMapping("/register")
    @AuditLogAnnotation(action = "学生注册")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest req,
                                           HttpServletRequest request,
                                           HttpServletResponse response) {
        // IP 限流防刷
        String ip = getClientIp(request);
        if (!RateLimiter.tryAcquireRegister(ip)) {
            return Result.fail(ResultCode.RATE_LIMITED);
        }

        LoginResponse loginResp = authService.register(req);
        setAuthCookie(response, loginResp.getToken());
        return Result.success(loginResp);
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.me(UserContext.getUserId()));
    }

    @PostMapping("/logout")
    @AuditLogAnnotation(action = "用户登出")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        Cookie cookie = new Cookie("sms_token", null);
        cookie.setHttpOnly(true);
        cookie.setSecure(cookieSecure);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return Result.success(null);
    }

    private void setAuthCookie(HttpServletResponse response, String token) {
        // 使用 Cookie 对象设置属性，避免手动拼接导致的 CRLF 注入风险
        Cookie cookie = new Cookie("sms_token", token);
        cookie.setHttpOnly(true);
        cookie.setSecure(cookieSecure);
        cookie.setPath("/");
        cookie.setMaxAge(expireHours * 3600);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多级代理取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
