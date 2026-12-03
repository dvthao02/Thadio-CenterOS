-- Registry tenant duy nhất của platform (AGENTS.md §6, ADR-006, ADR-008).
-- Chạy bằng role classos_migration (sở hữu schema platform).

CREATE TABLE platform.tenants (
    -- UUID v4 theo ADR-006 (tenant_id không lộ thời điểm tạo).
    id          uuid        NOT NULL DEFAULT gen_random_uuid(),
    slug        text        NOT NULL,
    -- 'tn' + 6 ký tự ngẫu nhiên do server sinh; không lấy từ tên người hay tổ chức.
    schema_name text        NOT NULL,
    status      text        NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_tenants PRIMARY KEY (id),
    CONSTRAINT uq_tenants_slug UNIQUE (slug),
    CONSTRAINT uq_tenants_schema_name UNIQUE (schema_name),
    CONSTRAINT ck_tenants_slug_format
        CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$' AND char_length(slug) <= 63),
    CONSTRAINT ck_tenants_schema_name_format
        CHECK (schema_name ~ '^tn[a-z0-9]{6}$'),
    CONSTRAINT ck_tenants_status
        CHECK (status IN ('PROVISIONING', 'ACTIVE', 'FAILED', 'SUSPENDED', 'ARCHIVED'))
);

-- Runtime platform: đọc, thêm, và chỉ sửa trạng thái.
-- id và schema_name là bất biến: không cấp UPDATE trên các cột này.
GRANT SELECT, INSERT ON platform.tenants TO classos_platform;
GRANT UPDATE (status, updated_at, version) ON platform.tenants TO classos_platform;
