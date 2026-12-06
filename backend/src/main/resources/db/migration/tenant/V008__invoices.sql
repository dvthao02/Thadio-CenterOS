-- TASK-020: hóa đơn nháp theo học viên và kỳ (tháng). Chạy bằng role classos_migration, search_path = schema tenant.
-- Một hóa đơn cho mỗi học viên mỗi kỳ (gộp nhiều lớp, mỗi ghi danh/chính sách một dòng) — Q5 theo ủy quyền PO.
-- BR-006: không hai hóa đơn "sống" (chưa VOID) cho cùng học viên và kỳ. BR-005: dòng hóa đơn chép lại (snapshot) tên lớp, tên chính sách và đơn giá
-- tại thời điểm tính nên đổi/lưu trữ chính sách sau đó không làm đổi hóa đơn. Phát hành, đánh số và điều chỉnh làm ở TASK-021.

CREATE TABLE invoices (
    id             uuid          NOT NULL DEFAULT uuidv7(),
    student_id     uuid          NOT NULL,
    period_start   date          NOT NULL,
    status         text          NOT NULL DEFAULT 'DRAFT',
    currency       text          NOT NULL DEFAULT 'VND',
    total          numeric(14,0) NOT NULL DEFAULT 0,
    invoice_number text,
    issued_at      timestamptz,
    issued_by      uuid,
    voided_at      timestamptz,
    void_reason    text,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    created_by     uuid          NOT NULL,
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    version        bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_invoices PRIMARY KEY (id),
    CONSTRAINT fk_invoices_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT ck_invoices_period_first_day CHECK (extract(day FROM period_start) = 1),
    CONSTRAINT ck_invoices_status CHECK (status IN ('DRAFT', 'ISSUED', 'VOID')),
    CONSTRAINT ck_invoices_currency CHECK (currency = 'VND'),
    CONSTRAINT ck_invoices_total CHECK (total >= 0),
    CONSTRAINT ck_invoices_void CHECK ((status = 'VOID') = (voided_at IS NOT NULL)),
    CONSTRAINT ck_invoices_void_reason_length CHECK (void_reason IS NULL OR char_length(void_reason) <= 500),
    CONSTRAINT ck_invoices_issued CHECK (status = 'DRAFT' OR invoice_number IS NOT NULL OR status = 'VOID'),
    CONSTRAINT ck_invoices_draft_unnumbered CHECK (status <> 'DRAFT' OR (invoice_number IS NULL AND issued_at IS NULL))
);
CREATE UNIQUE INDEX uq_invoices_student_period_live ON invoices (student_id, period_start) WHERE status <> 'VOID';
CREATE UNIQUE INDEX uq_invoices_number ON invoices (invoice_number) WHERE invoice_number IS NOT NULL;
CREATE INDEX idx_invoices_period_status ON invoices (period_start, status);
CREATE INDEX idx_invoices_student ON invoices (student_id, period_start DESC);

CREATE TABLE invoice_items (
    id            uuid          NOT NULL DEFAULT uuidv7(),
    invoice_id    uuid          NOT NULL,
    sort_order    integer       NOT NULL,
    item_type     text          NOT NULL,
    enrollment_id uuid          NOT NULL,
    class_id      uuid          NOT NULL,
    class_name    text          NOT NULL,
    fee_policy_id uuid          NOT NULL,
    policy_name   text          NOT NULL,
    description   text          NOT NULL,
    quantity      integer       NOT NULL,
    unit_amount   numeric(14,0) NOT NULL,
    amount        numeric(14,0) NOT NULL,
    created_at    timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_invoice_items PRIMARY KEY (id),
    CONSTRAINT fk_invoice_items_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT fk_invoice_items_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (id),
    CONSTRAINT fk_invoice_items_policy FOREIGN KEY (fee_policy_id) REFERENCES fee_policies (id),
    CONSTRAINT ck_invoice_items_type CHECK (item_type IN ('SESSION_FEE', 'MONTHLY_FEE')),
    CONSTRAINT ck_invoice_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_invoice_items_unit_amount CHECK (unit_amount > 0),
    CONSTRAINT ck_invoice_items_amount CHECK (amount = quantity * unit_amount)
);
CREATE INDEX idx_invoice_items_invoice ON invoice_items (invoice_id, sort_order);
CREATE INDEX idx_invoice_items_enrollment ON invoice_items (enrollment_id);
