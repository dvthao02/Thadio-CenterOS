# 16 — Admin & Operations

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

| Nhu cầu vận hành | Hiện trạng |
|---|---|
| Danh sách/chi tiết tổ chức, tạm ngưng, mở lại, lưu trữ | Có UI/API |
| Thử lại provisioning, xem trạng thái | Có |
| Gói và thuê bao | Có (thủ công) |
| Tạo tài khoản chủ | Chỉ CLI (AUD-025) |
| Đặt lại mật khẩu, khóa tài khoản, gỡ MFA mất thiết bị | Không (AUD-007) |
| Xem audit | Không (AUD-023) |
| Trạng thái migration | Không (AUD-022) |
| Giám sát worker | Không (AUD-011) |
| Hỗ trợ khách (đọc dữ liệu có kiểm soát) | Không có quy trình; platform admin cố ý không đọc dữ liệu học viên |

Với 3–5 khách pilot, CLI và truy vấn DB còn chịu được nếu có runbook cho từng thao tác; đặt lại mật khẩu là thiếu sót gấp nhất.
