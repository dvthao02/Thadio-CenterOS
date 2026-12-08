# 27 — Release Go / No-Go

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Phán quyết: **NO-GO**

Áp dụng cho production và pilot có dữ liệu thật. Bằng chứng đủ để kết luận (không phải INSUFFICIENT EVIDENCE) vì nhiều gate bị trượt bởi lỗi đã xác minh.

| Mục đích sử dụng | Kết luận |
|---|---|
| Demo, dùng thử nội bộ dữ liệu giả | Được |
| Pilot dữ liệu thật | NO-GO |
| Production SaaS | NO-GO |

## Điều kiện chuyển sang CONDITIONAL GO cho pilot

1. Đóng AUD-001, 002, 003, 004, 005, 006, 008, 014 và có test.
2. Có cách đặt lại mật khẩu/khóa tài khoản (AUD-007).
3. Staging HTTPS dựng lại được, rate limit đúng (AUD-010, 015).
4. Sao lưu tự động ngoài máy và đã khôi phục trên máy khác (AUD-009); cảnh báo tối thiểu (AUD-011).
5. PO và người có chuyên môn pháp lý duyệt cách xử lý dữ liệu trẻ em (AUD-012).
6. Một vòng E2E thật: tạo lớp → ghi danh → điểm danh → hóa đơn → thu tiền → phụ huynh xem, theo từng vai.
7. Rủi ro HIGH còn lại được PO chấp nhận bằng văn bản.
