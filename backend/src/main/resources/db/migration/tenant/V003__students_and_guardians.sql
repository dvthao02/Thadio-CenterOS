-- TASK-015: học viên, người giám hộ và liên kết giữa hai bên. Chạy bằng role classos_migration, search_path = schema tenant.
-- guardians.user_id là UUID thường, KHÔNG có khóa ngoại sang platform.users (ADR-007); gán ở TASK-024 (lời mời phụ huynh).

CREATE TABLE students (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    full_name  text        NOT NULL,
    birth_date date,
    phone      text,
    email      text,
    note       text,
    status     text        NOT NULL DEFAULT 'ACTIVE',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_students PRIMARY KEY (id),
    CONSTRAINT ck_students_full_name_length CHECK (char_length(full_name) BETWEEN 1 AND 150),
    CONSTRAINT ck_students_phone_length CHECK (phone IS NULL OR char_length(phone) BETWEEN 8 AND 20),
    CONSTRAINT ck_students_email_length CHECK (email IS NULL OR char_length(email) BETWEEN 3 AND 254),
    CONSTRAINT ck_students_note_length CHECK (note IS NULL OR char_length(note) <= 1000),
    CONSTRAINT ck_students_birth_date CHECK (birth_date IS NULL OR birth_date >= DATE '1900-01-01'),
    CONSTRAINT ck_students_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);
CREATE INDEX idx_students_status_name ON students (status, full_name, id);

CREATE TABLE guardians (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    user_id    uuid,
    full_name  text        NOT NULL,
    phone      text,
    email      text,
    status     text        NOT NULL DEFAULT 'ACTIVE',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_guardians PRIMARY KEY (id),
    CONSTRAINT ck_guardians_full_name_length CHECK (char_length(full_name) BETWEEN 1 AND 150),
    CONSTRAINT ck_guardians_phone_length CHECK (phone IS NULL OR char_length(phone) BETWEEN 8 AND 20),
    CONSTRAINT ck_guardians_email_length CHECK (email IS NULL OR char_length(email) BETWEEN 3 AND 254),
    CONSTRAINT ck_guardians_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);
CREATE UNIQUE INDEX uq_guardians_user_id ON guardians (user_id) WHERE user_id IS NOT NULL;
CREATE INDEX idx_guardians_status_name ON guardians (status, full_name, id);

-- Một người giám hộ có thể có nhiều con và một học viên có nhiều người giám hộ (Q11). Thu hồi giữ lại dòng (lịch sử), chỉ đổi trạng thái;
-- quyền truy cập của người giám hộ (BR-010) chỉ tính từ liên kết ACTIVE.
CREATE TABLE student_guardians (
    student_id   uuid        NOT NULL,
    guardian_id  uuid        NOT NULL,
    relationship text        NOT NULL,
    is_primary   boolean     NOT NULL DEFAULT false,
    status       text        NOT NULL DEFAULT 'ACTIVE',
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    revoked_at   timestamptz,

    CONSTRAINT pk_student_guardians PRIMARY KEY (student_id, guardian_id),
    CONSTRAINT fk_student_guardians_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_student_guardians_guardian FOREIGN KEY (guardian_id) REFERENCES guardians (id),
    CONSTRAINT ck_student_guardians_relationship CHECK (relationship IN ('FATHER', 'MOTHER', 'GRANDPARENT', 'SIBLING', 'RELATIVE', 'OTHER')),
    CONSTRAINT ck_student_guardians_status CHECK (status IN ('ACTIVE', 'REVOKED')),
    CONSTRAINT ck_student_guardians_revoked CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL)),
    CONSTRAINT ck_student_guardians_primary_is_active CHECK (NOT is_primary OR status = 'ACTIVE')
);
-- Mỗi học viên có tối đa một người giám hộ chính đang hiệu lực.
CREATE UNIQUE INDEX uq_student_guardians_single_primary ON student_guardians (student_id) WHERE is_primary;
CREATE INDEX idx_student_guardians_guardian ON student_guardians (guardian_id) WHERE status = 'ACTIVE';
