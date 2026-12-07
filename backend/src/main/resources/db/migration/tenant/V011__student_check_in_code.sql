-- Mã điểm danh QR của học viên (TASK-029). Mã ngẫu nhiên 128 bit, KHÔNG suy ra được từ ID hay họ tên, in lên thẻ học viên.
-- Mã chỉ dùng được bởi người đã đăng nhập có quyền điểm danh lớp đó (quét ở màn hình điểm danh), nên lộ mã không tự cấp quyền xem hồ sơ (BR-010);
-- nếu thẻ bị mất thì đổi mã (rotate). Mã không nằm trong các phản hồi hồ sơ học viên thông thường.
-- Cột có DEFAULT volatile nên mọi học viên đã có cũng được cấp một mã riêng khi thêm cột.
ALTER TABLE students
    ADD COLUMN check_in_code text NOT NULL DEFAULT replace(gen_random_uuid()::text, '-', '');
ALTER TABLE students
    ADD CONSTRAINT uq_students_check_in_code UNIQUE (check_in_code),
    ADD CONSTRAINT ck_students_check_in_code_format CHECK (check_in_code ~ '^[0-9a-f]{32}$');
