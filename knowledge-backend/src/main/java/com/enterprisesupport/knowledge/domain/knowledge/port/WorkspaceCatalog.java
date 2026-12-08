package com.enterprisesupport.knowledge.domain.knowledge.port;

import com.enterprisesupport.knowledge.infrastructure.cache.MultiLevelCacheService;
import com.enterprisesupport.knowledge.domain.iam.service.AccessGrant;
import com.enterprisesupport.knowledge.domain.iam.service.TokenDigest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class WorkspaceCatalog {
    private final JdbcClient db;
    private final MultiLevelCacheService cache;

    @Autowired
    public WorkspaceCatalog(JdbcTemplate db, MultiLevelCacheService cache) {
        this(JdbcClient.create(db), cache);
    }

    public WorkspaceCatalog(JdbcTemplate db) {
        this(db, null);
    }

    public WorkspaceCatalog(JdbcClient db) {
        this(db, null);
    }

    WorkspaceCatalog(JdbcClient db, MultiLevelCacheService cache) {
        this.db = db;
        this.cache = cache;
    }

    public record IssuedKey(UUID id, String token, AccessGrant.Role role) {
    }

    public record KeySummary(UUID id, AccessGrant.Role role, Instant createdAt) {
    }

    public record Workspace(String workspaceId, AccessGrant.Role role) {
    }

    public record Member(UUID accountId, String email, AccessGrant.Role role) {
    }

    public void create(String workspaceId) {
        db.sql("INSERT INTO knowledge_backend.workspaces (id) VALUES (:id) ON CONFLICT DO NOTHING")
                .param("id", workspaceId).update();
    }

    public boolean exists(String workspaceId) {
        return db.sql("SELECT EXISTS (SELECT 1 FROM knowledge_backend.workspaces WHERE id = :id)")
                .param("id", workspaceId).query(Boolean.class).single();
    }

    public String requireAccess(AccessGrant grant, String requested, boolean write) {
        String workspace = requested == null ? AccessGrant.DEFAULT_WORKSPACE : requested;
        if (grant.admin()) {
            return workspace;
        }
        boolean allowed;
        if (grant.accountId() == null) {
            allowed = workspace.equals(grant.workspaceId()) && (!write || grant.role() == AccessGrant.Role.EDITOR);
        } else {
            String key = workspace + ":" + grant.accountId();
            String role = cache == null ? membershipRole(workspace, grant.accountId())
                    : cache.getOrLoad("ws-member", key, String.class, Duration.ofSeconds(60),
                            () -> membershipRole(workspace, grant.accountId()));
            allowed = role != null && (!write || "EDITOR".equalsIgnoreCase(role));
        }
        if (!allowed) {
            throw AccessGrant.forbidden();
        }
        return workspace;
    }

    private String membershipRole(String workspace, UUID accountId) {
        return db.sql("""
                SELECT role FROM knowledge_backend.workspace_members
                WHERE workspace_id = :workspace AND account_id = :account
                """).param("workspace", workspace).param("account", accountId).query(String.class).optional().orElse(null);
    }

    private void evictMember(String workspaceId, UUID accountId) {
        if (cache != null) cache.evict("ws-member", workspaceId + ":" + accountId);
    }

    public List<Workspace> visibleTo(AccessGrant grant) {
        if (grant.admin()) {
            return db.sql("SELECT id AS workspace_id, 'ADMIN' AS role FROM knowledge_backend.workspaces ORDER BY id")
                    .query(Workspace.class).list();
        }
        if (grant.accountId() == null) {
            return List.of(new Workspace(grant.workspaceId(), grant.role()));
        }
        return db.sql("""
                SELECT workspace_id, role FROM knowledge_backend.workspace_members
                WHERE account_id = :account ORDER BY workspace_id
                """).param("account", grant.accountId()).query(Workspace.class).list();
    }

    public List<Member> members(String workspaceId) {
        return db.sql("""
                SELECT a.id AS account_id, a.email, m.role
                FROM knowledge_backend.workspace_members m
                JOIN knowledge_backend.accounts a ON a.id = m.account_id
                WHERE m.workspace_id = :workspace ORDER BY a.email
                """).param("workspace", workspaceId).query(Member.class).list();
    }

    public void putMember(String workspaceId, UUID accountId, AccessGrant.Role role) {
        int updated = db.sql("""
                INSERT INTO knowledge_backend.workspace_members (workspace_id, account_id, role)
                SELECT :workspace, id, :role FROM knowledge_backend.accounts WHERE id = :account
                ON CONFLICT (workspace_id, account_id) DO UPDATE SET role = EXCLUDED.role
                """).param("workspace", workspaceId).param("account", accountId)
                .param("role", role.name()).update();
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        }
        evictMember(workspaceId, accountId);
    }

    public void removeMember(String workspaceId, UUID accountId) {
        db.sql("""
                DELETE FROM knowledge_backend.workspace_members WHERE workspace_id = :workspace AND account_id = :account
                """).param("workspace", workspaceId).param("account", accountId).update();
        evictMember(workspaceId, accountId);
    }

    public List<KeySummary> listKeys(String workspaceId) {
        return db.sql("""
                SELECT id, role, created_at FROM knowledge_backend.workspace_keys
                WHERE workspace_id = :workspace ORDER BY created_at DESC
                """).param("workspace", workspaceId).query(KeySummary.class).list();
    }

    public IssuedKey issue(String workspaceId, AccessGrant.Role role) {
        String token = TokenDigest.issue("kb_");
        UUID id = UUID.randomUUID();
        db.sql("""
                INSERT INTO knowledge_backend.workspace_keys (id, workspace_id, token_hash, role)
                VALUES (:id, :workspace, :digest, :role)
                """).param("id", id).param("workspace", workspaceId)
                .param("digest", TokenDigest.sha256(token)).param("role", role.name()).update();
        return new IssuedKey(id, token, role);
    }

    public void revoke(String workspaceId, UUID id) {
        db.sql("DELETE FROM knowledge_backend.workspace_keys WHERE id = :id AND workspace_id = :workspace")
                .param("id", id).param("workspace", workspaceId).update();
    }

    public Optional<AccessGrant> authenticate(String token) {
        return db.sql("SELECT workspace_id, role FROM knowledge_backend.workspace_keys WHERE token_hash = :digest")
                .param("digest", TokenDigest.sha256(token))
                .query((rs, row) -> new AccessGrant(rs.getString("workspace_id"),
                        AccessGrant.Role.valueOf(rs.getString("role")), null, null)).optional();
    }
}
