-- Thu học phí theo đợt: ghi lại lần nhân viên đã gửi báo phí cho một hóa đơn (ClassOS không tự gửi tin). Chạy bằng role classos_migration,
-- search_path = schema tenant. Chỉ thêm: gửi lại thì thêm dòng mới, lần gần nhất là dòng mới nhất. Không lưu nội dung tin hay số điện thoại.
CREATE TABLE invoice_notices (
    id         uuid        NOT NULL DEFAULT uuidv7(),
    invoice_id uuid        NOT NULL,
    noted_at   timestamptz NOT NULL DEFAULT now(),
    noted_by   uuid        NOT NULL,

    CONSTRAINT pk_invoice_notices PRIMARY KEY (id),
    CONSTRAINT fk_invoice_notices_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id)
);

CREATE INDEX idx_invoice_notices_invoice ON invoice_notices (invoice_id, noted_at);

REVOKE UPDATE, DELETE, TRUNCATE ON invoice_notices FROM classos_tenant;
