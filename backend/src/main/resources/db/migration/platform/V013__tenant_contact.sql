-- PA-03: thông tin liên hệ của tổ chức và quyền sửa tên. Liên hệ là dữ liệu cá nhân: không đưa vào log hay audit.
ALTER TABLE platform.tenants
    ADD COLUMN contact_name  text,
    ADD COLUMN contact_phone text,
    ADD COLUMN contact_email text,
    ADD CONSTRAINT ck_tenants_contact_name CHECK (contact_name IS NULL OR char_length(contact_name) BETWEEN 1 AND 100),
    ADD CONSTRAINT ck_tenants_contact_phone CHECK (contact_phone IS NULL OR char_length(contact_phone) BETWEEN 6 AND 30),
    ADD CONSTRAINT ck_tenants_contact_email CHECK (contact_email IS NULL OR char_length(contact_email) BETWEEN 3 AND 254);

-- slug, id và schema_name vẫn bất biến.
GRANT UPDATE (name, contact_name, contact_phone, contact_email) ON platform.tenants TO classos_platform;
