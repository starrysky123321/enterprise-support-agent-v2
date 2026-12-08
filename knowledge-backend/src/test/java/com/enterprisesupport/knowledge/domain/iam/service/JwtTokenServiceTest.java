package com.enterprisesupport.knowledge.domain.iam.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class JwtTokenServiceTest {
    @Test void tokensAreSignedTypedAndRevocable() {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var service = new JwtTokenService(new JwtProperties(null, 60, 120, null), redis);
        UUID id = UUID.randomUUID();
        var access = service.parse(service.generateAccessToken(id, "alice", List.of("USER")));
        assertEquals(id, access.accountId());
        assertEquals("alice", access.username());
        assertEquals(List.of("USER"), access.roles());
        assertEquals("access", access.type());
        var refresh = service.parse(service.generateRefreshToken(id));
        assertEquals("refresh", refresh.type());
        verify(values).set(eq("auth:refresh:" + refresh.jti()), eq(id.toString()), any(Duration.class));
        service.blacklist(access);
        verify(values).set(eq("auth:blacklist:" + access.jti()), eq("1"), any(Duration.class));
        when(redis.hasKey("auth:blacklist:" + access.jti())).thenReturn(true);
        assertTrue(service.isBlacklisted(access.jti()));
        when(values.getAndDelete("auth:refresh:" + refresh.jti())).thenReturn(id.toString(), (String) null);
        assertTrue(service.consumeRefresh(refresh));
        assertFalse(service.consumeRefresh(refresh));
    }
    @Test void rejectsTamperedAndExpiredTokens() throws Exception {
        var service = new JwtTokenService(new JwtProperties(null, 1, 60, null), mock(StringRedisTemplate.class));
        String token = service.generateAccessToken(UUID.randomUUID(), "alice", List.of());
        String[] parts = token.split("\\.");
        String tampered = parts[0] + "." + parts[1] + "." + (parts[2].charAt(0) == 'A' ? 'B' : 'A') + parts[2].substring(1);
        assertThrows(RuntimeException.class, () -> service.parse(tampered));
        Thread.sleep(2100);
        assertThrows(RuntimeException.class, () -> service.parse(token));
    }
}
