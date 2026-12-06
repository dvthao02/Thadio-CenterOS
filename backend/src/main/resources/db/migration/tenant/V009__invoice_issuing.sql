-- TASK-021: phát hành hóa đơn, đánh số, bất biến sau phát hành và điều chỉnh có lý do. Chạy bằng role classos_migration, search_path = schema tenant.
-- BR-008: hóa đơn đã phát hành không sửa dòng/tổng trực tiếp; thay đổi bằng điều chỉnh (dòng riêng, chỉ thêm, có lý do) hoặc hủy (VOID) có lý do + audit.
-- Các bất biến đặt ở DB (trigger) để một lỗi mã hoặc SQL trực tiếp bằng role runtime cũng không sửa âm thầm được lịch sử tài chính.
-- Hàm trigger khai báo SET search_path FROM CURRENT (= schema tenant lúc migrate) để chạy đúng cả khi người vận hành chạy SQL từ phiên có search_path khác.

-- Bộ đếm số hóa đơn theo năm (năm phát hành theo ngày nghiệp vụ). Tăng bằng UPSERT trong transaction phát hành: khóa dòng làm các lần phát hành
-- xếp hàng và số không bị hở khi rollback (khác SEQUENCE).
CREATE TABLE invoice_number_counters (
    year        integer NOT NULL,
    last_number integer NOT NULL,

    CONSTRAINT pk_invoice_number_counters PRIMARY KEY (year),
    CONSTRAINT ck_invoice_number_counters_year CHECK (year BETWEEN 2000 AND 9999),
    CONSTRAINT ck_invoice_number_counters_last CHECK (last_number >= 1)
);

ALTER TABLE invoices ADD CONSTRAINT ck_invoices_issued_positive CHECK (status <> 'ISSUED' OR total > 0);
ALTER TABLE invoices ADD CONSTRAINT ck_invoices_issued_audit CHECK ((status = 'DRAFT') OR issued_at IS NOT NULL OR (status = 'VOID' AND invoice_number IS NULL));
REVOKE DELETE, TRUNCATE ON invoices FROM classos_tenant;

CREATE FUNCTION invoices_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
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
        IF NEW.status = 'VOID' AND (NEW.void_reason IS NULL OR btrim(NEW.void_reason) = '') THEN
            RAISE EXCEPTION 'Hủy hóa đơn đã phát hành bắt buộc có lý do' USING ERRCODE = 'check_violation';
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
CREATE TRIGGER trg_invoices_guard
    BEFORE UPDATE ON invoices
    FOR EACH ROW EXECUTE FUNCTION invoices_guard();

-- Dòng hóa đơn chỉ thêm/sửa/xóa được khi hóa đơn còn là nháp.
CREATE FUNCTION invoice_items_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    parent_status text;
BEGIN
    SELECT status INTO parent_status FROM invoices WHERE id = CASE WHEN TG_OP = 'DELETE' THEN OLD.invoice_id ELSE NEW.invoice_id END;
    IF parent_status IS DISTINCT FROM 'DRAFT' THEN
        RAISE EXCEPTION 'Dòng của hóa đơn đã phát hành hoặc đã hủy không được thay đổi' USING ERRCODE = 'check_violation';
    END IF;
    IF TG_OP = 'UPDATE' AND NEW.invoice_id IS DISTINCT FROM OLD.invoice_id THEN
        RAISE EXCEPTION 'Không chuyển dòng sang hóa đơn khác' USING ERRCODE = 'check_violation';
    END IF;
    RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END
$$;
CREATE TRIGGER trg_invoice_items_guard
    BEFORE INSERT OR UPDATE OR DELETE ON invoice_items
    FOR EACH ROW EXECUTE FUNCTION invoice_items_guard();

-- Điều chỉnh sau phát hành: số tiền có dấu (khác 0), bắt buộc lý do; chỉ thêm, không sửa/xóa. Số phải thu = total + tổng điều chỉnh, không âm.
CREATE TABLE invoice_adjustments (
    id         uuid          NOT NULL DEFAULT uuidv7(),
    invoice_id uuid          NOT NULL,
    amount     numeric(14,0) NOT NULL,
    reason     text          NOT NULL,
    created_at timestamptz   NOT NULL DEFAULT now(),
    created_by uuid          NOT NULL,

    CONSTRAINT pk_invoice_adjustments PRIMARY KEY (id),
    CONSTRAINT fk_invoice_adjustments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT ck_invoice_adjustments_amount CHECK (amount <> 0 AND abs(amount) <= 1000000000),
    CONSTRAINT ck_invoice_adjustments_reason CHECK (btrim(reason) <> '' AND char_length(reason) <= 500)
);
CREATE INDEX idx_invoice_adjustments_invoice ON invoice_adjustments (invoice_id, created_at);
REVOKE UPDATE, DELETE, TRUNCATE ON invoice_adjustments FROM classos_tenant;

CREATE FUNCTION invoice_adjustments_guard() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    parent_status text;
    parent_total  numeric;
BEGIN
    SELECT status, total INTO parent_status, parent_total FROM invoices WHERE id = NEW.invoice_id;
    IF parent_status IS DISTINCT FROM 'ISSUED' THEN
        RAISE EXCEPTION 'Chỉ điều chỉnh được hóa đơn đã phát hành' USING ERRCODE = 'check_violation';
    END IF;
    IF parent_total + coalesce((SELECT sum(amount) FROM invoice_adjustments WHERE invoice_id = NEW.invoice_id), 0) + NEW.amount < 0 THEN
        RAISE EXCEPTION 'Điều chỉnh làm số phải thu của hóa đơn âm' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_invoice_adjustments_guard
    BEFORE INSERT ON invoice_adjustments
    FOR EACH ROW EXECUTE FUNCTION invoice_adjustments_guard();
