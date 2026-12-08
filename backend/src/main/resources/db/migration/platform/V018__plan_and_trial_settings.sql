-- Cài đặt (PO duyệt 2026-12-08): sửa giá và hạn mức từng gói, số ngày và gói dùng thử, mốc "sắp hết hạn".
-- Đổi hạn mức áp dụng ngay cho mọi trung tâm đang dùng gói đó; học viên đã có không bị xóa.

INSERT INTO platform.permissions (code, scope) VALUES ('platform.settings.manage', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.settings.manage', 'PLATFORM');

-- version: hai quản trị cùng sửa thì người sau được báo, không ghi đè âm thầm.
ALTER TABLE platform.plans ADD COLUMN version integer NOT NULL DEFAULT 0;
GRANT UPDATE (student_limit, monthly_price, version) ON platform.plans TO classos_platform;

-- Đúng một dòng.
CREATE TABLE platform.billing_settings (
    id              boolean     NOT NULL DEFAULT true,
    trial_days      integer     NOT NULL,
    trial_plan_code text        NOT NULL,
    expiring_days   integer     NOT NULL,
    version         integer     NOT NULL DEFAULT 0,
    updated_at      timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_billing_settings PRIMARY KEY (id),
    CONSTRAINT ck_billing_settings_single CHECK (id),
    CONSTRAINT fk_billing_settings_plan FOREIGN KEY (trial_plan_code) REFERENCES platform.plans (code),
    CONSTRAINT ck_billing_settings_trial_days CHECK (trial_days BETWEEN 1 AND 90),
    CONSTRAINT ck_billing_settings_expiring_days CHECK (expiring_days BETWEEN 1 AND 60)
);

-- Đúng các giá trị đang chạy trước đó.
INSERT INTO platform.billing_settings (trial_days, trial_plan_code, expiring_days) VALUES (30, 'CENTER', 14);

GRANT SELECT ON platform.billing_settings TO classos_platform;
GRANT UPDATE (trial_days, trial_plan_code, expiring_days, version, updated_at) ON platform.billing_settings TO classos_platform;
