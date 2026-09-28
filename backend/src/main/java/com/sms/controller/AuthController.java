package com.sms.controller;

import com.sms.common.Result;
import com.sms.common.annotation.AuditLog;
import com.sms.dto.LoginRequest;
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

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final int expireHours;

    public AuthController(AuthService authService,
                          @Value("${jwt.expire-hours:24}") int expireHours) {
        this.authService = authService;
        this.expireHours = expireHours;
    }

    @PostMapping("/login")
    @AuditLog(action = "用户登录")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req,
                                        HttpServletResponse response) {
        LoginResponse loginResp = authService.login(req);
        // 将 JWT 设置为 httpOnly Cookie，防止 XSS 窃取
        Cookie cookie = new Cookie("sms_token", loginResp.getToken());
        cookie.setHttpOnly(true);
        cookie.setSecure(true);           // 生产环境启用 HTTPS
        cookie.setPath("/");
        cookie.setMaxAge(expireHours * 3600);
        cookie.setSameSite("Lax");        // 部分 CSRF 防护
        response.addCookie(cookie);
        return Result.success(loginResp);
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.me(UserContext.getUserId()));
    }

    @PostMapping("/logout")
    @AuditLog(action = "用户登出")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        // 清除 Cookie
        Cookie cookie = new Cookie("sms_token", null);
        cookie.setHttpOnly(true);
        cookie.setSecure(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return Result.success(null);
    }
}

