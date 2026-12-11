package com.sms.service.shared;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class PasswordLoginBoundaryTest {
    @Test
    void overlongPasswordMustNotMatchAnExisting72BytePassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String existing = "界".repeat(24);
        String hash = encoder.encode(existing);
        assertTrue(encoder.matches(existing + "x", hash), "复现底层 BCrypt 截断行为");
        assertTrue(AuthService.matchesPassword(existing, hash));
        assertFalse(AuthService.matchesPassword(existing + "x", hash));
        assertFalse(AuthService.matchesPassword(null, hash));
    }
}
