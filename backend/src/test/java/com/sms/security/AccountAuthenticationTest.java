package com.sms.security;

import com.sms.common.BizException;
import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountAuthenticationTest {
    private static final String SECRET = "test-only-secret-with-at-least-thirty-two-bytes";
    JwtUtil jwt;
    UserMapper users;
    AuthInterceptor interceptor;
    User account;

    @BeforeEach void setup() {
        jwt = new JwtUtil();
        ReflectionTestUtils.setField(jwt, "secret", SECRET);
        ReflectionTestUtils.setField(jwt, "expireHours", 24L);
        users = mock(UserMapper.class);
        interceptor = new AuthInterceptor(jwt, users);
        ReflectionTestUtils.setField(interceptor, "header", "Authorization");
        ReflectionTestUtils.setField(interceptor, "prefix", "Bearer ");
        account = new User(); account.setId(7L); account.setUsername("admin"); account.setRole("ADMIN");
        when(users.selectById(7L)).thenReturn(account);
    }

    @AfterEach void clear() { UserContext.clear(); }

    @Test void validCookieAuthenticatesAndContextIsCleanedAfterRequest() throws Exception {
        assertTrue(invoke(token("ADMIN", 0L), "admin"));
        assertEquals(7L, UserContext.getUserId());
        interceptor.afterCompletion(null, null, null, null);
        assertNull(UserContext.get());
    }

    @Test void browserRequestRejectsCookieForDifferentAccount() throws Exception {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("sms_token", token("ADMIN", 0L)));
        request.addHeader("X-SMS-User-Id", "8");
        assertEquals(401, assertThrows(BizException.class, () ->
                interceptor.preHandle(request, new MockHttpServletResponse(), handler("admin"))).getCode());
        assertNull(UserContext.get());

        request.removeHeader("X-SMS-User-Id");
        request.addHeader("X-SMS-User-Id", "7");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handler("admin")));
        assertEquals(7L, UserContext.getUserId());
    }

    @Test void disabledOrDeletedAccountCannotReuseAValidSignedToken() {
        account.setEnabled(false);
        assertUnauthorized(token("ADMIN", 0L));
        when(users.selectById(7L)).thenReturn(null);
        assertUnauthorized(token("ADMIN", 0L));
    }

    @Test void resetOrStatusChangeRejectsEarlierSessionVersion() {
        account.setTokenVersion(2L);
        assertUnauthorized(token("ADMIN", 0L));
        assertUnauthorized(token("ADMIN", 1L));
        assertDoesNotThrow(() -> invoke(token("ADMIN", 2L), "admin"));
    }

    @Test void roleChangeCannotReuseFormerAdminToken() {
        account.setRole("STUDENT");
        assertUnauthorized(token("ADMIN", 0L));
    }

    @Test void studentAndTeacherCannotEnterAdminOnlyHandler() {
        for (String role : new String[]{"STUDENT", "COUNSELOR"}) {
            account.setRole(role);
            assertEquals(403, assertThrows(BizException.class, () -> invoke(token(role, 0L), "admin")).getCode());
            assertNull(UserContext.get());
        }
    }

    @Test void deploymentRejectsLegacyTokensWithoutSessionVersion() {
        String legacy = Jwts.builder().subject("admin").claim("userId", 7L).claim("role", "ADMIN")
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
        assertUnauthorized(legacy);
    }

    @Test void bearerClientStillWorksAndTamperedTokenFails() throws Exception {
        var request = new MockHttpServletRequest(); request.addHeader("Authorization", "Bearer " + token("ADMIN", 0L));
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), handler("admin")));
        assertUnauthorized("invalid.signed.token");
    }

    private String token(String role, long version) { return jwt.generateToken(7L, "admin", role, "管理员", version); }
    private HandlerMethod handler(String name) throws Exception { return new HandlerMethod(new Endpoint(), Endpoint.class.getMethod(name)); }
    private boolean invoke(String token, String method) throws Exception {
        var request = new MockHttpServletRequest(); request.setCookies(new Cookie("sms_token", token));
        return interceptor.preHandle(request, new MockHttpServletResponse(), handler(method));
    }
    private void assertUnauthorized(String token) {
        assertEquals(401, assertThrows(BizException.class, () -> invoke(token, "admin")).getCode());
        assertNull(UserContext.get());
    }
    public static class Endpoint { @RequireRole({"ADMIN"}) public void admin() {} }
}
