-- PA-07 (System Health và Database): phiên bản schema của từng tổ chức và nhịp sống của worker.
-- Chạy bằng role classos_migration.

-- API runtime không được đọc schema tổ chức (role platform không có quyền USAGE), nên worker và migrate-tenants ghi lại kết quả ở đây.
CREATE TABLE platform.tenant_schema_states (
    tenant_id  uuid        NOT NULL,
    -- Phiên bản migration cao nhất đã áp; NULL khi chưa đọc được.
    version    text,
    -- Lỗi của lần cập nhật gần nhất (mã cố định, không chứa thông điệp ngoại lệ). Chỉ lần cập nhật thành công mới xóa.
    error_code text,
    checked_at timestamptz NOT NULL,

    CONSTRAINT pk_tenant_schema_states PRIMARY KEY (tenant_id),
    CONSTRAINT fk_tenant_schema_states_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_tenant_schema_states_error_code CHECK (error_code IS NULL OR error_code IN
        ('MIGRATION_FAILED', 'SCHEMA_CONFLICT', 'VERIFICATION_FAILED', 'ATTEMPTS_EXCEEDED', 'TENANT_STATE_CHANGED', 'UNEXPECTED'))
);

CREATE TABLE platform.worker_heartbeats (
    name         text        NOT NULL,
    started_at   timestamptz NOT NULL,
    last_seen_at timestamptz NOT NULL,

    CONSTRAINT pk_worker_heartbeats PRIMARY KEY (name)
);

GRANT SELECT, INSERT, UPDATE ON platform.tenant_schema_states TO classos_platform;
GRANT SELECT, INSERT, UPDATE ON platform.worker_heartbeats TO classos_platform;
