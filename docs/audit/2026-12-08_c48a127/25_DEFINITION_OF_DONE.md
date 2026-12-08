# 25 — Definition of Done cho tính năng sau này

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

| # | Tiêu chí | Cách xác minh |
|---|---|---|
| 1 | Acceptance criteria viết trước, quy tắc nghiệp vụ được PO duyệt | liên kết task/ADR |
| 2 | Chạy được từ UI tới DB trên backend thật | smoke ghi lại các bước |
| 3 | Thử với từng vai trò liên quan, gồm vai bị từ chối | component test + IT |
| 4 | Backend kiểm tenant, permission, data scope | IT; AuthorizationCoverageIT |
| 5 | Validation và thông báo lỗi cụ thể đến được người dùng | test UI nhánh lỗi |
| 6 | Không mất việc đang nhập; chặn gửi lặp | component test |
| 7 | Danh sách có phân trang, thử với hơn 100 bản ghi | test dữ liệu giả |
| 8 | Bất biến dữ liệu có ràng buộc DB khi có thể | test chèn sai bị từ chối |
| 9 | Hành động ảnh hưởng tiền/quyền/PII có audit | IT đọc audit |
| 10 | Có log đủ traceId, tenant; không log PII | rà log |
| 11 | Responsive 375px trở lên, bàn phím, tên truy cập | Playwright + thử tay |
| 12 | mvnw verify, lint, typecheck, test, build xanh trong CI | pipeline |
| 13 | Migration mới, có kế hoạch rollout và backup | review |
| 14 | Tài liệu API/trạng thái cập nhật | review diff |
| 15 | Có cách rollback | ghi trong PR |
