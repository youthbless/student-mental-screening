package com.sms.controller;

import com.sms.common.Result;
import com.sms.common.ResultCode;
import com.sms.common.annotation.AuditLogAnnotation;
import com.sms.dto.LoginRequest;
import com.sms.dto.RegisterRequest;
import com.sms.common.BizException;
import com.sms.security.RateLimiter;
import com.sms.security.UserContext;
import com.sms.service.shared.AuthService;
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
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final int expireHours;
    /** 与 application.yml 一致，缺省为 true。本机 HTTP 演示须设 SMS_COOKIE_SECURE=false，否则浏览器不保存 Cookie。 */
    private final boolean cookieSecure;
    private final boolean registrationEnabled;

    public AuthController(AuthService authService,
                          @Value("${jwt.expire-hours:24}") int expireHours,
                          @Value("${sms.cookie.secure:true}") boolean cookieSecure,
                          @Value("${sms.registration.enabled:false}") boolean registrationEnabled) {
        this.authService = authService;
        this.expireHours = expireHours;
        this.cookieSecure = cookieSecure;
        this.registrationEnabled = registrationEnabled;
    }

    @PostMapping("/login")
    @AuditLogAnnotation(action = "用户登录")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req,
                                        HttpServletRequest request,
                                        HttpServletResponse response) {
        if (!RateLimiter.tryAcquireLogin(request.getRemoteAddr())) {
            return Result.fail(ResultCode.RATE_LIMITED);
        }
        LoginResponse loginResp = authService.login(req);
        addAuthCookie(response, loginResp.getToken(), expireHours * 3600);
        loginResp.setToken(null);
        return Result.success(loginResp);
    }

    @GetMapping("/registration")
    public Result<Map<String, Boolean>> registration() {
        return Result.success(Map.of("enabled", registrationEnabled));
    }

    @PostMapping("/register")
    @AuditLogAnnotation(action = "学生注册")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest req,
                                           HttpServletRequest request,
                                           HttpServletResponse response) {
        if (!registrationEnabled) {
            throw new BizException(ResultCode.FORBIDDEN.getCode(), "当前环境未开放学生自助注册");
        }
        // 默认只信任直接连接方；代理转发头可由客户端伪造。
        String ip = request.getRemoteAddr();
        if (ip == null || ip.isBlank() || !RateLimiter.tryAcquireRegister(ip)) {
            return Result.fail(ResultCode.RATE_LIMITED);
        }

        LoginResponse loginResp = authService.register(req);
        addAuthCookie(response, loginResp.getToken(), expireHours * 3600);
        loginResp.setToken(null);
        return Result.success(loginResp);
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.me(UserContext.getUserId()));
    }

    @PostMapping("/logout")
    @AuditLogAnnotation(action = "用户登出")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(UserContext.getUserId());
        addAuthCookie(response, "", 0);
        return Result.success(null);
    }

    /**
     * 写入与清除使用同一组 Path、Secure、HttpOnly、SameSite，避免浏览器留下旧 Cookie。
     */
    private void addAuthCookie(HttpServletResponse response, String value, int maxAge) {
        Cookie cookie = new Cookie("sms_token", value);
        cookie.setHttpOnly(true);
        cookie.setSecure(cookieSecure);
        cookie.setPath("/");
        cookie.setMaxAge(maxAge);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

}
