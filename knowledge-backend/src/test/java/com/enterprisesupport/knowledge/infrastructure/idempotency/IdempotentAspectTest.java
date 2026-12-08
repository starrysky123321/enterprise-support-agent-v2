package com.enterprisesupport.knowledge.infrastructure.idempotency;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import java.time.Duration;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class IdempotentAspectTest {
    @Idempotent(prefix = "ticket:create", ttlSeconds = 30) void annotated() { }

    @AfterEach void clearRequest() { RequestContextHolder.resetRequestAttributes(); }

    @Test void successKeepsTtlLockAndDuplicateIsRejected() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), eq(Duration.ofSeconds(30)))).thenReturn(true, false);
        var joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.proceed()).thenReturn("created");
        var aspect = new IdempotentAspect(redis);
        var annotation = annotation();
        request();

        assertEquals("created", aspect.around(joinPoint, annotation));
        var duplicate = assertThrows(BusinessException.class, () -> aspect.around(joinPoint, annotation));
        assertEquals(ErrorCode.DUPLICATE_REQUEST, duplicate.getErrorCode());
        verify(joinPoint, times(1)).proceed();
        verify(redis, never()).execute(any(RedisScript.class), anyList(), any(Object[].class));
    }

    @Test void failureReleasesOwnedLockAndAllowsRetry() throws Throwable {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        var joinPoint = mock(ProceedingJoinPoint.class);
        var failure = new IllegalStateException("failed");
        when(joinPoint.proceed()).thenThrow(failure).thenReturn("retried");
        var aspect = new IdempotentAspect(redis);
        var annotation = annotation();
        request();

        assertSame(failure, assertThrows(IllegalStateException.class, () -> aspect.around(joinPoint, annotation)));
        var key = ArgumentCaptor.forClass(String.class);
        var token = ArgumentCaptor.forClass(String.class);
        verify(values).setIfAbsent(key.capture(), token.capture(), eq(Duration.ofSeconds(30)));
        @SuppressWarnings("unchecked") ArgumentCaptor<RedisScript<Long>> script = ArgumentCaptor.forClass(RedisScript.class);
        verify(redis).execute(script.capture(), eq(List.of(key.getValue())), eq(token.getValue()));
        assertTrue(script.getValue().getScriptAsString().contains("redis.call('get', KEYS[1]) == ARGV[1]"));
        assertTrue(script.getValue().getScriptAsString().contains("redis.call('del', KEYS[1])"));
        assertEquals("retried", aspect.around(joinPoint, annotation));
    }

    private Idempotent annotation() throws Exception { return getClass().getDeclaredMethod("annotated").getAnnotation(Idempotent.class); }
    private void request() {
        var request = new MockHttpServletRequest("POST", "/api/v2/tickets");
        request.addHeader("X-Idempotency-Key", "request-1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
