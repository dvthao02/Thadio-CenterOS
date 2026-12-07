-- TASK-025 (M10): gói dịch vụ và thuê bao của tổ chức. Chạy bằng role classos_migration.
-- Giá và hạn mức bên dưới là SỐ THAM KHẢO từ thảo luận (AGENTS.md §15), chưa được khách hàng xác nhận; đổi bằng migration mới, không hardcode trong mã.
-- Tiền thuê bao ClassOS là luồng độc lập với học phí của trung tâm (BR-012): không liên quan bảng tenant.

CREATE TABLE platform.plans (
    code          text          NOT NULL,
    name          text          NOT NULL,
    -- Số học viên ACTIVE tối đa; NULL = không giới hạn.
    student_limit integer,
    -- VND mỗi tháng, chỉ để hiển thị; thu tiền thuê bao làm thủ công ở MVP.
    monthly_price numeric(14,0) NOT NULL,
    sort_order    integer       NOT NULL,

    CONSTRAINT pk_plans PRIMARY KEY (code),
    CONSTRAINT ck_plans_code CHECK (code ~ '^[A-Z][A-Z_]{1,29}$'),
    CONSTRAINT ck_plans_name CHECK (char_length(name) BETWEEN 1 AND 100),
    CONSTRAINT ck_plans_student_limit CHECK (student_limit IS NULL OR student_limit > 0),
    CONSTRAINT ck_plans_price CHECK (monthly_price >= 0)
);

INSERT INTO platform.plans (code, name, student_limit, monthly_price, sort_order) VALUES
    ('FREE',       'Miễn phí',   20,   0,       1),
    ('TEACHER',    'Giáo viên',  60,   99000,   2),
    ('CENTER',     'Trung tâm',  300,  399000,  3),
    ('ENTERPRISE', 'Doanh nghiệp', NULL, 1490000, 4);

CREATE TABLE platform.subscriptions (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    tenant_id  uuid        NOT NULL,
    plan_code  text        NOT NULL,
    -- TRIAL = dùng thử (bắt buộc có ngày hết hạn); ACTIVE = đã kích hoạt thủ công; CANCELLED = ngừng; ENDED = đã được thay bằng thuê bao mới.
    status     text        NOT NULL,
    started_on date        NOT NULL,
    -- Ngày cuối cùng còn hiệu lực (bao gồm); NULL = không hết hạn (chỉ ACTIVE).
    ends_on    date,
    note       text,
    created_by uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_subscriptions PRIMARY KEY (id),
    CONSTRAINT fk_subscriptions_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT fk_subscriptions_plan FOREIGN KEY (plan_code) REFERENCES platform.plans (code),
    CONSTRAINT ck_subscriptions_status CHECK (status IN ('TRIAL', 'ACTIVE', 'CANCELLED', 'ENDED')),
    CONSTRAINT ck_subscriptions_trial_has_end CHECK (status <> 'TRIAL' OR ends_on IS NOT NULL),
    CONSTRAINT ck_subscriptions_period CHECK (ends_on IS NULL OR ends_on >= started_on),
    CONSTRAINT ck_subscriptions_note CHECK (note IS NULL OR char_length(note) <= 500)
);

-- Mỗi tổ chức tối đa MỘT thuê bao đang sống (TRIAL hoặc ACTIVE): hai lần kích hoạt đồng thời không sinh hai thuê bao.
CREATE UNIQUE INDEX uq_subscriptions_live_per_tenant ON platform.subscriptions (tenant_id) WHERE status IN ('TRIAL', 'ACTIVE');
CREATE INDEX ix_subscriptions_tenant ON platform.subscriptions (tenant_id, created_at);

GRANT SELECT ON platform.plans TO classos_platform;
GRANT SELECT, INSERT ON platform.subscriptions TO classos_platform;
GRANT UPDATE (status, ends_on, updated_at) ON platform.subscriptions TO classos_platform;

-- Tổ chức đã có từ trước (chưa có thuê bao) được dùng thử 30 ngày kể từ hôm nay; tổ chức đã lưu trữ thì không.
INSERT INTO platform.subscriptions (tenant_id, plan_code, status, started_on, ends_on, note)
SELECT t.id, 'CENTER', 'TRIAL', (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + 30, 'Dùng thử tự cấp khi triển khai TASK-025'
FROM platform.tenants t
WHERE t.status <> 'ARCHIVED'
  AND NOT EXISTS (SELECT 1 FROM platform.subscriptions s WHERE s.tenant_id = t.id);
