-- TASK-030: tài khoản ngân hàng nhận học phí của tổ chức (một tài khoản), dùng dựng mã VietQR trên hóa đơn.
-- Chỉ lưu thông tin nhận tiền công khai trên mã QR (BIN ngân hàng, số tài khoản, tên chủ tài khoản); KHÔNG lưu mật khẩu/khóa API ngân hàng.
-- Bảng singleton: cột singleton luôn true và duy nhất nên không thể có hai dòng.
CREATE TABLE bank_account (
    id             uuid        NOT NULL DEFAULT uuidv7(),
    singleton      boolean     NOT NULL DEFAULT true,
    bank_bin       text        NOT NULL,
    bank_name      text,
    account_number text        NOT NULL,
    account_name   text        NOT NULL,
    updated_by     uuid        NOT NULL,
    updated_at     timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_bank_account PRIMARY KEY (id),
    CONSTRAINT uq_bank_account_singleton UNIQUE (singleton),
    CONSTRAINT ck_bank_account_singleton CHECK (singleton),
    CONSTRAINT ck_bank_account_bin CHECK (bank_bin ~ '^[0-9]{6}$'),
    CONSTRAINT ck_bank_account_number CHECK (account_number ~ '^[0-9A-Za-z]{4,19}$'),
    CONSTRAINT ck_bank_account_name CHECK (char_length(account_name) BETWEEN 1 AND 100),
    CONSTRAINT ck_bank_account_bank_name CHECK (bank_name IS NULL OR char_length(bank_name) <= 100)
);
