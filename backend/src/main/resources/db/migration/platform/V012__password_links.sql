-- PA-02: link dùng một lần để chủ tài khoản tự đặt mật khẩu mới (kích hoạt hoặc quên mật khẩu). Chỉ lưu SHA-256 của token.
CREATE TABLE platform.password_links (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    user_id    uuid        NOT NULL,
    token_hash bytea       NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    revoked_at timestamptz,
    created_by uuid        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_password_links PRIMARY KEY (id),
    CONSTRAINT fk_password_links_user FOREIGN KEY (user_id) REFERENCES platform.users (id),
    CONSTRAINT fk_password_links_creator FOREIGN KEY (created_by) REFERENCES platform.users (id),
    CONSTRAINT uq_password_links_token UNIQUE (token_hash),
    CONSTRAINT ck_password_links_token_hash_length CHECK (octet_length(token_hash) = 32)
);

-- Mỗi tài khoản tối đa một link còn mở: cấp link mới phải thu hồi link cũ.
CREATE UNIQUE INDEX uq_password_links_open_per_user ON platform.password_links (user_id)
    WHERE used_at IS NULL AND revoked_at IS NULL;

GRANT SELECT, INSERT ON platform.password_links TO classos_platform;
GRANT UPDATE (used_at, revoked_at) ON platform.password_links TO classos_platform;

INSERT INTO platform.permissions (code, scope) VALUES ('platform.user.manage', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.user.manage', 'PLATFORM');
