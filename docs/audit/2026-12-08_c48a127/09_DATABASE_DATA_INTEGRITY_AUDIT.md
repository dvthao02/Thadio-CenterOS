# 09 — Database & Data Integrity

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Thiết kế

Schema platform (11 migration) và schema mỗi tenant (13 migration), lịch sử Flyway riêng, clean bị tắt.

## Điểm mạnh

Chính sách phí bất biến lõi; hóa đơn phát hành và dòng được trigger bảo vệ; điều chỉnh không làm phải thu thấp hơn đã thu; phiếu thu bất biến, phân bổ đúng học viên và không vượt; constraint hoãn bắt phân bổ đủ; idempotency_key duy nhất; audit chỉ thêm; role runtime bị thu DELETE trên chứng từ và không có DDL.

## Điểm yếu

- Không ràng buộc chống giao khoảng ghi danh (AUD-002).
- Trạng thái học viên/lớp không lan sang ghi danh (AUD-003).
- Không theo dõi version migration theo tenant (AUD-022).
- Phiên hết hạn không dọn (AUD-030); audit chưa có retention.
- Tìm theo tên dùng LIKE; ở quy mô pilot chấp nhận được, hiệu năng lớn NOT_VERIFIED.
- platform.users không có đường cập nhật cho runtime (AUD-007).

## Chưa làm trong audit

Không chạy migration, không truy vấn hay sửa dữ liệu dev, không EXPLAIN, không kiểm tính nhất quán dữ liệu đang có. Nên chạy truy vấn **chỉ đọc** tìm ghi danh chồng khoảng và ghi danh ACTIVE của học viên đã lưu trữ trước khi sửa AUD-002/003.
