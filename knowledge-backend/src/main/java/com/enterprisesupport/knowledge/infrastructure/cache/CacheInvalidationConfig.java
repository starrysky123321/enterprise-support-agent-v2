package com.enterprisesupport.knowledge.infrastructure.cache;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
@ConditionalOnBean(RedisConnectionFactory.class)
public class CacheInvalidationConfig {
    @Bean
    RedisMessageListenerContainer cacheInvalidationListener(RedisConnectionFactory connectionFactory,
            MultiLevelCacheService cache) {
        var container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) ->
                cache.evictLocal(new String(message.getBody(), StandardCharsets.UTF_8)),
                new ChannelTopic(MultiLevelCacheService.INVALIDATION_CHANNEL));
        return container;
    }
}
