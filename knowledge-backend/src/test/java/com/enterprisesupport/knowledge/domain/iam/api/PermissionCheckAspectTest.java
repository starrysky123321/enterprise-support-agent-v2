package com.enterprisesupport.knowledge.domain.iam.api;

import com.enterprisesupport.knowledge.domain.iam.service.RbacPermissionService;

import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class PermissionCheckAspectTest {
    @RequirePermission("admin:manage") void protectedMethod() { }
    @AfterEach void cleanup() { RequestContextHolder.resetRequestAttributes(); }
    @Test void requiresAuthenticationAndPermission() throws Throwable {
        var rbac = mock(RbacPermissionService.class);
        var aspect = new PermissionCheckAspect(rbac);
        var method = getClass().getDeclaredMethod("protectedMethod");
        var annotation = method.getAnnotation(RequirePermission.class);
        var call = mock(ProceedingJoinPoint.class);
        var request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        assertEquals(ErrorCode.UNAUTHORIZED, assertThrows(BusinessException.class, () -> aspect.check(call, annotation)).getErrorCode());
        var grant = new AccessGrant(null, AccessGrant.Role.MEMBER, null, null);
        request.setAttribute(AccessGrant.ATTRIBUTE, grant);
        when(rbac.resolve(grant)).thenReturn(new RbacPermissionService.EffectivePermissions(List.of("USER"), List.of("ticket:read")),
                new RbacPermissionService.EffectivePermissions(List.of("ADMIN"), List.of("admin:manage")));
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BusinessException.class, () -> aspect.check(call, annotation)).getErrorCode());
        when(call.proceed()).thenReturn("ok");
        assertEquals("ok", aspect.check(call, annotation));
    }
}
