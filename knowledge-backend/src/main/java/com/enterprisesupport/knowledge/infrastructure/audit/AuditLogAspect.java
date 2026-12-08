package com.enterprisesupport.knowledge.infrastructure.audit;

import com.enterprisesupport.knowledge.infrastructure.web.TraceIdFilter;
import com.enterprisesupport.knowledge.infrastructure.audit.AuditLogEntity;
import com.enterprisesupport.knowledge.infrastructure.audit.AuditLogMapper;
import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;
import jakarta.servlet.http.HttpServletRequest;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuditLogAspect {
    private static final Logger log = LoggerFactory.getLogger(AuditLogAspect.class);
    private final AuditLogMapper mapper;
    private final ThreadPoolExecutor executor;
    public AuditLogAspect(AuditLogMapper mapper, @Qualifier("auditLogExecutor") ThreadPoolExecutor executor) {
        this.mapper = mapper;
        this.executor = executor;
    }
    @Around("@annotation(annotation)")
    public Object around(ProceedingJoinPoint joinPoint, AuditLog annotation) throws Throwable {
        long start = System.nanoTime();
        AuditLogEntity entry = new AuditLogEntity();
        entry.setAction(annotation.action());
        entry.setResourceType(annotation.resourceType());
        entry.setTraceId(MDC.get(TraceIdFilter.MDC_KEY));
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            entry.setRequestMethod(request.getMethod());
            entry.setRequestUri(request.getRequestURI());
            // Do not trust forwarded headers unless a trusted proxy has already resolved them.
            entry.setClientIp(request.getRemoteAddr());
            Object grant = request.getAttribute(AccessGrant.ATTRIBUTE);
            if (grant instanceof AccessGrant access) entry.setOperatorAccountId(access.accountId());
            Object name = request.getAttribute("operatorName");
            if (name != null) entry.setOperatorName(name.toString());
            Object resourceId = request.getAttribute("resourceId");
            if (resourceId != null) entry.setResourceId(resourceId.toString());
        }
        try {
            Object result = joinPoint.proceed();
            entry.setSuccess(true);
            return result;
        } catch (Throwable failure) {
            entry.setSuccess(false);
            entry.setErrorMessage(failure.getMessage());
            throw failure;
        } finally {
            entry.setLatencyMs(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
            try {
                executor.execute(() -> {
                    try { mapper.insert(entry); }
                    catch (Exception error) { log.warn("Could not persist audit log", error); }
                });
            } catch (RuntimeException error) { log.warn("Could not submit audit log", error); }
        }
    }
}
