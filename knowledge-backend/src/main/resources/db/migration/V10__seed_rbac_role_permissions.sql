INSERT INTO knowledge_backend.role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM knowledge_backend.roles r CROSS JOIN knowledge_backend.permissions p
WHERE (r.code = 'ADMIN' AND p.code IN ('ticket:read','ticket:write','ticket:assign','ticket:resolve','knowledge:read','knowledge:write','audit:read','admin:manage'))
   OR (r.code = 'SUPPORT_AGENT' AND p.code IN ('ticket:read','ticket:write','ticket:assign','ticket:resolve','knowledge:read'))
   OR (r.code = 'USER' AND p.code IN ('ticket:read','ticket:write','knowledge:read'))
ON CONFLICT DO NOTHING;
