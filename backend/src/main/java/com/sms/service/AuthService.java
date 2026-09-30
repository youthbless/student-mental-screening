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

import java.time.LocalDateTime;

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
        if (user == null || !BCRYPT.matches(req.getPassword(), user.getPassword())) {
            throw new BizException(ResultCode.LOGIN_FAILED);
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole(), user.getRealName());
        boolean consentAgreed = consentService.hasAgreed(user.getId());
        return new LoginResponse(token, toVO(user), consentAgreed);
    }

    /**
     * 学生注册：创建账号并自动登录，返回 JWT
     */
    public LoginResponse register(RegisterRequest req) {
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
        userMapper.insert(user);

        // 签发 JWT，自动登录
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole(), user.getRealName());
        boolean consentAgreed = consentService.hasAgreed(user.getId());
        return new LoginResponse(token, toVO(user), consentAgreed);
    }

    public UserVO me(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return toVO(user);
    }

    private UserVO toVO(User u) {
        UserVO vo = new UserVO();
        vo.setId(u.getId());
        vo.setUsername(u.getUsername());
        vo.setRealName(u.getRealName());
        vo.setRole(u.getRole());
        vo.setStudentNo(u.getStudentNo());
        vo.setPhone(u.getPhone());
        return vo;
    }
}
