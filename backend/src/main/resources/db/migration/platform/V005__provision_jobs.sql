-- Hàng đợi tạo schema cho tenant (TASK-010, ADR-016). Chạy bằng role classos_migration.

CREATE TABLE platform.provision_jobs (
    id           uuid        NOT NULL DEFAULT uuidv7(),
    tenant_id    uuid        NOT NULL,
    status       text        NOT NULL,
    attempts     integer     NOT NULL DEFAULT 0,
    -- Mã lỗi cố định (không chứa thông điệp ngoại lệ, SQL hay dữ liệu cá nhân); chi tiết chỉ nằm trong log kèm traceId.
    error_code   text,
    -- Worker giữ job đến thời điểm này; quá hạn mà chưa xong thì worker khác được nhận lại (worker đã chết).
    locked_until timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    finished_at  timestamptz,

    CONSTRAINT pk_provision_jobs PRIMARY KEY (id),
    CONSTRAINT fk_provision_jobs_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_provision_jobs_status CHECK (status IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT ck_provision_jobs_attempts CHECK (attempts >= 0),
    CONSTRAINT ck_provision_jobs_error_code CHECK (error_code IS NULL OR error_code IN
        ('MIGRATION_FAILED', 'SCHEMA_CONFLICT', 'VERIFICATION_FAILED', 'ATTEMPTS_EXCEEDED', 'TENANT_STATE_CHANGED', 'UNEXPECTED')),
    -- Job FAILED luôn có mã lỗi, job khác không có; job đã kết thúc luôn có thời điểm kết thúc.
    CONSTRAINT ck_provision_jobs_failed_has_error CHECK ((status = 'FAILED') = (error_code IS NOT NULL)),
    CONSTRAINT ck_provision_jobs_finished CHECK ((status IN ('SUCCEEDED', 'FAILED')) = (finished_at IS NOT NULL))
);

-- Mỗi tổ chức chỉ có tối đa một job đang mở: không thể có hai lần tạo schema song song cho cùng một tenant (DB-001).
CREATE UNIQUE INDEX uq_provision_jobs_open_per_tenant ON platform.provision_jobs (tenant_id)
    WHERE status IN ('PENDING', 'RUNNING');
CREATE INDEX ix_provision_jobs_status_created ON platform.provision_jobs (status, created_at);
CREATE INDEX ix_provision_jobs_tenant ON platform.provision_jobs (tenant_id, created_at);

GRANT SELECT, INSERT ON platform.provision_jobs TO classos_platform;
GRANT UPDATE (status, attempts, error_code, locked_until, updated_at, finished_at) ON platform.provision_jobs TO classos_platform;

-- Tổ chức đang PROVISIONING từ trước (tạo ở TASK-009 khi chưa có hàng đợi) cũng cần một job.
INSERT INTO platform.provision_jobs (tenant_id, status)
SELECT t.id, 'PENDING'
FROM platform.tenants t
WHERE t.status = 'PROVISIONING'
  AND NOT EXISTS (SELECT 1 FROM platform.provision_jobs j WHERE j.tenant_id = t.id);
