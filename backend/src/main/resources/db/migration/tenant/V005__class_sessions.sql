-- TASK-017: buổi học của lớp. Chạy bằng role classos_migration, search_path = schema tenant.
-- starts_at/ends_at là thời điểm tuyệt đối (TIMESTAMPTZ); ngày/giờ hiển thị suy ra theo múi giờ nghiệp vụ của tổ chức (Asia/Ho_Chi_Minh).
-- COMPLETED do TASK-018 (chốt điểm danh) đặt; TASK-017 chỉ tạo SCHEDULED và hủy.

CREATE TABLE class_sessions (
    id            uuid        NOT NULL DEFAULT uuidv7(),
    class_id      uuid        NOT NULL,
    starts_at     timestamptz NOT NULL,
    ends_at       timestamptz NOT NULL,
    status        text        NOT NULL DEFAULT 'SCHEDULED',
    note          text,
    cancel_reason text,
    cancelled_at  timestamptz,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    version       bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_class_sessions PRIMARY KEY (id),
    -- Khóa phụ (id, class_id) để bảng điểm danh (TASK-018) ràng buộc buổi học và ghi danh cùng một lớp.
    CONSTRAINT uq_class_sessions_id_class UNIQUE (id, class_id),
    CONSTRAINT fk_class_sessions_class FOREIGN KEY (class_id) REFERENCES classes (id),
    CONSTRAINT ck_class_sessions_status CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_class_sessions_period CHECK (ends_at > starts_at AND ends_at - starts_at <= interval '12 hours'),
    CONSTRAINT ck_class_sessions_note_length CHECK (note IS NULL OR char_length(note) <= 500),
    CONSTRAINT ck_class_sessions_reason_length CHECK (cancel_reason IS NULL OR char_length(cancel_reason) <= 500),
    CONSTRAINT ck_class_sessions_cancelled CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL)),
    CONSTRAINT ck_class_sessions_reason_only_cancelled CHECK (cancel_reason IS NULL OR status = 'CANCELLED')
);
-- Một lớp không có hai buổi (chưa hủy) bắt đầu cùng lúc; chồng lấn một phần do service kiểm tra dưới khóa dòng lớp.
CREATE UNIQUE INDEX uq_class_sessions_class_start ON class_sessions (class_id, starts_at) WHERE status <> 'CANCELLED';
CREATE INDEX idx_class_sessions_class_start ON class_sessions (class_id, starts_at);
CREATE INDEX idx_class_sessions_start ON class_sessions (starts_at);
