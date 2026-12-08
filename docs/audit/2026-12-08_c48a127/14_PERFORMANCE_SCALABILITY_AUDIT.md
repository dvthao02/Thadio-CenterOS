# 14 — Performance & Scalability

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

**Không đo benchmark hay load test; không có số liệu hiệu năng.**

## Quan sát tĩnh

- Phân trang và giới hạn phía server; statement timeout 15s; pool 10 + 10 dùng chung mọi tenant.
- Xuất CSV tối đa 10.000 dòng, khoảng 366 ngày.
- Mỗi request tenant truy vấn platform để lấy membership, role, permission (không cache; hợp lý ở quy mô này).
- Tạo nháp hàng loạt chạy đồng bộ trong một request; nhập CSV một transaction.
- LearningService lấy lớp theo từng con (N+1 nhỏ).
- Frontend: nhiều request song song mỗi màn; danh sách 100 phần tử không ảo hóa.
- Mở rộng ngang: rate limit trong bộ nhớ; phiên ở DB nên API không giữ trạng thái khác.

## Đề xuất khi có staging

Đo với 300 học viên, 12 tháng dữ liệu: lập nháp hàng loạt, danh sách hóa đơn, báo cáo công nợ; ghi thời gian và EXPLAIN. Chưa cần cache hay queue.
