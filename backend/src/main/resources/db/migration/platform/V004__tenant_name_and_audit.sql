-- Tên hiển thị của tổ chức và nhật ký audit (TASK-009, ADR-015).
-- Chạy bằng role classos_migration.

-- Tenant đã tồn tại (dữ liệu thử ở local) tạm lấy slug làm tên.
ALTER TABLE platform.tenants ADD COLUMN name text;
UPDATE platform.tenants SET name = slug WHERE name IS NULL;
ALTER TABLE platform.tenants ALTER COLUMN name SET NOT NULL;
ALTER TABLE platform.tenants ADD CONSTRAINT ck_tenants_name_length CHECK (char_length(name) BETWEEN 1 AND 100);

-- Nhật ký audit chỉ thêm, không sửa, không xóa (role runtime chỉ có SELECT và INSERT).
-- Cố ý KHÔNG có khóa ngoại: audit phải độc lập với vòng đời của user/tenant và không chứa dữ liệu cá nhân
-- (chỉ id, trạng thái, mã lý do cố định; không email, số điện thoại, mật khẩu, văn bản tự do).
CREATE TABLE platform.audit_events (
    -- UUID v7 (PostgreSQL 18): sắp xếp được theo thời gian.
    id            uuid        NOT NULL DEFAULT uuidv7(),
    occurred_at   timestamptz NOT NULL DEFAULT now(),
    -- Rỗng = hệ thống hoặc dòng lệnh (không có người dùng đăng nhập).
    actor_user_id uuid,
    action        text        NOT NULL,
    target_type   text        NOT NULL,
    target_id     uuid        NOT NULL,
    tenant_id     uuid,
    old_value     text,
    new_value     text,
    reason        text,
    trace_id      text,

    CONSTRAINT pk_audit_events PRIMARY KEY (id),
    CONSTRAINT ck_audit_events_action_format CHECK (action ~ '^[a-z_]+(\.[a-z_]+)+$'),
    CONSTRAINT ck_audit_events_target_type_format CHECK (target_type ~ '^[a-z_]+$'),
    CONSTRAINT ck_audit_events_reason CHECK (reason IS NULL OR reason IN ('REQUESTED_BY_OWNER', 'NON_PAYMENT', 'POLICY_VIOLATION', 'OTHER'))
);

CREATE INDEX ix_audit_events_tenant_time ON platform.audit_events (tenant_id, occurred_at);
CREATE INDEX ix_audit_events_time ON platform.audit_events (occurred_at);

GRANT SELECT, INSERT ON platform.audit_events TO classos_platform;
