-- TASK-018: điểm danh, chốt buổi và nhật ký audit trong tenant (Q16). Chạy bằng role classos_migration, search_path = schema tenant.

-- Chốt buổi: SCHEDULED → COMPLETED kèm người chốt và thời điểm chốt.
ALTER TABLE class_sessions
    ADD COLUMN completed_at timestamptz,
    ADD COLUMN completed_by uuid,
    ADD CONSTRAINT ck_class_sessions_completed CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL AND completed_by IS NOT NULL));

-- Mỗi buổi và mỗi ghi danh có tối đa một bản điểm danh (BR-004). Khóa ngoại ghép (id, class_id) bảo đảm buổi học và ghi danh cùng một lớp.
-- Không có bản ghi nghĩa là CHƯA điểm danh (không phải vắng). marked_by là id tài khoản platform, không có khóa ngoại (ADR-007).
CREATE TABLE attendance (
    id               uuid        NOT NULL DEFAULT uuidv7(),
    class_id         uuid        NOT NULL,
    class_session_id uuid        NOT NULL,
    enrollment_id    uuid        NOT NULL,
    status           text        NOT NULL,
    note             text,
    marked_by        uuid        NOT NULL,
    marked_at        timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    version          bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_attendance PRIMARY KEY (id),
    CONSTRAINT uq_attendance_session_enrollment UNIQUE (class_session_id, enrollment_id),
    CONSTRAINT fk_attendance_session FOREIGN KEY (class_session_id, class_id) REFERENCES class_sessions (id, class_id),
    CONSTRAINT fk_attendance_enrollment FOREIGN KEY (enrollment_id, class_id) REFERENCES enrollments (id, class_id),
    CONSTRAINT ck_attendance_status CHECK (status IN ('PRESENT', 'ABSENT_EXCUSED', 'ABSENT_UNEXCUSED', 'LATE')),
    CONSTRAINT ck_attendance_note_length CHECK (note IS NULL OR char_length(note) <= 300)
);
CREATE INDEX idx_attendance_enrollment ON attendance (enrollment_id);
CREATE INDEX idx_attendance_class_session ON attendance (class_session_id);

-- Nhật ký audit của hành động trong tenant (chốt buổi, điều chỉnh điểm danh; sau này học phí). Chỉ thêm: runtime không sửa/xóa được.
-- Không khóa ngoại để giữ dấu vết độc lập với vòng đời dữ liệu nghiệp vụ; không chứa dữ liệu cá nhân ngoài id và mã trạng thái.
CREATE TABLE audit_events (
    id            uuid        NOT NULL DEFAULT uuidv7(),
    occurred_at   timestamptz NOT NULL DEFAULT now(),
    actor_user_id uuid,
    action        text        NOT NULL,
    entity_type   text        NOT NULL,
    entity_id     uuid        NOT NULL,
    old_value     text,
    new_value     text,
    reason        text,
    trace_id      text,

    CONSTRAINT pk_audit_events PRIMARY KEY (id),
    CONSTRAINT ck_audit_events_action_format CHECK (action ~ '^[a-z_]+(\.[a-z_]+)+$'),
    CONSTRAINT ck_audit_events_entity_type_format CHECK (entity_type ~ '^[a-z_]+$'),
    CONSTRAINT ck_audit_events_reason_length CHECK (reason IS NULL OR char_length(reason) <= 500)
);
CREATE INDEX idx_audit_events_entity ON audit_events (entity_type, entity_id, occurred_at);
CREATE INDEX idx_audit_events_time ON audit_events (occurred_at);
REVOKE UPDATE, DELETE, TRUNCATE ON audit_events FROM classos_tenant;
