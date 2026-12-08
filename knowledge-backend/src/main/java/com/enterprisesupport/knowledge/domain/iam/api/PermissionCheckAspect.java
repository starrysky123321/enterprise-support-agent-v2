package com.enterprisesupport.knowledge.domain.iam.api;

import com.enterprisesupport.knowledge.domain.iam.service.RbacPermissionService;

import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import java.util.Arrays;
import java.util.Collection;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.*;

@Aspect
@Component
public class PermissionCheckAspect {
    private final RbacPermissionService rbac;
    public PermissionCheckAspect(RbacPermissionService rbac) { this.rbac = rbac; }
    @Around("@annotation(required)")
    public Object check(ProceedingJoinPoint call, RequirePermission required) throws Throwable {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) || !(attrs.getRequest().getAttribute(AccessGrant.ATTRIBUTE) instanceof AccessGrant grant)) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        Object cached = attrs.getRequest().getAttribute("permissions");
        Collection<?> permissions = cached instanceof Collection<?> col ? col : rbac.resolve(grant).permissions();
        boolean allowed = !required.value().isBlank() && permissions.contains(required.value());
        allowed |= Arrays.stream(required.anyOf()).anyMatch(permissions::contains);
        if (!allowed) throw new BusinessException(ErrorCode.FORBIDDEN);
        return call.proceed();
    }
}
