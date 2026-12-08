package com.enterprisesupport.knowledge.infrastructure.cache;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class MultiLevelCacheServiceTest {
    StringRedisTemplate redis;
    ValueOperations<String, String> values;
    MultiLevelCacheService cache;
    @BeforeEach @SuppressWarnings("unchecked") void setup() {
        redis = mock(StringRedisTemplate.class); values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        cache = new MultiLevelCacheService(redis, new ObjectMapper());
    }
    @Test void l2BackfillsL1AndEvictionReloads() {
        when(values.get("n:k")).thenReturn("\"redis\"", (String) null);
        assertEquals("redis", cache.getOrLoad("n", "k", String.class, Duration.ofMinutes(1), () -> "db"));
        assertEquals("redis", cache.getOrLoad("n", "k", String.class, Duration.ofMinutes(1), () -> "db"));
        verify(values, times(1)).get("n:k");
        cache.evict("n", "k");
        verify(redis).delete("n:k");
        verify(redis).convertAndSend(MultiLevelCacheService.INVALIDATION_CHANNEL, "n:k");
        assertEquals("db", cache.getOrLoad("n", "k", String.class, Duration.ofMinutes(1), () -> "db"));
        assertTrue(cache.stats().get("hitCount").longValue() >= 1);
    }
    @Test void localEvictionReloadsWithoutDeletingRedis() {
        when(values.get("n:local")).thenReturn("\"first\"", "\"second\"");
        assertEquals("first", cache.getOrLoad("n", "local", String.class, Duration.ofMinutes(1), () -> "db"));
        cache.evictLocal("n:local");
        assertEquals("second", cache.getOrLoad("n", "local", String.class, Duration.ofMinutes(1), () -> "db"));
        verify(redis, never()).delete(anyString());
    }
    @Test void nullSentinelAndRedisFailure() {
        when(values.get("n:null")).thenReturn("__NULL__");
        assertNull(cache.getOrLoad("n", "null", String.class, Duration.ofMinutes(1), () -> fail("loader called")));
        when(values.get("n:failure")).thenThrow(new RuntimeException());
        doThrow(new RuntimeException()).when(values).set(eq("n:failure"), anyString(), any(Duration.class));
        assertEquals("db", cache.getOrLoad("n", "failure", String.class, Duration.ofMinutes(1), () -> "db"));
        assertNull(cache.getOrLoad("n", "missing", String.class, Duration.ofMinutes(1), () -> null));
        verify(values).set(eq("n:missing"), eq("__NULL__"), any(Duration.class));
    }
    @Test void concurrentMissesShareLoader() throws Exception {
        var executor = Executors.newFixedThreadPool(8);
        var entered = new CountDownLatch(1); var release = new CountDownLatch(1); var calls = new AtomicInteger();
        try {
            java.util.List<Future<String>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 8; i++) futures.add(executor.submit(() -> cache.getOrLoad("n", "flight", String.class, Duration.ofMinutes(1), () -> {
                calls.incrementAndGet(); entered.countDown();
                try { release.await(5, TimeUnit.SECONDS); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new RuntimeException(ex); }
                return "loaded";
            })));
            assertTrue(entered.await(5, TimeUnit.SECONDS)); release.countDown();
            for (var future : futures) assertEquals("loaded", future.get(5, TimeUnit.SECONDS));
            assertEquals(1, calls.get());
        } finally { release.countDown(); executor.shutdownNow(); }
    }
}
