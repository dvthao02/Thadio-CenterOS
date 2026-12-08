-- Backup (PO chọn 2026-12-08: có nút sao lưu trên web). API chỉ ghi YÊU CẦU; worker (giữ credential DDL) mới chạy pg_dump.
-- Không có đường tải tệp hay khôi phục qua web. Tệp chứa dữ liệu cá nhân nên bảng chỉ lưu tên tệp, không lưu đường dẫn.

INSERT INTO platform.permissions (code, scope) VALUES ('platform.backup.manage', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.backup.manage', 'PLATFORM');

CREATE TABLE platform.backup_runs (
    id                  uuid        NOT NULL DEFAULT uuidv7(),
    -- WEB = bấm nút trên Admin Portal; SCRIPT = infra/ops/backup.ps1.
    source              text        NOT NULL,
    status              text        NOT NULL,
    requested_by        uuid,
    requested_at        timestamptz NOT NULL DEFAULT now(),
    started_at          timestamptz,
    finished_at         timestamptz,
    file_name           text,
    size_bytes          bigint,
    sha256              text,
    error_code          text,
    -- Chỉ infra/ops/restore-check.ps1 ghi (role runtime không có quyền sửa cột này).
    restore_checked_at  timestamptz,

    CONSTRAINT pk_backup_runs PRIMARY KEY (id),
    CONSTRAINT ck_backup_runs_source CHECK (source IN ('WEB', 'SCRIPT')),
    CONSTRAINT ck_backup_runs_status CHECK (status IN ('REQUESTED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT ck_backup_runs_succeeded CHECK (status <> 'SUCCEEDED' OR (file_name IS NOT NULL AND size_bytes > 0 AND finished_at IS NOT NULL)),
    CONSTRAINT ck_backup_runs_error_code CHECK (error_code IS NULL OR error_code IN
        ('NOT_CONFIGURED', 'DUMP_FAILED', 'TIMEOUT', 'INTERRUPTED'))
);

-- Tối đa MỘT yêu cầu đang chờ hoặc đang chạy: bấm hai lần không sinh hai bản sao lưu cùng lúc.
CREATE UNIQUE INDEX uq_backup_runs_open ON platform.backup_runs ((true)) WHERE status IN ('REQUESTED', 'RUNNING');
CREATE INDEX ix_backup_runs_requested ON platform.backup_runs (requested_at);

GRANT SELECT, INSERT ON platform.backup_runs TO classos_platform;
GRANT UPDATE (status, started_at, finished_at, file_name, size_bytes, sha256, error_code) ON platform.backup_runs TO classos_platform;
