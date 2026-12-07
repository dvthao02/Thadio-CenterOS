-- Xác thực hai lớp TOTP cho tài khoản (TASK-026; bắt buộc với quản trị platform trước production, AGENTS.md §8).
-- Chạy bằng role classos_migration.

CREATE TABLE platform.user_mfa (
    user_id        uuid        NOT NULL,
    -- Bí mật TOTP phải đọc lại được để tính mã nên KHÔNG băm được; lưu mã hóa AES-GCM (base64 của iv || ciphertext),
    -- khóa nằm ở cấu hình máy chủ (classos.security.mfa-secret-key), không nằm trong DB.
    secret_cipher  text        NOT NULL,
    -- NULL = đã đăng ký nhưng chưa xác nhận bằng một mã hợp lệ: chưa có hiệu lực khi đăng nhập.
    confirmed_at   timestamptz,
    -- Bước thời gian (unix/30s) của mã đã dùng gần nhất: chặn dùng lại cùng một mã (replay).
    last_used_step bigint      NOT NULL DEFAULT 0,
    created_at     timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_mfa PRIMARY KEY (user_id),
    CONSTRAINT fk_user_mfa_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT ck_user_mfa_secret_length CHECK (char_length(secret_cipher) BETWEEN 20 AND 200),
    CONSTRAINT ck_user_mfa_last_used_step CHECK (last_used_step >= 0)
);

CREATE TABLE platform.user_mfa_recovery_codes (
    id         uuid        NOT NULL DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL,
    -- SHA-256 của mã khôi phục (mã ngẫu nhiên entropy cao, dùng một lần). Không lưu mã thô.
    code_hash  bytea       NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_mfa_recovery_codes PRIMARY KEY (id),
    CONSTRAINT fk_user_mfa_recovery_codes_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT uq_user_mfa_recovery_codes UNIQUE (user_id, code_hash),
    CONSTRAINT ck_user_mfa_recovery_codes_hash_length CHECK (octet_length(code_hash) = 32)
);

GRANT SELECT, INSERT, DELETE ON platform.user_mfa TO classos_platform;
GRANT UPDATE (secret_cipher, confirmed_at, last_used_step) ON platform.user_mfa TO classos_platform;
GRANT SELECT, INSERT, DELETE ON platform.user_mfa_recovery_codes TO classos_platform;
GRANT UPDATE (used_at) ON platform.user_mfa_recovery_codes TO classos_platform;
