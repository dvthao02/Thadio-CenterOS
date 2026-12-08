-- Developer Console (PO yêu cầu 2026-12-08): lỗi kỹ thuật được gom nhóm để quản trị tìm, truy vết và sửa.
-- Thông điệp và stacktrace đã được che dữ liệu nhạy cảm trước khi ghi. Không có nội dung request, cookie hay tên người.
-- Cố ý không có khóa ngoại tới users/tenants: ghi lỗi không được phép thất bại vì dữ liệu nghiệp vụ.

INSERT INTO platform.permissions (code, scope) VALUES ('platform.diagnostics.manage', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.diagnostics.manage', 'PLATFORM');

-- Một dòng cho mỗi loại lỗi (cùng nguồn, kiểu lỗi và vị trí mã).
CREATE TABLE platform.error_events (
    id                uuid        NOT NULL DEFAULT uuidv7(),
    fingerprint       text        NOT NULL,
    source            text        NOT NULL,
    severity          text        NOT NULL,
    error_type        text        NOT NULL,
    message           text,
    location          text,
    stack_trace       text,
    app_version       text        NOT NULL,
    occurrences       bigint      NOT NULL DEFAULT 0,
    first_seen_at     timestamptz NOT NULL,
    last_seen_at      timestamptz NOT NULL,
    status            text        NOT NULL DEFAULT 'OPEN',
    status_changed_at timestamptz,
    status_changed_by uuid,

    CONSTRAINT pk_error_events PRIMARY KEY (id),
    CONSTRAINT uq_error_events_fingerprint UNIQUE (fingerprint),
    CONSTRAINT ck_error_events_source CHECK (source IN ('API', 'WORKER', 'WEB')),
    CONSTRAINT ck_error_events_severity CHECK (severity IN ('ERROR', 'FATAL')),
    CONSTRAINT ck_error_events_status CHECK (status IN ('OPEN', 'RESOLVED', 'IGNORED')),
    CONSTRAINT ck_error_events_sizes CHECK (char_length(error_type) <= 300 AND char_length(message) <= 1000
        AND char_length(location) <= 500 AND char_length(stack_trace) <= 12000)
);

-- Những lần xảy ra gần nhất (để tra theo mã hỗ trợ). Ứng dụng chỉ giữ một số lần mới nhất cho mỗi loại lỗi.
CREATE TABLE platform.error_occurrences (
    id             uuid        NOT NULL DEFAULT uuidv7(),
    event_id       uuid        NOT NULL,
    occurred_at    timestamptz NOT NULL,
    trace_id       text,
    request_method text,
    request_path   text,
    user_id        uuid,
    tenant_id      uuid,
    app_version    text        NOT NULL,

    CONSTRAINT pk_error_occurrences PRIMARY KEY (id),
    CONSTRAINT fk_error_occurrences_event FOREIGN KEY (event_id) REFERENCES platform.error_events (id) ON DELETE CASCADE
);

CREATE INDEX ix_error_events_status_seen ON platform.error_events (status, last_seen_at);
CREATE INDEX ix_error_occurrences_event ON platform.error_occurrences (event_id, occurred_at);
CREATE INDEX ix_error_occurrences_trace ON platform.error_occurrences (trace_id);

GRANT SELECT, INSERT ON platform.error_events TO classos_platform;
GRANT UPDATE (severity, message, location, stack_trace, app_version, occurrences, last_seen_at, status, status_changed_at, status_changed_by)
    ON platform.error_events TO classos_platform;
GRANT SELECT, INSERT, DELETE ON platform.error_occurrences TO classos_platform;
