-- TASK-014: hồ sơ giáo viên. Chạy bằng role classos_migration với search_path = schema tenant (không viết tên schema).
-- user_id là UUID thường, KHÔNG có khóa ngoại sang platform.users (ADR-007: tránh phụ thuộc chéo schema).

CREATE TABLE teachers (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    user_id    uuid,
    full_name  text        NOT NULL,
    phone      text,
    email      text,
    status     text        NOT NULL DEFAULT 'ACTIVE',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_teachers PRIMARY KEY (id),
    CONSTRAINT ck_teachers_full_name_length CHECK (char_length(full_name) BETWEEN 1 AND 150),
    CONSTRAINT ck_teachers_phone_length CHECK (phone IS NULL OR char_length(phone) BETWEEN 8 AND 20),
    CONSTRAINT ck_teachers_email_length CHECK (email IS NULL OR char_length(email) BETWEEN 3 AND 254),
    CONSTRAINT ck_teachers_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

-- Một tài khoản chỉ gắn với tối đa một hồ sơ giáo viên trong tổ chức.
CREATE UNIQUE INDEX uq_teachers_user_id ON teachers (user_id) WHERE user_id IS NOT NULL;
CREATE INDEX idx_teachers_status_name ON teachers (status, full_name);
