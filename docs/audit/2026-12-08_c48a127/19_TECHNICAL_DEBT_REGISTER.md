# 19 — Technical Debt

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

| Khoản nợ | Loại | Quyết định | Lợi ích / chi phí | Issue |
|---|---|---|---|---|
| Backend module, tenancy, constraint | — | **Keep** | đang hoạt động, có test | — |
| Vòng đời ghi danh | Domain | **Improve** | tránh sai tiền / M | AUD-002, 003 |
| Role cộng dồn trong membership | Domain | **Improve** | M | AUD-024, 032 |
| Component FE một dòng, mẫu load lặp | Code | **Refactor** dần khi chạm vào | giảm lỗi / M | AUD-028 |
| Xử lý lỗi và quyền ở FE | Design | **Refactor** (hook chung) | S | AUD-014, 029 |
| window.prompt/confirm | UX | **Replace** bằng dialog | M | AUD-033 |
| /manage/[section] | Dead code | **Remove** | XS | AUD-034 |
| Test FE, coverage | Test | **Improve** | M | AUD-013 |
| Ops/CI/observability | Infrastructure | **Improve** (làm mới) | L | AUD-009–011 |
| Tài liệu trạng thái | Documentation | **Improve** | S | AUD-027 |
| tenantPath lặp giữa service | Code | **Refactor** | XS | AUD-028 |

Không có phần nào đáng viết lại.
