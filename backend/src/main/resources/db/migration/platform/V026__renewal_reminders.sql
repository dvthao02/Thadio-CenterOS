-- Thu phí gia hạn theo đợt (PO duyệt 2026-12-08): đánh dấu đã nhắc phí thuê bao ClassOS.
-- ends_on là hạn của kỳ được nhắc: gia hạn xong thì hạn đổi và dấu "đã nhắc" tự hết hiệu lực.

CREATE TABLE platform.renewal_reminders (
    id          uuid        NOT NULL DEFAULT uuidv7(),
    tenant_id   uuid        NOT NULL,
    ends_on     date        NOT NULL,
    reminded_by uuid        NOT NULL,
    reminded_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_renewal_reminders PRIMARY KEY (id),
    CONSTRAINT fk_renewal_reminders_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id)
);

CREATE INDEX ix_renewal_reminders_cycle ON platform.renewal_reminders (tenant_id, ends_on, reminded_at);

-- Chỉ thêm: không sửa, không xóa lịch sử nhắc.
GRANT SELECT, INSERT ON platform.renewal_reminders TO classos_platform;
