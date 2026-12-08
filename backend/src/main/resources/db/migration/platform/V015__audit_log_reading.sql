-- PA-05: quyền xem nhật ký và chỉ mục cho các bộ lọc theo người. Bảng vẫn chỉ SELECT và INSERT (V004).
INSERT INTO platform.permissions (code, scope) VALUES ('platform.audit.read', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.audit.read', 'PLATFORM');

CREATE INDEX ix_audit_events_actor_time ON platform.audit_events (actor_user_id, occurred_at);
CREATE INDEX ix_audit_events_target_time ON platform.audit_events (target_id, occurred_at);
