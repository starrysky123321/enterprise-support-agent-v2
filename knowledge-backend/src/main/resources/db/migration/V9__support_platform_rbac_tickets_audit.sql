CREATE TABLE knowledge_backend.roles (
    id BIGSERIAL PRIMARY KEY, code VARCHAR(64) UNIQUE NOT NULL, name VARCHAR(128) NOT NULL,
    description TEXT, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE knowledge_backend.permissions (
    id BIGSERIAL PRIMARY KEY, code VARCHAR(128) UNIQUE NOT NULL, name VARCHAR(128) NOT NULL,
    resource VARCHAR(64) NOT NULL, action VARCHAR(64) NOT NULL
);
CREATE TABLE knowledge_backend.role_permissions (
    role_id BIGINT NOT NULL REFERENCES knowledge_backend.roles(id) ON DELETE CASCADE,
    permission_id BIGINT NOT NULL REFERENCES knowledge_backend.permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);
-- Existing accounts use UUID identifiers and workspaces use varchar identifiers.
CREATE TABLE knowledge_backend.account_roles (
    account_id UUID NOT NULL REFERENCES knowledge_backend.accounts(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES knowledge_backend.roles(id) ON DELETE CASCADE,
    PRIMARY KEY (account_id, role_id)
);
INSERT INTO knowledge_backend.roles (code, name) VALUES
    ('ADMIN', 'Administrator'), ('SUPPORT_AGENT', 'Support agent'), ('USER', 'User') ON CONFLICT DO NOTHING;
INSERT INTO knowledge_backend.permissions (code, name, resource, action) VALUES
    ('ticket:read', 'Read tickets', 'ticket', 'read'), ('ticket:write', 'Write tickets', 'ticket', 'write'),
    ('ticket:assign', 'Assign tickets', 'ticket', 'assign'), ('ticket:resolve', 'Resolve tickets', 'ticket', 'resolve'),
    ('knowledge:read', 'Read knowledge', 'knowledge', 'read'), ('knowledge:write', 'Write knowledge', 'knowledge', 'write'),
    ('audit:read', 'Read audit logs', 'audit', 'read'), ('admin:manage', 'Manage administration', 'admin', 'manage') ON CONFLICT DO NOTHING;
CREATE TABLE knowledge_backend.support_tickets (
    id BIGSERIAL PRIMARY KEY, ticket_no VARCHAR(64) UNIQUE NOT NULL,
    workspace_id VARCHAR(64) NOT NULL REFERENCES knowledge_backend.workspaces(id),
    title VARCHAR(255) NOT NULL, description TEXT NOT NULL, priority VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL, reporter_account_id UUID, assignee_account_id UUID,
    rag_status VARCHAR(32) NOT NULL DEFAULT 'PENDING', rag_suggestion TEXT, rag_citations_json TEXT,
    sla_due_at TIMESTAMPTZ NOT NULL, sla_breached BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 0, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(), resolved_at TIMESTAMPTZ, closed_at TIMESTAMPTZ
);
CREATE INDEX support_tickets_workspace_status_created ON knowledge_backend.support_tickets (workspace_id, status, created_at DESC);
CREATE INDEX support_tickets_assignee_status ON knowledge_backend.support_tickets (assignee_account_id, status);
CREATE INDEX support_tickets_sla ON knowledge_backend.support_tickets (sla_breached, sla_due_at);
CREATE TABLE knowledge_backend.ticket_comments (
    id BIGSERIAL PRIMARY KEY, ticket_id BIGINT NOT NULL REFERENCES knowledge_backend.support_tickets(id) ON DELETE CASCADE,
    author_account_id UUID, author_name VARCHAR(128) NOT NULL, content TEXT NOT NULL,
    comment_type VARCHAR(32) NOT NULL DEFAULT 'COMMENT', created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE knowledge_backend.ticket_transitions (
    id BIGSERIAL PRIMARY KEY, ticket_id BIGINT NOT NULL REFERENCES knowledge_backend.support_tickets(id) ON DELETE CASCADE,
    from_status VARCHAR(32), to_status VARCHAR(32) NOT NULL, operator_account_id UUID,
    operator_name VARCHAR(128) NOT NULL, reason TEXT, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE knowledge_backend.audit_logs (
    id BIGSERIAL PRIMARY KEY, trace_id VARCHAR(64), operator_account_id UUID, operator_name VARCHAR(128),
    action VARCHAR(128) NOT NULL, resource_type VARCHAR(64), resource_id VARCHAR(128),
    request_method VARCHAR(16), request_uri VARCHAR(255), client_ip VARCHAR(64), success BOOLEAN NOT NULL,
    error_message TEXT, latency_ms BIGINT NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
