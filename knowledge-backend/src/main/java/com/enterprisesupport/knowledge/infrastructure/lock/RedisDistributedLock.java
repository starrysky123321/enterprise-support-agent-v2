package com.enterprisesupport.knowledge.infrastructure.lock;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
@Component
public class RedisDistributedLock {
    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>("if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end", Long.class);
    private final StringRedisTemplate redis;
    public RedisDistributedLock(StringRedisTemplate redis) { this.redis = redis; }
    public Optional<String> tryLock(String key, Duration ttl) {
        if (ttl == null || ttl.toMillis() <= 0) throw new IllegalArgumentException("TTL must be at least one millisecond");
        String token = UUID.randomUUID().toString();
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, token, ttl)) ? Optional.of(token) : Optional.empty();
    }
    public boolean unlock(String key, String token) { return Long.valueOf(1).equals(redis.execute(UNLOCK, List.of(key), token)); }
    public <T> T executeWithLock(String key, Duration ttl, Supplier<T> action) {
        String token = tryLock(key, ttl).orElseThrow(() -> new BusinessException(ErrorCode.CONFLICT));
        try { return action.get(); } finally { unlock(key, token); }
    }
}
