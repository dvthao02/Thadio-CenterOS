-- Migration đầu tiên của mọi schema tenant (TASK-010). Chạy bằng role classos_migration, search_path = schema tenant.
-- Không viết tên schema vào đây: tên do worker chọn khi chạy.

CREATE TABLE branches (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    name       text        NOT NULL,
    is_default boolean     NOT NULL DEFAULT false,
    status     text        NOT NULL DEFAULT 'ACTIVE',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version    bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_branches PRIMARY KEY (id),
    CONSTRAINT ck_branches_name_length CHECK (char_length(name) BETWEEN 1 AND 100),
    CONSTRAINT ck_branches_status CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT ck_branches_default_is_active CHECK (NOT is_default OR status = 'ACTIVE')
);

-- Mỗi tổ chức có đúng một chi nhánh mặc định (BR-001, AGENTS.md §5).
CREATE UNIQUE INDEX uq_branches_single_default ON branches (is_default) WHERE is_default;

-- Dữ liệu khởi tạo nằm trong migration nên nguyên tử với schema và tự idempotent nhờ Flyway.
INSERT INTO branches (name, is_default) VALUES ('Chi nhánh chính', true);
