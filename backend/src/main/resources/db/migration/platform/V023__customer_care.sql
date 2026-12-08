-- Chăm sóc khách (PO duyệt 2026-12-08): ghi chú nội bộ theo trung tâm, có thể kèm ngày hẹn gọi lại. Trung tâm không nhìn thấy.
-- Nội dung là văn bản tự do: giao diện nhắc không ghi thông tin học viên; không chép vào nhật ký audit.
-- Dùng lại quyền platform.support.manage.

CREATE TABLE platform.care_notes (
    id           uuid        NOT NULL DEFAULT uuidv7(),
    tenant_id    uuid        NOT NULL,
    body         text        NOT NULL,
    follow_up_on date,
    done_at      timestamptz,
    done_by      uuid,
    created_by   uuid        NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT pk_care_notes PRIMARY KEY (id),
    CONSTRAINT fk_care_notes_tenant FOREIGN KEY (tenant_id) REFERENCES platform.tenants (id),
    CONSTRAINT ck_care_notes_body CHECK (char_length(body) BETWEEN 1 AND 2000),
    CONSTRAINT ck_care_notes_done CHECK ((done_at IS NULL) = (done_by IS NULL) AND (done_at IS NULL OR follow_up_on IS NOT NULL))
);

CREATE INDEX ix_care_notes_tenant ON platform.care_notes (tenant_id, created_at);
CREATE INDEX ix_care_notes_due ON platform.care_notes (follow_up_on) WHERE follow_up_on IS NOT NULL AND done_at IS NULL;

-- Nội dung chỉ thêm: runtime chỉ được đánh dấu đã làm xong lịch hẹn.
GRANT SELECT, INSERT ON platform.care_notes TO classos_platform;
GRANT UPDATE (done_at, done_by) ON platform.care_notes TO classos_platform;
