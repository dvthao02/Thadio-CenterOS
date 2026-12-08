-- Admin Portal đợt 2 (PO duyệt 2026-12-08): thông báo đến trung tâm, thêm/ngừng bán gói, giá niêm yết trên khoản thu.

-- Ngừng bán chỉ chặn việc chọn mới; trung tâm đang dùng gói đó vẫn giữ và gia hạn được. Không xóa gói (khoản thu cũ còn tham chiếu).
ALTER TABLE platform.plans ADD COLUMN is_active boolean NOT NULL DEFAULT true;
GRANT INSERT ON platform.plans TO classos_platform;
GRANT UPDATE (name, is_active) ON platform.plans TO classos_platform;

-- Giá niêm yết lúc ghi thu (giá gói x số tháng); chênh lệch với số thực nhận là phần giảm giá. Khoản ghi trước đây không có số này.
ALTER TABLE platform.saas_payments ADD COLUMN list_amount numeric(14,0);
ALTER TABLE platform.saas_payments ADD CONSTRAINT ck_saas_payments_list_amount CHECK (list_amount IS NULL OR list_amount >= 0);

-- Thông báo của ClassOS hiện trong Management Portal. Không xóa: đăng nhầm thì gỡ.
CREATE TABLE platform.announcements (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    -- NULL = mọi trung tâm.
    tenant_id  uuid,
    -- STAFF = mọi nhân sự của trung tâm; MANAGERS = chỉ chủ và quản lý. Phụ huynh không nhận.
    audience   text        NOT NULL,
    level      text        NOT NULL,
    title      text        NOT NULL,
    body       text        NOT NULL,
    starts_on  date        NOT NULL,
    -- Ngày cuối cùng còn hiện (bao gồm).
    ends_on    date        NOT NULL,
    created_by uuid        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    stopped_by uuid,
    stopped_at timestamptz,

    CONSTRAINT pk_announcements PRIMARY KEY (id),
    CONSTRAINT fk_announcements_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_announcements_audience CHECK (audience IN ('STAFF', 'MANAGERS')),
    CONSTRAINT ck_announcements_level CHECK (level IN ('INFO', 'WARNING')),
    CONSTRAINT ck_announcements_title CHECK (char_length(title) BETWEEN 1 AND 150),
    CONSTRAINT ck_announcements_body CHECK (char_length(body) BETWEEN 1 AND 1000),
    CONSTRAINT ck_announcements_period CHECK (ends_on >= starts_on),
    CONSTRAINT ck_announcements_stopped CHECK ((stopped_at IS NULL) = (stopped_by IS NULL))
);

CREATE INDEX ix_announcements_window ON platform.announcements (ends_on, starts_on);

GRANT SELECT, INSERT ON platform.announcements TO classos_platform;
GRANT UPDATE (stopped_by, stopped_at) ON platform.announcements TO classos_platform;
