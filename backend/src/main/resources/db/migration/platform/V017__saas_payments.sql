-- Thanh toán thuê bao ClassOS (PO duyệt 2026-12-08): ghi tay khoản đã nhận và gia hạn gói trong cùng transaction, không cổng thanh toán.
-- Luồng tiền này độc lập với học phí của trung tâm (BR-012). Không xóa dòng: ghi sai thì hủy, có lý do.

INSERT INTO platform.permissions (code, scope) VALUES ('platform.billing.manage', 'PLATFORM');
INSERT INTO platform.role_permissions (role_code, permission_code, scope)
VALUES ('PLATFORM_ADMIN', 'platform.billing.manage', 'PLATFORM');

CREATE TABLE platform.saas_payments (
    id                       uuid          NOT NULL DEFAULT uuidv7(),
    tenant_id                uuid          NOT NULL,
    plan_code                text          NOT NULL,
    months                   integer       NOT NULL,
    amount                   numeric(14,0) NOT NULL,
    method                   text          NOT NULL,
    received_on              date          NOT NULL,
    note                     text,
    -- Thuê bao do khoản thu này tạo ra.
    subscription_id          uuid          NOT NULL,
    -- Thuê bao đang sống ngay trước đó (để khôi phục khi hủy khoản thu) và trạng thái của nó lúc đó.
    previous_subscription_id uuid,
    previous_status          text,
    status                   text          NOT NULL DEFAULT 'RECORDED',
    void_reason              text,
    voided_by                uuid,
    voided_at                timestamptz,
    idempotency_key          text          NOT NULL,
    recorded_by              uuid          NOT NULL,
    recorded_at              timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_saas_payments PRIMARY KEY (id),
    CONSTRAINT fk_saas_payments_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT fk_saas_payments_plan FOREIGN KEY (plan_code) REFERENCES platform.plans (code),
    CONSTRAINT fk_saas_payments_subscription FOREIGN KEY (subscription_id) REFERENCES platform.subscriptions (id),
    CONSTRAINT fk_saas_payments_previous FOREIGN KEY (previous_subscription_id) REFERENCES platform.subscriptions (id),
    CONSTRAINT uq_saas_payments_idempotency UNIQUE (idempotency_key),
    CONSTRAINT ck_saas_payments_months CHECK (months BETWEEN 1 AND 36),
    CONSTRAINT ck_saas_payments_amount CHECK (amount > 0),
    CONSTRAINT ck_saas_payments_method CHECK (method IN ('CASH', 'BANK_TRANSFER')),
    CONSTRAINT ck_saas_payments_note CHECK (note IS NULL OR char_length(note) <= 500),
    CONSTRAINT ck_saas_payments_previous CHECK ((previous_subscription_id IS NULL) = (previous_status IS NULL)),
    CONSTRAINT ck_saas_payments_previous_status CHECK (previous_status IS NULL OR previous_status IN ('TRIAL', 'ACTIVE')),
    CONSTRAINT ck_saas_payments_status CHECK (status IN ('RECORDED', 'VOIDED')),
    CONSTRAINT ck_saas_payments_void_reason CHECK (void_reason IS NULL OR void_reason IN ('WRONG_AMOUNT', 'WRONG_CENTER', 'DUPLICATE', 'REFUNDED', 'OTHER')),
    CONSTRAINT ck_saas_payments_voided CHECK ((status = 'VOIDED') = (void_reason IS NOT NULL AND voided_at IS NOT NULL AND voided_by IS NOT NULL))
);

CREATE INDEX ix_saas_payments_tenant ON platform.saas_payments (tenant_id, recorded_at);
CREATE INDEX ix_saas_payments_received ON platform.saas_payments (received_on);

GRANT SELECT, INSERT ON platform.saas_payments TO classos_platform;
GRANT UPDATE (status, void_reason, voided_by, voided_at) ON platform.saas_payments TO classos_platform;
