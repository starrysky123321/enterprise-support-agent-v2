package com.enterprisesupport.knowledge.domain.knowledge.port;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.enterprisesupport.knowledge.infrastructure.cache.MultiLevelCacheService;
import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

class WorkspaceMembershipCacheTest {
    @Test
    @SuppressWarnings("unchecked")
    void cachesRolesAndInvalidatesAfterMembershipChanges() {
        JdbcClient db = mock(JdbcClient.class);
        JdbcClient.StatementSpec select = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
        JdbcClient.StatementSpec write = mock(JdbcClient.StatementSpec.class, RETURNS_SELF);
        JdbcClient.MappedQuerySpec<String> result = mock(JdbcClient.MappedQuerySpec.class);
        when(db.sql(anyString())).thenAnswer(invocation ->
                invocation.<String>getArgument(0).stripLeading().startsWith("SELECT role") ? select : write);
        when(select.query(String.class)).thenReturn(result);
        when(result.optional()).thenReturn(Optional.of("READER"), Optional.of("EDITOR"), Optional.empty());
        when(write.update()).thenReturn(1);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenReturn(mock(ValueOperations.class));
        var cache = new MultiLevelCacheService(redis, new ObjectMapper());
        var catalog = new WorkspaceCatalog(db, cache);
        var account = UUID.randomUUID();
        var grant = new AccessGrant("workspace", AccessGrant.Role.MEMBER, account, null);

        catalog.requireAccess(grant, "workspace", false);
        catalog.requireAccess(grant, "workspace", false);
        assertThrows(ResponseStatusException.class, () -> catalog.requireAccess(grant, "workspace", true));
        verify(result, times(1)).optional();
        catalog.putMember("workspace", account, AccessGrant.Role.EDITOR);
        catalog.requireAccess(grant, "workspace", true);
        verify(result, times(2)).optional();
        catalog.removeMember("workspace", account);
        assertThrows(ResponseStatusException.class, () -> catalog.requireAccess(grant, "workspace", false));
        verify(result, times(3)).optional();
        verify(redis, times(2)).convertAndSend(MultiLevelCacheService.INVALIDATION_CHANNEL,
                "ws-member:workspace:" + account);
    }
}
