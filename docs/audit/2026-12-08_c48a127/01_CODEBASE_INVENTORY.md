# 01 — Codebase Inventory

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Trạng thái Git

- Nhánh feature/TASK-013-frontend, HEAD c48a127da44f217354389363024b73a5a30057e0, 41 commit, không có remote, khoảng 17 nhánh local; main tụt 40 commit.
- Working tree: 65 mục chưa commit (đồng bộ UI ngày 2026-12-08, 2 tệp docs, và thư mục tạm .playwright-mcp do phiên audit tạo). **Audit đánh giá working tree**, không chỉ commit.

## Tech stack

| Lớp | Công nghệ (phiên bản khai báo) |
|---|---|
| Backend | Java 21, Spring Boot 4.1.3 (webmvc, security, validation, actuator), MyBatis starter 4.1.0, MapStruct 1.6.3, Flyway, PostgreSQL driver, ZXing 3.5.4 |
| Test backend | JUnit, Testcontainers, ArchUnit 1.5.1 |
| Frontend | Next.js 16.5.0, React 19.3.1, TypeScript 6.0.3, Tailwind 4.3.5; runtime dependency chỉ next/react/react-dom |
| Test frontend | Vitest 5.1.2, Testing Library, jsdom |
| DB | PostgreSQL 18.7 (compose, bind 127.0.0.1) |
| Ops | 2 script PowerShell (backup, restore-check), 1 script init role |

## Kích thước (tệp đã theo dõi trước thay đổi chưa commit)

| Phần | Tệp | Dòng |
|---|---|---|
| Backend main Java | 331 | 14.963 |
| Backend test | 80 (49 IT, 23 unit test class) | 13.812 |
| Backend resources | 60 | 3.191 |
| Frontend src | 150 | 6.660 (dòng thấp vì nhiều dòng rất dài, AUD-028) |
| Docs | 12 | 1.029 |
| Infra | 3 | 153 |

## Bản đồ repo và module

- backend/src/main/java/com/classos: common, tenancy, audit, identity (account, membership, access), security, platform (tenant, provisioning, migration, subscription), management (attendance, branch, classroom, dataimport, enrollment, fee, guardian, invoice, payment, report, schedule, settings, shared, staff, student, teacher), learning.
- frontend/src: app (route group public, auth, account, platform, management, learning), features, components, services, lib, hooks, types, styles, proxy.ts.
- docs, infra/ops, infra/postgres/init, compose.yml. **Không có** .github, Dockerfile, OpenAPI.

## Dependency map (module)

common ← tenancy, audit ← identity ← security ← platform; management dùng nền; learning dùng nền + service của management. Được kiểm bằng ArchitectureTest.

## Cấu hình

application.yml: hai Hikari pool (platform, tenant; 10 mỗi pool), actuator chỉ mở health, ẩn chi tiết lỗi, không có cấu hình logging/metrics. Profile riêng: create-user, migrate-platform, migrate-tenants, provision-worker. .env (gitignored) chỉ có biến DB. Ghi chú trong .env.example về role tenant chưa có quyền đã lỗi thời.
