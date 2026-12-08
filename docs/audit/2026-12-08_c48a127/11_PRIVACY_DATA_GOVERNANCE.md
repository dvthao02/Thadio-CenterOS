# 11 — Privacy & Data Governance

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

Không kết luận tuân thủ pháp luật; cần người có chuyên môn.

## Dữ liệu

Tài khoản (email/SĐT, tên), học viên (tên, ngày sinh, liên hệ, ghi chú tự do), người giám hộ, điểm danh, tài chính. Chủ thể gồm **trẻ em**. docs/PRIVACY.md liệt kê thiếu ngày sinh ở bảng dữ liệu học viên.

## Đã có

Phân quyền theo vai và phạm vi; platform admin không đọc dữ liệu học viên; xuất dữ liệu từng học viên (chỉ OWNER, có audit) nhưng chưa có UI; không dịch vụ thứ ba.

## Thiếu

- Xóa/ẩn danh, retention, đồng ý, xử lý sự cố (AUD-012).
- Gắn tài khoản chéo tổ chức lộ thông tin (AUD-016).
- Trường ghi chú tự do có thể chứa dữ liệu nhạy cảm, không có hướng dẫn.
- Giáo viên thấy điện thoại, email, ghi chú của học viên lớp mình (cân nhắc tối thiểu hóa).
- Sao lưu chứa PII không mã hóa (AUD-009).
