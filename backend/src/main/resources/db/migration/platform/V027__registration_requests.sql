-- Đăng ký chờ duyệt (PO duyệt 2026-12-08): trung tâm xin dùng thử ở trang công khai; ClassOS duyệt rồi mới tạo trung tâm.
-- Tên, số điện thoại, email là dữ liệu cá nhân: không đưa vào log hay audit.

CREATE TABLE platform.registration_requests (
    id           uuid        NOT NULL DEFAULT uuidv7(),
    center_name  text        NOT NULL,
    contact_name text        NOT NULL,
    phone        text        NOT NULL,
    email        text,
    note         text,
    status       text        NOT NULL DEFAULT 'PENDING',
    reason       text,
    tenant_id    uuid,
    created_at   timestamptz NOT NULL DEFAULT now(),
    decided_at   timestamptz,
    decided_by   uuid,

    CONSTRAINT pk_registration_requests PRIMARY KEY (id),
    CONSTRAINT fk_registration_requests_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_registration_requests_center CHECK (char_length(center_name) BETWEEN 1 AND 100),
    CONSTRAINT ck_registration_requests_contact CHECK (char_length(contact_name) BETWEEN 1 AND 100),
    CONSTRAINT ck_registration_requests_phone CHECK (char_length(phone) BETWEEN 6 AND 30),
    CONSTRAINT ck_registration_requests_email CHECK (email IS NULL OR char_length(email) BETWEEN 3 AND 254),
    CONSTRAINT ck_registration_requests_note CHECK (note IS NULL OR char_length(note) BETWEEN 1 AND 500),
    CONSTRAINT ck_registration_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_registration_requests_reason CHECK ((status = 'REJECTED') = (reason IS NOT NULL)),
    CONSTRAINT ck_registration_requests_tenant CHECK ((status = 'APPROVED') = (tenant_id IS NOT NULL)),
    CONSTRAINT ck_registration_requests_decided CHECK ((status = 'PENDING') = (decided_at IS NULL) AND (decided_at IS NULL) = (decided_by IS NULL))
);

-- Một số điện thoại chỉ có một đăng ký đang chờ: bấm gửi nhiều lần không sinh thêm dòng.
CREATE UNIQUE INDEX ux_registration_requests_pending_phone ON platform.registration_requests (phone) WHERE status = 'PENDING';
CREATE INDEX ix_registration_requests_status ON platform.registration_requests (status, created_at);

-- Nội dung người đăng ký gửi không sửa được, không xóa; runtime chỉ ghi quyết định.
GRANT SELECT, INSERT ON platform.registration_requests TO classos_platform;
GRANT UPDATE (status, reason, tenant_id, decided_at, decided_by) ON platform.registration_requests TO classos_platform;
