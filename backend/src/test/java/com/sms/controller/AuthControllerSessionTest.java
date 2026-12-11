package com.sms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sms.common.BizException;
import com.sms.dto.LoginRequest;
import com.sms.dto.RegisterRequest;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import com.sms.service.shared.AuthService;
import com.sms.vo.LoginResponse;
import com.sms.vo.UserVO;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthControllerSessionTest {
    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    void loginSetsCookieAndOmitsJwtFromBody() throws Exception {
        AuthService auth = mock(AuthService.class);
        UserVO user = new UserVO();
        user.setId(7L);
        user.setUsername("student");
        user.setRole("STUDENT");
        when(auth.login(any())).thenReturn(new LoginResponse("header.payload.signature", user, false));
        AuthController controller = new AuthController(auth, 2, true, false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        var result = controller.login(login(), new MockHttpServletRequest(), response);

        assertNull(result.getData().getToken());
        String json = new ObjectMapper().writeValueAsString(result.getData());
        assertFalse(json.contains("header.payload.signature"));
        assertFalse(json.contains("token"));
        Cookie cookie = response.getCookie("sms_token");
        assertEquals("header.payload.signature", cookie.getValue());
        assertCookie(cookie, 2 * 3600, true);
    }

    @Test
    void logoutClearsCookieWithTheSameAttributesAndBumpsSession() {
        AuthService auth = mock(AuthService.class);
        AuthController controller = new AuthController(auth, 2, true, false);
        UserContext.set(new CurrentUser(7L, "student", "STUDENT", "学生", 4L));
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.logout(new MockHttpServletRequest(), response);

        verify(auth).logout(7L);
        Cookie cookie = response.getCookie("sms_token");
        assertEquals("", cookie.getValue());
        assertCookie(cookie, 0, true);
    }

    @Test
    void publicRegistrationIsClosedUnlessEnabled() {
        AuthService auth = mock(AuthService.class);
        AuthController closed = new AuthController(auth, 2, false, false);
        BizException rejected = assertThrows(BizException.class,
                () -> closed.register(register(), new MockHttpServletRequest(), new MockHttpServletResponse()));
        assertEquals(403, rejected.getCode());
        verifyNoInteractions(auth);

        when(auth.register(any())).thenReturn(new LoginResponse("body-token", new UserVO(), false));
        AuthController open = new AuthController(auth, 2, false, true);
        MockHttpServletResponse response = new MockHttpServletResponse();
        var result = open.register(register(), new MockHttpServletRequest(), response);
        assertNull(result.getData().getToken());
        assertEquals("body-token", response.getCookie("sms_token").getValue());
        assertFalse(response.getCookie("sms_token").getSecure());
        assertEquals("Lax", response.getCookie("sms_token").getAttribute("SameSite"));
        assertEquals(false, closed.registration().getData().get("enabled"));
        assertEquals(true, open.registration().getData().get("enabled"));
    }

    private static void assertCookie(Cookie cookie, int maxAge, boolean secure) {
        assertNotNull(cookie);
        assertTrue(cookie.isHttpOnly());
        assertEquals("/", cookie.getPath());
        assertEquals(maxAge, cookie.getMaxAge());
        assertEquals(secure, cookie.getSecure());
        assertEquals("Lax", cookie.getAttribute("SameSite"));
    }

    private static LoginRequest login() {
        LoginRequest request = new LoginRequest();
        request.setUsername("student");
        request.setPassword("StudentPass123!");
        return request;
    }

    private static RegisterRequest register() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("new-student");
        request.setPassword("StudentPass123!");
        request.setRealName("新学生");
        request.setStudentNo("20260001");
        return request;
    }
}
