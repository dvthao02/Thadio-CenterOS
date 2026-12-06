-- TASK-019: chính sách học phí và gán cho ghi danh theo hiệu lực. Chạy bằng role classos_migration, search_path = schema tenant.
-- Tiền: NUMERIC(14,0) = số nguyên đồng VND (BR-007), không float; PostgreSQL làm tròn số lẻ khi ghi nên việc từ chối số lẻ nằm ở lớp ứng dụng (FeeAmount). Cột currency giữ chỗ cho tương lai; hiện chỉ VND.
-- BR-005: chính sách là bản ghi BẤT BIẾN về loại và mức giá (trigger bên dưới); đổi giá = tạo chính sách mới rồi gán lại cho ghi danh,
-- nên lịch sử không bao giờ bị tính lại âm thầm theo giá mới.

CREATE TABLE fee_policies (
    id         uuid          NOT NULL DEFAULT uuidv7(),
    name       text          NOT NULL,
    type       text          NOT NULL,
    amount     numeric(14,0) NOT NULL,
    currency   text          NOT NULL DEFAULT 'VND',
    note       text,
    status     text          NOT NULL DEFAULT 'ACTIVE',
    created_at timestamptz   NOT NULL DEFAULT now(),
    updated_at timestamptz   NOT NULL DEFAULT now(),
    version    bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_fee_policies PRIMARY KEY (id),
    CONSTRAINT ck_fee_policies_name_length CHECK (char_length(name) BETWEEN 1 AND 150),
    CONSTRAINT ck_fee_policies_type CHECK (type IN ('PER_SESSION', 'MONTHLY')),
    CONSTRAINT ck_fee_policies_amount CHECK (amount > 0 AND amount <= 1000000000),
    CONSTRAINT ck_fee_policies_currency CHECK (currency = 'VND'),
    CONSTRAINT ck_fee_policies_note_length CHECK (note IS NULL OR char_length(note) <= 500),
    CONSTRAINT ck_fee_policies_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);
CREATE INDEX idx_fee_policies_status_name ON fee_policies (status, name, id);

CREATE FUNCTION fee_policies_immutable_core() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path = pg_catalog, pg_temp
AS $$
BEGIN
    IF NEW.type <> OLD.type OR NEW.amount <> OLD.amount OR NEW.currency <> OLD.currency THEN
        RAISE EXCEPTION 'Loại, mức giá và tiền tệ của chính sách học phí không đổi được; hãy tạo chính sách mới'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END
$$;
CREATE TRIGGER trg_fee_policies_immutable_core
    BEFORE UPDATE ON fee_policies
    FOR EACH ROW EXECUTE FUNCTION fee_policies_immutable_core();

-- Chính sách áp dụng cho một ghi danh theo khoảng ngày. Tối đa một dòng "đang mở" (effective_to NULL) mỗi ghi danh;
-- không chồng khoảng do service kiểm tra dưới khóa dòng ghi danh. Không xóa dòng: lịch sử là căn cứ tính học phí.
CREATE TABLE enrollment_fee_policies (
    id             uuid        NOT NULL DEFAULT uuidv7(),
    enrollment_id  uuid        NOT NULL,
    fee_policy_id  uuid        NOT NULL,
    effective_from date        NOT NULL,
    effective_to   date,
    created_at     timestamptz NOT NULL DEFAULT now(),
    created_by     uuid        NOT NULL,

    CONSTRAINT pk_enrollment_fee_policies PRIMARY KEY (id),
    CONSTRAINT fk_enrollment_fee_policies_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (id),
    CONSTRAINT fk_enrollment_fee_policies_policy FOREIGN KEY (fee_policy_id) REFERENCES fee_policies (id),
    CONSTRAINT uq_enrollment_fee_policies_start UNIQUE (enrollment_id, effective_from),
    CONSTRAINT ck_enrollment_fee_policies_period CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE UNIQUE INDEX uq_enrollment_fee_policies_open ON enrollment_fee_policies (enrollment_id) WHERE effective_to IS NULL;
CREATE INDEX idx_enrollment_fee_policies_policy ON enrollment_fee_policies (fee_policy_id);
