package com.enterprisesupport.knowledge.domain.iam.service;
import com.enterprisesupport.knowledge.infrastructure.cache.MultiLevelCacheService;
import com.enterprisesupport.knowledge.domain.iam.port.AccountRoleMapper;
import com.enterprisesupport.knowledge.domain.iam.port.PermissionMapper;
import com.enterprisesupport.knowledge.domain.iam.port.RoleMapper;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RbacPermissionService {
    private static final List<String> ALL = List.of("ticket:read", "ticket:write", "ticket:assign", "ticket:resolve", "knowledge:read", "knowledge:write", "audit:read", "admin:manage");
    private static final List<String> USER = List.of("ticket:read", "ticket:write", "knowledge:read");
    private final RoleMapper roles; private final PermissionMapper permissions; private final AccountRoleMapper assignments; private final MultiLevelCacheService cache;
    public record EffectivePermissions(List<String> roles, List<String> permissions) { }
    public RbacPermissionService(RoleMapper roles, PermissionMapper permissions, AccountRoleMapper assignments, MultiLevelCacheService cache) {
        this.roles = roles; this.permissions = permissions; this.assignments = assignments; this.cache = cache;
    }
    public EffectivePermissions resolve(AccessGrant grant) {
        if (grant.accountId() == null) return grant.admin() ? new EffectivePermissions(List.of("ADMIN"), ALL) : new EffectivePermissions(List.of("USER"), USER);
        return forAccount(grant.accountId());
    }
    public EffectivePermissions forAccount(UUID accountId) {
        return cache.getOrLoad("rbac", accountId.toString(), EffectivePermissions.class, Duration.ofMinutes(5),
                () -> new EffectivePermissions(roles.findCodesByAccountId(accountId), permissions.findCodesByAccountId(accountId)));
    }
    @Transactional
    public void assignRole(UUID accountId, String roleCode) {
        if (roles.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.enterprisesupport.knowledge.domain.iam.model.RoleEntity>().eq("code", roleCode)) == 0)
            throw new BusinessException(ErrorCode.NOT_FOUND, "Role not found");
        assignments.assign(accountId, roleCode);
        // Evict after commit so concurrent readers cannot repopulate from uncommitted data.
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
            @Override public void afterCommit() { cache.evict("rbac", accountId.toString()); }
        });
    }
}
