# 21 — FinOps

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

Chưa có hạ tầng trả phí và chưa chọn nhà cung cấp nên **không có số chi phí**.

## Yếu tố chi phí khi triển khai

PostgreSQL (dung lượng, PITR), máy chạy API (JVM) + worker + Next.js, lưu trữ sao lưu, log/giám sát, tên miền và TLS, kênh thông báo/SMS nếu thêm.

## Lưu ý

- Một pool dùng chung nên số tenant không làm tăng kết nối; schema-per-tenant làm migration và catalog tăng theo số tenant.
- Giá gói đã seed trong DB (0 / 99.000 / 399.000 / 1.490.000đ) là giả thuyết chưa kiểm chứng (AGENTS §15).
- Dùng thử tự cấp gói CENTER 30 ngày; hết hạn chỉ giảm hạn mức thêm học viên, không chặn dùng.
