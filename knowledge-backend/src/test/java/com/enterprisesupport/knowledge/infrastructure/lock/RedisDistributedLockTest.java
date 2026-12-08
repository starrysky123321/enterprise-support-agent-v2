package com.enterprisesupport.knowledge.infrastructure.lock;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
class RedisDistributedLockTest {
    @Test void tokenLockAndCompareDelete() {
        var redis=mock(StringRedisTemplate.class); @SuppressWarnings("unchecked") ValueOperations<String,String> values=mock(ValueOperations.class); when(redis.opsForValue()).thenReturn(values); when(values.setIfAbsent(anyString(),anyString(),any(Duration.class))).thenReturn(true,false);
        var lock=new RedisDistributedLock(redis); String token=lock.tryLock("k",Duration.ofSeconds(2)).orElseThrow(); assertThrows(BusinessException.class,()->lock.executeWithLock("k",Duration.ofSeconds(2),()->"x"));
        when(redis.execute(any(RedisScript.class),anyList(),any(Object[].class))).thenReturn(0L);
        assertFalse(lock.unlock("k",token));
        @SuppressWarnings("unchecked") org.mockito.ArgumentCaptor<RedisScript<Long>> script=org.mockito.ArgumentCaptor.forClass(RedisScript.class); verify(redis).execute(script.capture(),eq(java.util.List.of("k")),eq(token)); assertTrue(script.getValue().getScriptAsString().contains("ARGV[1]"));
    }
}
