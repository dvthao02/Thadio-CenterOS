-- Hỗ trợ (PO duyệt 2026-12-08): sổ nội bộ của quản trị platform về yêu cầu của từng trung tâm. Trung tâm không nhìn thấy.
-- Tiêu đề và ghi chú là văn bản tự do: giao diện nhắc không ghi thông tin học viên; không chép vào nhật ký audit.

INSERT INTO platform.permissions (code, scope) VALUES ('platform.support.manage', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.support.manage', 'PLATFORM');

CREATE TABLE platform.support_cases (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    tenant_id  uuid        NOT NULL,
    title      text        NOT NULL,
    status     text        NOT NULL DEFAULT 'OPEN',
    created_by uuid        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    integer     NOT NULL DEFAULT 0,

    CONSTRAINT pk_support_cases PRIMARY KEY (id),
    CONSTRAINT fk_support_cases_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_support_cases_title CHECK (char_length(title) BETWEEN 1 AND 200),
    CONSTRAINT ck_support_cases_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'DONE'))
);

-- Ghi chú chỉ thêm: role runtime không có quyền sửa hay xóa.
CREATE TABLE platform.support_notes (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    case_id    uuid        NOT NULL,
    body       text        NOT NULL,
    created_by uuid        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_support_notes PRIMARY KEY (id),
    CONSTRAINT fk_support_notes_case FOREIGN KEY (case_id) REFERENCES platform.support_cases (id),
    CONSTRAINT ck_support_notes_body CHECK (char_length(body) BETWEEN 1 AND 2000)
);

CREATE INDEX ix_support_cases_tenant ON platform.support_cases (tenant_id, updated_at);
CREATE INDEX ix_support_notes_case ON platform.support_notes (case_id, created_at);

GRANT SELECT, INSERT ON platform.support_cases TO classos_platform;
GRANT UPDATE (status, updated_at, version) ON platform.support_cases TO classos_platform;
GRANT SELECT, INSERT ON platform.support_notes TO classos_platform;
