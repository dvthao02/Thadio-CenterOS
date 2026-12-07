-- TASK-031: học phí trọn khóa (COURSE) và gói/combo N buổi (PACKAGE), thu MỘT LẦN trong kỳ có ngày bắt đầu gán chính sách.
-- Chính sách vẫn bất biến về loại/mức giá (BR-005); số buổi của gói cũng bất biến (đổi gói = tạo chính sách mới rồi gán lại).
ALTER TABLE fee_policies DROP CONSTRAINT ck_fee_policies_type;
ALTER TABLE fee_policies
    ADD COLUMN sessions_count integer,
    ADD CONSTRAINT ck_fee_policies_type CHECK (type IN ('PER_SESSION', 'MONTHLY', 'COURSE', 'PACKAGE')),
    ADD CONSTRAINT ck_fee_policies_sessions_count CHECK (
        (type = 'PACKAGE' AND sessions_count IS NOT NULL AND sessions_count BETWEEN 1 AND 500) OR (type <> 'PACKAGE' AND sessions_count IS NULL));

CREATE OR REPLACE FUNCTION fee_policies_immutable_core() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path = pg_catalog, pg_temp
AS $$
BEGIN
    IF NEW.type <> OLD.type OR NEW.amount <> OLD.amount OR NEW.currency <> OLD.currency
       OR NEW.sessions_count IS DISTINCT FROM OLD.sessions_count THEN
        RAISE EXCEPTION 'Loại, mức giá, số buổi của gói và tiền tệ của chính sách học phí không đổi được; hãy tạo chính sách mới'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END
$$;

ALTER TABLE invoice_items DROP CONSTRAINT ck_invoice_items_type;
ALTER TABLE invoice_items
    ADD CONSTRAINT ck_invoice_items_type CHECK (item_type IN ('SESSION_FEE', 'MONTHLY_FEE', 'COURSE_FEE', 'PACKAGE_FEE'));
