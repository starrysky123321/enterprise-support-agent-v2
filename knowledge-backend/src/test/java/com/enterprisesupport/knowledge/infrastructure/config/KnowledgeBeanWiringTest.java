package com.enterprisesupport.knowledge.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.baomidou.mybatisplus.autoconfigure.ConfigurationCustomizer;
import com.enterprisesupport.knowledge.infrastructure.cache.MultiLevelCacheService;
import com.enterprisesupport.knowledge.infrastructure.lock.RedisDistributedLock;
import com.enterprisesupport.knowledge.rag.adapter.RagCircuitBreaker;
import com.enterprisesupport.knowledge.rag.adapter.ResilientExternalRagGateway;
import com.enterprisesupport.knowledge.domain.iam.port.AccountCatalog;
import com.enterprisesupport.knowledge.domain.knowledge.port.VersionCatalog;
import com.enterprisesupport.knowledge.domain.knowledge.port.WorkspaceCatalog;
import com.enterprisesupport.knowledge.domain.iam.api.ApiTokenFilter;
import com.enterprisesupport.knowledge.domain.iam.service.JwtProperties;
import com.enterprisesupport.knowledge.domain.iam.service.JwtTokenService;
import com.enterprisesupport.knowledge.domain.iam.service.RbacPermissionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.client.RestClient;

class KnowledgeBeanWiringTest {
    @Test void platformBeansCanBeConstructedBySpring() {
        var properties = mock(KnowledgeProperties.class);
        when(properties.apiToken()).thenReturn("test-api-token");
        when(properties.indexToken()).thenReturn("test-index-token");
        when(properties.indexUrl()).thenReturn(java.net.URI.create("http://localhost:8011"));
        var sessions = mock(SqlSessionFactory.class);
        var configuration = new com.baomidou.mybatisplus.core.MybatisConfiguration();
        configuration.setEnvironment(new org.apache.ibatis.mapping.Environment(
            "test",
            new org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory(),
            mock(javax.sql.DataSource.class)));
        when(sessions.getConfiguration()).thenReturn(configuration);
        new ApplicationContextRunner()
            .withBean(KnowledgeProperties.class, () -> properties)
            .withBean(JwtProperties.class, () -> new JwtProperties(null, 0, 0, null))
            .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
            .withBean(VersionCatalog.class, () -> mock(VersionCatalog.class))
            .withBean(WorkspaceCatalog.class, () -> mock(WorkspaceCatalog.class))
            .withBean(AccountCatalog.class, () -> mock(AccountCatalog.class))
            .withBean(RbacPermissionService.class, () -> mock(RbacPermissionService.class))
            .withBean(SqlSessionFactory.class, () -> sessions)
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withBean(RestClient.Builder.class, RestClient::builder)
            .withUserConfiguration(RagCircuitBreaker.class, ResilientExternalRagGateway.class,
                MultiLevelCacheService.class, JwtTokenService.class, RedisDistributedLock.class,
                ThreadPoolConfig.class, MyBatisPlusConfig.class, ApiTokenFilter.class)
            .run(context -> {
                assertThat(context).hasNotFailed();
                context.getBean(ConfigurationCustomizer.class).customize(configuration);
                assertThat(configuration.getTypeHandlerRegistry().getTypeHandler(java.util.UUID.class))
                    .isInstanceOf(UuidTypeHandler.class);
                for (Class<?> type : new Class<?>[] { RagCircuitBreaker.class, ResilientExternalRagGateway.class,
                        MultiLevelCacheService.class, JwtTokenService.class, RedisDistributedLock.class,
                        ThreadPoolConfig.class, MyBatisPlusConfig.class, ApiTokenFilter.class }) {
                    assertThat(context).hasSingleBean(type);
                }
            });
    }
}
