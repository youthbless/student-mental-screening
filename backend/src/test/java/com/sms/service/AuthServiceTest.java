package com.sms.service;

import com.sms.common.BizException;
import com.sms.dto.LoginRequest;
import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import com.sms.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    @Test void disabledAccountCannotLogInEvenWithCorrectPassword() {
        UserMapper users = mock(UserMapper.class);
        JwtUtil jwt = mock(JwtUtil.class);
        ConsentService consent = mock(ConsentService.class);
        User user = account(); user.setEnabled(false);
        when(users.selectOne(any())).thenReturn(user);
        assertThrows(BizException.class, () -> new AuthService(users, jwt, consent).login(request()));
        verifyNoInteractions(jwt, consent);
    }

    @Test void loginUsesCurrentDatabaseSessionVersionAndNeverReturnsPassword() {
        UserMapper users = mock(UserMapper.class);
        JwtUtil jwt = mock(JwtUtil.class);
        ConsentService consent = mock(ConsentService.class);
        User user = account(); user.setTokenVersion(4L);
        when(users.selectOne(any())).thenReturn(user);
        when(jwt.generateToken(7L, "student", "STUDENT", "测试学生", 4L)).thenReturn("signed-token");
        var result = new AuthService(users, jwt, consent).login(request());
        assertEquals("signed-token", result.getToken());
        assertTrue(result.getUser().getEnabled());
        assertFalse(result.getUser().toString().contains(user.getPassword()));
    }

    @Test void logoutBumpsTokenVersionSoEarlierBearerStopsMatching() {
        UserMapper users = mock(UserMapper.class);
        User user = account(); user.setTokenVersion(4L);
        when(users.selectById(7L)).thenReturn(user);
        new AuthService(users, mock(JwtUtil.class), mock(ConsentService.class)).logout(7L);
        assertEquals(5L, user.getTokenVersion());
        verify(users).updateById(user);
    }

    private User account() {
        User user = new User(); user.setId(7L); user.setUsername("student");
        user.setRole("STUDENT"); user.setRealName("测试学生");
        user.setPassword(new BCryptPasswordEncoder().encode("StudentPass123!")); return user;
    }
    private LoginRequest request() {
        LoginRequest request = new LoginRequest(); request.setUsername("student"); request.setPassword("StudentPass123!");
        return request;
    }
}
