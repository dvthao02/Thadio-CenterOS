-- TASK-022: phiếu thu (payments) và phân bổ vào hóa đơn (payment_allocations). Chạy bằng role classos_migration, search_path = schema tenant.
-- BR-009: ghi nhận thanh toán và phân bổ trong cùng transaction, chống ghi trùng (idempotency key duy nhất) và thu vượt. Phiếu thu nội bộ KHÔNG mặc định
-- là hóa đơn điện tử (AGENTS.md §14). Phiếu thu bất biến: sai sót được xử lý bằng hủy phiếu (VOID) có lý do + audit, không sửa/xóa (BR-008).
-- Số còn phải thu của hóa đơn = (tổng + điều chỉnh) - tổng phân bổ của các phiếu chưa hủy; trạng thái UNPAID/PARTIAL/PAID suy ra, không lưu tay.

CREATE TABLE payments (
    id              uuid          NOT NULL DEFAULT uuidv7(),
    student_id      uuid          NOT NULL,
    amount          numeric(14,0) NOT NULL,
    currency        text          NOT NULL DEFAULT 'VND',
    method          text          NOT NULL,
    received_on     date          NOT NULL,
    note            text,
    idempotency_key text          NOT NULL,
    status          text          NOT NULL DEFAULT 'RECORDED',
    recorded_by     uuid          NOT NULL,
    recorded_at     timestamptz   NOT NULL DEFAULT now(),
    voided_at       timestamptz,
    voided_by       uuid,
    void_reason     text,
    version         bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_payments PRIMARY KEY (id),
    CONSTRAINT fk_payments_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT uq_payments_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT ck_payments_amount CHECK (amount > 0 AND amount <= 1000000000),
    CONSTRAINT ck_payments_currency CHECK (currency = 'VND'),
    CONSTRAINT ck_payments_method CHECK (method IN ('CASH', 'BANK_TRANSFER')),
    CONSTRAINT ck_payments_status CHECK (status IN ('RECORDED', 'VOID')),
    CONSTRAINT ck_payments_note_length CHECK (note IS NULL OR char_length(note) <= 500),
    CONSTRAINT ck_payments_key_length CHECK (char_length(idempotency_key) BETWEEN 8 AND 100),
    CONSTRAINT ck_payments_void CHECK ((status = 'VOID') = (voided_at IS NOT NULL AND voided_by IS NOT NULL AND void_reason IS NOT NULL)),
    CONSTRAINT ck_payments_void_reason CHECK (void_reason IS NULL OR (btrim(void_reason) <> '' AND char_length(void_reason) <= 500))
);
CREATE INDEX idx_payments_student ON payments (student_id, received_on DESC);
CREATE INDEX idx_payments_received_on ON payments (received_on DESC, id);
REVOKE DELETE, TRUNCATE ON payments FROM classos_tenant;

CREATE TABLE payment_allocations (
    id         uuid          NOT NULL DEFAULT uuidv7(),
    payment_id uuid          NOT NULL,
    invoice_id uuid          NOT NULL,
    amount     numeric(14,0) NOT NULL,
    created_at timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_payment_allocations PRIMARY KEY (id),
    CONSTRAINT fk_payment_allocations_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT fk_payment_allocations_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT uq_payment_allocations_pair UNIQUE (payment_id, invoice_id),
    CONSTRAINT ck_payment_allocations_amount CHECK (amount > 0)
);
CREATE INDEX idx_payment_allocations_invoice ON payment_allocations (invoice_id);
REVOKE UPDATE, DELETE, TRUNCATE ON payment_allocations FROM classos_tenant;

-- Phiếu thu chỉ đổi được RECORDED -> VOID (kèm lý do); mọi trường khác bất biến; VOID là cuối.
CREATE FUNCTION payments_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF OLD.status = 'VOID' THEN
        RAISE EXCEPTION 'Phiếu thu đã hủy không được sửa' USING ERRCODE = 'check_violation';
    END IF;
    IF NEW.student_id IS DISTINCT FROM OLD.student_id OR NEW.amount IS DISTINCT FROM OLD.amount OR NEW.currency IS DISTINCT FROM OLD.currency
            OR NEW.method IS DISTINCT FROM OLD.method OR NEW.received_on IS DISTINCT FROM OLD.received_on OR NEW.note IS DISTINCT FROM OLD.note
            OR NEW.idempotency_key IS DISTINCT FROM OLD.idempotency_key OR NEW.recorded_by IS DISTINCT FROM OLD.recorded_by
            OR NEW.recorded_at IS DISTINCT FROM OLD.recorded_at THEN
        RAISE EXCEPTION 'Phiếu thu không được sửa; hãy hủy phiếu có lý do' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_payments_guard
    BEFORE UPDATE ON payments
    FOR EACH ROW EXECUTE FUNCTION payments_guard();

-- Phân bổ: phiếu còn hiệu lực, hóa đơn đã phát hành của CHÍNH học viên đó, không vượt số còn phải thu.
CREATE FUNCTION payment_allocations_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    payment_status  text;
    payment_student uuid;
    invoice_status  text;
    invoice_student uuid;
    payable         numeric;
    paid            numeric;
BEGIN
    SELECT status, student_id INTO payment_status, payment_student FROM payments WHERE id = NEW.payment_id;
    SELECT status, student_id, total + coalesce((SELECT sum(a.amount) FROM invoice_adjustments a WHERE a.invoice_id = i.id), 0)
        INTO invoice_status, invoice_student, payable FROM invoices i WHERE i.id = NEW.invoice_id;
    IF payment_status IS DISTINCT FROM 'RECORDED' THEN
        RAISE EXCEPTION 'Chỉ phân bổ được phiếu thu còn hiệu lực' USING ERRCODE = 'check_violation';
    END IF;
    IF invoice_status IS DISTINCT FROM 'ISSUED' THEN
        RAISE EXCEPTION 'Chỉ phân bổ vào hóa đơn đã phát hành' USING ERRCODE = 'check_violation';
    END IF;
    IF invoice_student IS DISTINCT FROM payment_student THEN
        RAISE EXCEPTION 'Phiếu thu chỉ phân bổ vào hóa đơn của cùng học viên' USING ERRCODE = 'check_violation';
    END IF;
    SELECT coalesce(sum(pa.amount), 0) INTO paid FROM payment_allocations pa JOIN payments p ON p.id = pa.payment_id
        WHERE pa.invoice_id = NEW.invoice_id AND p.status = 'RECORDED';
    IF paid + NEW.amount > payable THEN
        RAISE EXCEPTION 'Phân bổ vượt số còn phải thu của hóa đơn' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_payment_allocations_guard
    BEFORE INSERT ON payment_allocations
    FOR EACH ROW EXECUTE FUNCTION payment_allocations_guard();

-- Phiếu thu phải được phân bổ đủ (không có tiền "lơ lửng" ở MVP): kiểm tra khi commit để insert phiếu rồi insert các phân bổ trong cùng transaction.
CREATE FUNCTION payments_fully_allocated() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF NEW.amount IS DISTINCT FROM (SELECT coalesce(sum(amount), 0) FROM payment_allocations WHERE payment_id = NEW.id) THEN
        RAISE EXCEPTION 'Tổng phân bổ phải bằng số tiền của phiếu thu' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NULL;
END
$$;
CREATE CONSTRAINT TRIGGER trg_payments_fully_allocated
    AFTER INSERT ON payments
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION payments_fully_allocated();

-- Hóa đơn đã có tiền thu thì không hủy được và điều chỉnh không được kéo số phải thu xuống dưới số đã thu (backstop cho kiểm tra ở service).
CREATE OR REPLACE FUNCTION invoices_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF OLD.status = 'VOID' THEN
        RAISE EXCEPTION 'Hóa đơn đã hủy không được sửa' USING ERRCODE = 'check_violation';
    END IF;
    IF OLD.status = 'ISSUED' THEN
        IF NEW.status NOT IN ('ISSUED', 'VOID') THEN
            RAISE EXCEPTION 'Hóa đơn đã phát hành không quay lại nháp' USING ERRCODE = 'check_violation';
        END IF;
        IF NEW.student_id IS DISTINCT FROM OLD.student_id OR NEW.period_start IS DISTINCT FROM OLD.period_start
                OR NEW.currency IS DISTINCT FROM OLD.currency OR NEW.total IS DISTINCT FROM OLD.total
                OR NEW.invoice_number IS DISTINCT FROM OLD.invoice_number OR NEW.issued_at IS DISTINCT FROM OLD.issued_at
                OR NEW.issued_by IS DISTINCT FROM OLD.issued_by OR NEW.created_by IS DISTINCT FROM OLD.created_by THEN
            RAISE EXCEPTION 'Hóa đơn đã phát hành không được sửa tổng, kỳ, học viên hoặc số; hãy điều chỉnh hoặc hủy' USING ERRCODE = 'check_violation';
        END IF;
        IF NEW.status = 'VOID' THEN
            IF NEW.void_reason IS NULL OR btrim(NEW.void_reason) = '' THEN
                RAISE EXCEPTION 'Hủy hóa đơn đã phát hành bắt buộc có lý do' USING ERRCODE = 'check_violation';
            END IF;
            IF EXISTS (SELECT 1 FROM payment_allocations pa JOIN payments p ON p.id = pa.payment_id WHERE pa.invoice_id = OLD.id AND p.status = 'RECORDED') THEN
                RAISE EXCEPTION 'Hóa đơn đã có thanh toán, hãy hủy các phiếu thu liên quan trước' USING ERRCODE = 'check_violation';
            END IF;
        END IF;
    ELSIF OLD.status = 'DRAFT' THEN
        IF NEW.student_id IS DISTINCT FROM OLD.student_id OR NEW.period_start IS DISTINCT FROM OLD.period_start THEN
            RAISE EXCEPTION 'Không đổi học viên hoặc kỳ của hóa đơn' USING ERRCODE = 'check_violation';
        END IF;
        IF NEW.status = 'ISSUED' AND NEW.total IS DISTINCT FROM (SELECT coalesce(sum(amount), 0) FROM invoice_items WHERE invoice_id = OLD.id) THEN
            RAISE EXCEPTION 'Tổng hóa đơn phải bằng tổng các dòng khi phát hành' USING ERRCODE = 'check_violation';
        END IF;
    END IF;
    RETURN NEW;
END
$$;

CREATE OR REPLACE FUNCTION invoice_adjustments_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    parent_status text;
    parent_total  numeric;
    paid          numeric;
BEGIN
    SELECT status, total INTO parent_status, parent_total FROM invoices WHERE id = NEW.invoice_id;
    IF parent_status IS DISTINCT FROM 'ISSUED' THEN
        RAISE EXCEPTION 'Chỉ điều chỉnh được hóa đơn đã phát hành' USING ERRCODE = 'check_violation';
    END IF;
    SELECT coalesce(sum(pa.amount), 0) INTO paid FROM payment_allocations pa JOIN payments p ON p.id = pa.payment_id
        WHERE pa.invoice_id = NEW.invoice_id AND p.status = 'RECORDED';
    IF parent_total + coalesce((SELECT sum(amount) FROM invoice_adjustments WHERE invoice_id = NEW.invoice_id), 0) + NEW.amount < paid THEN
        RAISE EXCEPTION 'Điều chỉnh làm số phải thu thấp hơn số đã thu' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END
$$;
