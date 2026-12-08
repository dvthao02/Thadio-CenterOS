-- Thu phí và chăm hạn (PO duyệt 2026-12-08): tài khoản ngân hàng nhận tiền thuê bao ClassOS, để soạn tin nhắc phí kèm VietQR.
-- Đây là tài khoản của ClassOS, tách biệt với tài khoản nhận học phí của trung tâm (BR-012).

ALTER TABLE platform.billing_settings
    ADD COLUMN bank_bin          text,
    ADD COLUMN bank_name         text,
    ADD COLUMN bank_account      text,
    ADD COLUMN bank_account_name text,
    -- Có thì đủ cả ba trường bắt buộc.
    ADD CONSTRAINT ck_billing_settings_bank CHECK (
        (bank_bin IS NULL AND bank_account IS NULL AND bank_account_name IS NULL AND bank_name IS NULL)
        OR (bank_bin ~ '^[0-9]{6}$' AND bank_account ~ '^[0-9A-Za-z]{4,19}$' AND char_length(bank_account_name) BETWEEN 1 AND 100
            AND (bank_name IS NULL OR char_length(bank_name) <= 60)));

GRANT UPDATE (bank_bin, bank_name, bank_account, bank_account_name) ON platform.billing_settings TO classos_platform;
