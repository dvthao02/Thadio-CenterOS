# 15 — Observability & SRE

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

| Câu hỏi | Trả lời được? |
|---|---|
| Lỗi ở đâu | Một phần: traceId trong phản hồi và log của lỗi |
| Người dùng/tenant nào | Một phần: vài log có tenantId; không gắn nhất quán |
| Tính năng nào | Chỉ qua stacktrace |
| Nguyên nhân khả dĩ | Qua log tại máy |
| Cách khôi phục | OPS_RUNBOOK khung, chưa diễn tập trên máy khác |
| Có mất dữ liệu không | Không có công cụ đối soát |
| Biết trước khi khách báo | **Không** |

Có: /actuator/health, traceId, audit một phần. Không có: log tập trung, metrics, tracing, dashboard, cảnh báo, SLO. Tiến trình dev trên máy này không ghi log ra tệp được cấu hình.

Issue: AUD-011, 023, 009.
