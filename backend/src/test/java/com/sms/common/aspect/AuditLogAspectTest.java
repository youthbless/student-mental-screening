package com.sms.common.aspect;

import com.sms.common.*;
import com.sms.controller.AuthController;
import com.sms.dto.*;
import com.sms.entity.AuditLog;
import com.sms.mapper.AuditLogMapper;
import com.sms.security.*;
import com.sms.vo.*;
import jakarta.servlet.http.*;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuditLogAspectTest {
    AuditLogMapper logs;
    HttpServletRequest request;
    AuditLogAspect aspect;
    @BeforeEach void setup(){logs=mock(AuditLogMapper.class);request=mock(HttpServletRequest.class);aspect=new AuditLogAspect(logs,request);when(request.getRemoteAddr()).thenReturn("127.0.0.1");}
    @AfterEach void cleanup(){UserContext.clear();}
    @Test void successfulLoginUsesVerifiedReturnIdentityAndNeverSerializesArgsOrToken() throws Exception {
        UserContext.set(new CurrentUser(99L,"stale","ADMIN","旧上下文",0L));
        var jp=point("login",LoginRequest.class,HttpServletRequest.class,HttpServletResponse.class);aspect.afterAuditMethod(jp,success(7));
        verify(logs).insert(argThat((AuditLog row)->row.getUserId()==7&&"用户登录".equals(row.getAction())&&row.getDetail()==null));
        verify(jp,never()).getArgs();assertEquals(99L,UserContext.getUserId());
    }
    @Test void successfulRegistrationRecordsCreatedAccountId() throws Exception {
        aspect.afterAuditMethod(point("register",RegisterRequest.class,HttpServletRequest.class,HttpServletResponse.class),success(8));
        verify(logs).insert(argThat((AuditLog row)->row.getUserId()==8&&row.getDetail()==null&&"学生注册".equals(row.getAction())));
    }
    @Test void logoutUsesAuthenticatedContext() throws Exception {
        UserContext.set(new CurrentUser(3L,"student","STUDENT","学生",0L));
        aspect.afterAuditMethod(point("logout",HttpServletRequest.class,HttpServletResponse.class),Result.success());
        verify(logs).insert(argThat((AuditLog row)->row.getUserId()==3&&"用户登出".equals(row.getAction())));
    }
    @Test void failedOrUnrecognizedResultDoesNotCreateSuccessLookingAudit() throws Exception {
        var jp=point("register",RegisterRequest.class,HttpServletRequest.class,HttpServletResponse.class);
        aspect.afterAuditMethod(jp,Result.fail(1005,"限流"));aspect.afterAuditMethod(jp,null);aspect.afterAuditMethod(jp,"unknown");
        verifyNoInteractions(logs);
    }
    @Test void missingLoginIdentityIsNotGuessedFromRequestOrContextAndProxyHeadersAreIgnored() throws Exception {
        var jp=point("login",LoginRequest.class,HttpServletRequest.class,HttpServletResponse.class);aspect.afterAuditMethod(jp,Result.success(new LoginResponse()));verifyNoInteractions(logs);
        aspect.afterAuditMethod(jp,success(9));verify(request,never()).getHeader(anyString());
        verify(logs).insert(argThat((AuditLog row)->"127.0.0.1".equals(row.getIp())));
    }
    @Test void auditFailureRemainsBestEffortWithoutBreakingSuccessfulAuthentication() throws Exception {
        var jp=point("login",LoginRequest.class,HttpServletRequest.class,HttpServletResponse.class);doThrow(new IllegalStateException("sensitive SQL text")).when(logs).insert(any(AuditLog.class));
        assertDoesNotThrow(()->aspect.afterAuditMethod(jp,success(7)));
    }
    JoinPoint point(String name,Class<?>...types) throws Exception {
        var jp=mock(JoinPoint.class);var signature=mock(MethodSignature.class);when(jp.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(AuthController.class.getMethod(name,types));return jp;
    }
    Result<LoginResponse> success(long id){var user=new UserVO();user.setId(id);return Result.success(new LoginResponse("SECRET-TOKEN",user,false));}
}
