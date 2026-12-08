# 17 — Third-party Integrations

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

**NOT_APPLICABLE** cho tích hợp lúc chạy: không có thanh toán, email, SMS, Zalo, lưu trữ file hay API ngoài.

Liên quan: chuẩn VietQR/EMVCo sinh tại chỗ (có unit test CRC; **chưa quét thử bằng app ngân hàng thật**, theo TASKS.md); TOTP theo RFC 6238; phụ thuộc build là Maven Central và npm registry (AUD-036).

Khi thêm kênh thông báo (AUD-017) cần đánh giá lại: secret, retry, idempotency, chi phí, dữ liệu gửi ra ngoài.
