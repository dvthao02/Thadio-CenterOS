# 02 — System Architecture

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Kiến trúc thực tế

```mermaid
flowchart LR
  B[Browser: admin. / center. / parent.] --> N[Next.js<br/>proxy.ts + rewrite /api]
  N --> S[Spring Boot API]
  S --> F[TraceId, rate limit, session, CSRF]
  F --> A[Kiểm quyền annotation + AccessService]
  A --> P[(schema platform<br/>role classos_platform)]
  A --> T[(schema tn******<br/>role classos_tenant)]
  W[provision-worker / migrate CLI<br/>role classos_migration] --> P
  W --> T
```

## Luồng dữ liệu lõi

```mermaid
flowchart LR
  E[Ghi danh] --> At[Điểm danh buổi] --> C[Chốt buổi] --> D[Hóa đơn nháp] --> I[Phát hành + snapshot] --> Pm[Phiếu thu + phân bổ] --> R[Công nợ / báo cáo]
  I --> L[Cổng phụ huynh]
```

Đứt đoạn đã thấy: ghi danh không gắn vòng đời học viên/lớp (AUD-002, 003); chốt buổi không mang dữ liệu đang hiển thị (AUD-001); phát hành không dẫn tới thông báo (AUD-017); điều chỉnh sau chốt không quay lại hóa đơn (AUD-020).

## Integration map

Không có tích hợp ngoài lúc chạy. VietQR và TOTP được sinh tại chỗ theo chuẩn, không gọi dịch vụ.

## Nhận xét

- **Điểm mạnh:** search_path đặt theo transaction và fail-closed; ba role DB tách; quyền DDL chỉ ở worker; transaction boundary ở service; ArchUnit giữ ranh giới.
- **Giới hạn đã biết:** một role tenant đọc/ghi mọi schema tenant, nên schema-per-tenant không phải ranh giới cứng (ADR-019). Membership (platform) và liên kết hồ sơ (tenant) là hai transaction, bù trừ bằng thu hồi, không nguyên tử. Rate limit nằm trong bộ nhớ một tiến trình.
- Không đề xuất đổi kiến trúc hay thêm hạ tầng (queue, cache, microservice).
