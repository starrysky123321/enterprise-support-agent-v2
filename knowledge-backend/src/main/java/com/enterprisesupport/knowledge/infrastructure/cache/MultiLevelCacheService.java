package com.enterprisesupport.knowledge.infrastructure.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class MultiLevelCacheService {
    public static final String INVALIDATION_CHANNEL = "knowledge:cache:invalidate";
    private static final String NULL = "__NULL__";
    private static final Object EMPTY = new Object();
    private final Cache<String, Object> l1 = Caffeine.newBuilder().maximumSize(2000).expireAfterWrite(Duration.ofSeconds(15)).recordStats().build();
    private final ConcurrentHashMap<String, CompletableFuture<Object>> flights = new ConcurrentHashMap<>();
    private final Object[] locks = java.util.stream.IntStream.range(0, 256).mapToObj(i -> new Object()).toArray();
    private Object lock(String key) { return locks[(key.hashCode() & 0x7fffffff) % locks.length]; }
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    public MultiLevelCacheService(StringRedisTemplate redis, ObjectMapper json) { this.redis = redis; this.json = json; }
    public <T> T getOrLoad(String namespace, String key, Class<T> type, Duration l2Ttl, Supplier<T> loader) {
        String cacheKey = namespace + ":" + key;
        Object cached = l1.getIfPresent(cacheKey);
        if (cached != null) return unwrap(cached, type);
        CompletableFuture<Object> mine = new CompletableFuture<>();
        CompletableFuture<Object> existing = flights.putIfAbsent(cacheKey, mine);
        if (existing != null) return unwrap(existing.join(), type);
        synchronized (lock(cacheKey)) {
        try {
            Object value = l1.getIfPresent(cacheKey);
            try {
                String raw = value == null ? redis.opsForValue().get(cacheKey) : null;
                if (raw != null) value = NULL.equals(raw) ? EMPTY : json.readValue(raw, type);
            } catch (Exception ignored) { /* Redis is optional. */ }
            if (value == null) {
                T loaded = loader.get();
                value = loaded == null ? EMPTY : loaded;
                try {
                    Duration ttl = loaded == null ? Duration.ofSeconds(5) : Duration.ofMillis(Math.max(1, (long) (l2Ttl.toMillis() * ThreadLocalRandom.current().nextDouble(0.9, 1.1))));
                    redis.opsForValue().set(cacheKey, loaded == null ? NULL : json.writeValueAsString(loaded), ttl);
                } catch (Exception ignored) { /* Redis is optional. */ }
            }
            l1.put(cacheKey, value);
            mine.complete(value);
            return unwrap(value, type);
        } catch (Throwable ex) {
            mine.completeExceptionally(ex);
            if (ex instanceof RuntimeException runtime) throw runtime;
            if (ex instanceof Error error) throw error;
            throw new CompletionException(ex);
        } finally { flights.remove(cacheKey, mine); }
        }
    }
    private <T> T unwrap(Object value, Class<T> type) { return value == EMPTY ? null : type.cast(value); }
    public void evictLocal(String fullKey) {
        synchronized (lock(fullKey)) { l1.invalidate(fullKey); }
    }
    public void evict(String namespace, String key) {
        String cacheKey = namespace + ":" + key;
        synchronized (lock(cacheKey)) {
            l1.invalidate(cacheKey);
            try {
                redis.delete(cacheKey);
                redis.convertAndSend(INVALIDATION_CHANNEL, cacheKey);
            } catch (Exception ignored) { /* Redis is optional. */ }
        }
    }
    public Map<String, Number> stats() {
        var s = l1.stats();
        return Map.of("hitRate", s.hitRate(), "hitCount", s.hitCount(), "missCount", s.missCount(), "evictionCount", s.evictionCount());
    }
}
