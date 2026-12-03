-- Danh tính và phiên đăng nhập (TASK-007, ADR-009, ADR-013).
-- Chạy bằng role classos_migration (sở hữu schema platform).

CREATE TABLE platform.users (
    -- UUID v4 theo ADR-006.
    id           uuid        NOT NULL DEFAULT gen_random_uuid(),
    -- Email chuẩn hóa chữ thường; số điện thoại chuẩn hóa E.164 (ví dụ +84901234567).
    -- Số điện thoại CHƯA được xác minh (chưa có OTP), nên chưa mở đăng ký công khai.
    email        text,
    phone_e164   text,
    display_name text        NOT NULL,
    status       text        NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint      NOT NULL DEFAULT 0,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_phone_e164 UNIQUE (phone_e164),
    CONSTRAINT ck_users_email_format
        CHECK (email = lower(email) AND char_length(email) <= 254 AND email ~ '^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$'),
    CONSTRAINT ck_users_phone_format
        CHECK (phone_e164 ~ '^\+[1-9][0-9]{7,14}$'),
    CONSTRAINT ck_users_identifier_present
        CHECK (email IS NOT NULL OR phone_e164 IS NOT NULL),
    CONSTRAINT ck_users_display_name_length
        CHECK (char_length(display_name) BETWEEN 1 AND 100),
    CONSTRAINT ck_users_status
        CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TABLE platform.credentials (
    user_id             uuid        NOT NULL,
    -- Dạng DelegatingPasswordEncoder: {bcrypt}$2a$... (cho phép nâng cấp thuật toán sau này).
    password_hash       text        NOT NULL,
    failed_attempts     integer     NOT NULL DEFAULT 0,
    locked_until        timestamptz,
    password_changed_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_credentials PRIMARY KEY (user_id),
    CONSTRAINT fk_credentials_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT ck_credentials_failed_attempts CHECK (failed_attempts >= 0)
);

CREATE TABLE platform.sessions (
    id                  uuid        NOT NULL DEFAULT gen_random_uuid(),
    user_id             uuid        NOT NULL,
    -- SHA-256 của token trong cookie. Không bao giờ lưu token thô.
    token_hash          bytea       NOT NULL,
    created_at          timestamptz NOT NULL DEFAULT now(),
    last_seen_at        timestamptz NOT NULL DEFAULT now(),
    -- Hết hạn do không dùng (trượt) và hết hạn tuyệt đối kể từ lúc đăng nhập.
    expires_at          timestamptz NOT NULL,
    absolute_expires_at timestamptz NOT NULL,
    revoked_at          timestamptz,

    CONSTRAINT pk_sessions PRIMARY KEY (id),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT uq_sessions_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_sessions_token_hash_length CHECK (octet_length(token_hash) = 32),
    CONSTRAINT ck_sessions_expiry_order CHECK (expires_at <= absolute_expires_at)
);

CREATE INDEX ix_sessions_user_id ON platform.sessions (user_id);

-- Runtime platform: chỉ đúng những quyền cần thiết. Không DELETE trên bảng nào.
-- Không cấp UPDATE trên users/credentials.user_id và sessions.token_hash: các cột này bất biến.
GRANT SELECT, INSERT ON platform.users TO classos_platform;
GRANT SELECT, INSERT ON platform.credentials TO classos_platform;
GRANT UPDATE (password_hash, failed_attempts, locked_until, password_changed_at) ON platform.credentials TO classos_platform;
GRANT SELECT, INSERT ON platform.sessions TO classos_platform;
GRANT UPDATE (last_seen_at, expires_at, revoked_at) ON platform.sessions TO classos_platform;
