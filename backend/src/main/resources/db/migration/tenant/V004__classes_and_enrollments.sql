-- TASK-016: lớp, phân công giáo viên và ghi danh. Chạy bằng role classos_migration, search_path = schema tenant.

CREATE TABLE classes (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    branch_id  uuid        NOT NULL,
    name       text        NOT NULL,
    subject    text,
    status     text        NOT NULL DEFAULT 'DRAFT',
    starts_on  date,
    ends_on    date,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_classes PRIMARY KEY (id),
    CONSTRAINT fk_classes_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT ck_classes_name_length CHECK (char_length(name) BETWEEN 1 AND 150),
    CONSTRAINT ck_classes_subject_length CHECK (subject IS NULL OR char_length(subject) <= 100),
    CONSTRAINT ck_classes_status CHECK (status IN ('DRAFT', 'ACTIVE', 'COMPLETED', 'ARCHIVED')),
    CONSTRAINT ck_classes_period CHECK (starts_on IS NULL OR ends_on IS NULL OR starts_on <= ends_on)
);
CREATE INDEX idx_classes_status_name ON classes (status, name, id);

-- Phân công giáo viên cho lớp; gỡ phân công giữ lại lịch sử (như liên kết giám hộ).
CREATE TABLE class_teachers (
    class_id    uuid        NOT NULL,
    teacher_id  uuid        NOT NULL,
    status      text        NOT NULL DEFAULT 'ACTIVE',
    assigned_at timestamptz NOT NULL DEFAULT now(),
    removed_at  timestamptz,

    CONSTRAINT pk_class_teachers PRIMARY KEY (class_id, teacher_id),
    CONSTRAINT fk_class_teachers_class FOREIGN KEY (class_id) REFERENCES classes (id),
    CONSTRAINT fk_class_teachers_teacher FOREIGN KEY (teacher_id) REFERENCES teachers (id),
    CONSTRAINT ck_class_teachers_status CHECK (status IN ('ACTIVE', 'REMOVED')),
    CONSTRAINT ck_class_teachers_removed CHECK ((status = 'REMOVED') = (removed_at IS NOT NULL))
);
CREATE INDEX idx_class_teachers_teacher ON class_teachers (teacher_id) WHERE status = 'ACTIVE';

-- Ghi danh theo hiệu lực (BR-003): chỉ một ghi danh ACTIVE cho cùng học viên và lớp; kết thúc rồi được ghi danh lại (tái ghi danh).
CREATE TABLE enrollments (
    id             uuid        NOT NULL DEFAULT uuidv7(),
    student_id     uuid        NOT NULL,
    class_id       uuid        NOT NULL,
    effective_from date        NOT NULL,
    effective_to   date,
    status         text        NOT NULL DEFAULT 'ACTIVE',
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    version        bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_enrollments PRIMARY KEY (id),
    -- Khóa phụ (id, class_id) để bảng điểm danh (TASK-018) ràng buộc buổi học và ghi danh cùng một lớp.
    CONSTRAINT uq_enrollments_id_class UNIQUE (id, class_id),
    CONSTRAINT fk_enrollments_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_enrollments_class FOREIGN KEY (class_id) REFERENCES classes (id),
    CONSTRAINT ck_enrollments_status CHECK (status IN ('ACTIVE', 'ENDED')),
    CONSTRAINT ck_enrollments_period CHECK (effective_to IS NULL OR effective_to >= effective_from),
    CONSTRAINT ck_enrollments_ended CHECK ((status = 'ENDED') = (effective_to IS NOT NULL))
);
CREATE UNIQUE INDEX uq_enrollments_active_student_class ON enrollments (student_id, class_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_enrollments_class ON enrollments (class_id, status);
CREATE INDEX idx_enrollments_student ON enrollments (student_id, status);
