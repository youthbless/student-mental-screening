package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.common.enums.Role;
import com.sms.dto.LoginRequest;
import com.sms.dto.RegisterRequest;
import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import com.sms.security.JwtUtil;
import com.sms.vo.LoginResponse;
import com.sms.vo.UserVO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;

@Service
public class AuthService {

    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final ConsentService consentService;

    public AuthService(UserMapper userMapper, JwtUtil jwtUtil, ConsentService consentService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.consentService = consentService;
    }

    public LoginResponse login(LoginRequest req) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, req.getUsername()));
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())
                || !matchesPassword(req.getPassword(), user.getPassword())) {
            throw new BizException(ResultCode.LOGIN_FAILED);
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole(), user.getRealName(), user.getTokenVersion());
        boolean consentAgreed = consentService.hasAgreed(user.getId());
        return new LoginResponse(token, toVO(user), consentAgreed);
    }

    static boolean matchesPassword(String rawPassword, String encodedPassword) {
        return rawPassword != null && rawPassword.getBytes(StandardCharsets.UTF_8).length <= 72
                && BCRYPT.matches(rawPassword, encodedPassword);
    }

    /**
     * 学生注册：创建账号并自动登录，返回 JWT
     */
    public LoginResponse register(RegisterRequest req) {
        AccountPassword.validate(req.getPassword());
        // 用户名唯一性校验
        User existingUser = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, req.getUsername()));
        if (existingUser != null) {
            throw new BizException(ResultCode.USERNAME_EXISTS);
        }

        // 学号唯一性校验
        User existingStudentNo = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getStudentNo, req.getStudentNo()));
        if (existingStudentNo != null) {
            throw new BizException(ResultCode.STUDENT_NO_EXISTS);
        }

        // 创建用户
        User user = new User();
        user.setUsername(req.getUsername());
        user.setPassword(BCRYPT.encode(req.getPassword()));
        user.setRealName(req.getRealName());
        user.setStudentNo(req.getStudentNo());
        user.setRole(Role.STUDENT.name());
        user.setCreatedAt(LocalDateTime.now());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "用户名或学号已存在");
        }

        // 签发 JWT，自动登录
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole(), user.getRealName(), user.getTokenVersion());
        boolean consentAgreed = consentService.hasAgreed(user.getId());
        return new LoginResponse(token, toVO(user), consentAgreed);
    }

    /**
     * 使该账号已签发的 JWT（含响应体或日志中的 Bearer）失效。Cookie 由控制器按相同属性清除。
     */
    public void logout(Long userId) {
        if (userId == null) {
            return;
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            return;
        }
        long current = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        user.setTokenVersion(Math.addExact(current, 1L));
        userMapper.updateById(user);
    }

    public UserVO me(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return toVO(user);
    }

    private UserVO toVO(User u) {
        return UserVO.from(u);
    }
}
