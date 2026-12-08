# 12 — DevOps & Infrastructure

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Trong repository

| Hạng mục | Trạng thái |
|---|---|
| Source control | Local, không remote (AUD-004) |
| CI/CD | Không |
| Container ứng dụng | Không |
| Compose | Chỉ PostgreSQL, bind localhost |
| Build tái lập | Maven Wrapper, pnpm lockfile, phiên bản khóa |
| Release/versioning | 0.0.1-SNAPSHOT, không tag/quy trình |
| Rollback | Không có tài liệu cho ứng dụng |
| Secret | .env local |
| DR | Script thủ công (AUD-009) |
| Tiến trình cần chạy | API, provision-worker, Next.js, PostgreSQL; migration chạy tay |

## Hạ tầng đang chạy

Chỉ có môi trường dev trên máy này (API :8080, Next dev :3000, container classos-postgres). Không biết có staging/production nào ngoài repo: NOT_VERIFIED.

Issue: AUD-004, 009, 010, 011, 015, 022, 036.
