package com.enterprisesupport.knowledge.infrastructure.idempotency;

import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
public class IdempotentAspect {
    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);
    private final StringRedisTemplate redis;
    public IdempotentAspect(StringRedisTemplate redis) { this.redis = redis; }

    @Around("@annotation(annotation)")
    public Object around(ProceedingJoinPoint joinPoint, Idempotent annotation) throws Throwable {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes))
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Idempotency requires an HTTP request");
        HttpServletRequest request = attributes.getRequest();
        String header = request.getHeader(annotation.keyHeader());
        if (header == null || header.isBlank() || header.length() > 256)
            throw new BusinessException(ErrorCode.BAD_REQUEST, "A valid idempotency key is required");
        if (annotation.ttlSeconds() <= 0) throw new IllegalArgumentException("Idempotency TTL must be positive");
        AccessGrant grant = (AccessGrant) request.getAttribute(AccessGrant.ATTRIBUTE);
        String identity = grant == null ? "anonymous" : String.valueOf(grant.accountId()) + ":" + grant.workspaceId();
        String material = identity + "\n" + request.getMethod() + "\n" + request.getRequestURI() + "\n" + header;
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8)));
        String key = annotation.prefix() + ":" + hash;
        String token = UUID.randomUUID().toString();
        Boolean acquired = redis.opsForValue().setIfAbsent(key, token, Duration.ofSeconds(annotation.ttlSeconds()));
        if (!Boolean.TRUE.equals(acquired)) throw new BusinessException(ErrorCode.DUPLICATE_REQUEST, "Duplicate request");
        try { return joinPoint.proceed(); }
        catch (Throwable failure) {
            try { redis.execute(RELEASE, List.of(key), token); }
            catch (RuntimeException releaseFailure) { failure.addSuppressed(releaseFailure); }
            throw failure;
        }
    }
}
