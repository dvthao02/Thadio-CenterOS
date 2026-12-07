# ClassOS

Nền tảng SaaS quản lý hoạt động giáo dục ngoài nhà trường (gia sư, lớp dạy thêm, trung tâm nhỏ). Giá trị cốt lõi của MVP: **điểm danh → tính học phí → gửi thông báo → ghi nhận thanh toán**.

> Trạng thái: đang xây dựng nền tảng backend (TASK-001 đến TASK-011B xong). Chưa có API nghiệp vụ giáo dục, chưa có frontend. Xem [docs/PROGRESS.md](docs/PROGRESS.md) để biết kết quả kiểm tra thực tế; các tài liệu thiết kế khác là ý định, chưa phải hệ thống đã kiểm thử.

## Đọc theo thứ tự
1. [AGENTS.md](AGENTS.md): blueprint và quy tắc làm việc (cũng là hướng dẫn cho Claude Code/Codex qua [CLAUDE.md](CLAUDE.md)).
2. [docs/PROGRESS.md](docs/PROGRESS.md): đang làm gì, đã quyết gì, còn vướng gì.
3. [docs/TASKS.md](docs/TASKS.md): backlog và trạng thái task.
4. [docs/DECISIONS.md](docs/DECISIONS.md): các quyết định kiến trúc (ADR) đã duyệt.
5. [docs/CONVENTIONS.md](docs/CONVENTIONS.md): quy tắc đặt tên.
6. [docs/PRODUCT.md](docs/PRODUCT.md) và [docs/OPEN_QUESTIONS.md](docs/OPEN_QUESTIONS.md): phạm vi MVP và câu hỏi nghiệp vụ còn mở.

## Công nghệ
Spring Boot 4.1.3 (Java 21) + MyBatis + MapStruct + PostgreSQL 18 (schema theo từng tenant) + Flyway; Next.js sẽ thêm ở TASK-013. Phiên bản đã khóa: xem [docs/DECISIONS.md](docs/DECISIONS.md).

## Bản đồ mã nguồn

Mở `classOS.code-workspace` trong VS Code để thấy các khối: backend, docs, infra, gốc dự án. Mọi tên vùng dùng thống nhất ở backend, frontend và tài liệu (ADR-018).

| Vùng / module | Thư mục (`backend/src/main/java/com/classos/`) | Nội dung |
|---|---|---|
| **platform** (Admin Portal) | `platform/` | Quản trị tổ chức, provisioning schema, migration (sau này: gói, thuê bao, cài đặt) |
| **management** (Management Portal) | `management/` | Nghiệp vụ trong schema từng tổ chức: học viên, lớp, điểm danh, học phí (từ TASK-014; chưa có code) |
| **learning** (Learning Portal) | `learning/` | Lớp API mỏng cho học sinh, người học, phụ huynh; gọi lại service của `management` (TASK-024; chưa có code) |
| nền: `common` | `common/` | Lỗi chuẩn, traceId, phân trang, `AuthenticatedUser`, cấu hình pool platform |
| nền: `tenancy` | `tenancy/` | Tenant context, `TenantTransactionManager` (`search_path` theo transaction), `registry/` (dữ liệu đăng ký tenant) |
| nền: `audit` | `audit/` | Nhật ký `platform.audit_events`, ghi cùng transaction |
| nền: `identity` | `identity/` | `account/` (người dùng, phiên), `membership/` (membership, role), `access/` (permission, data scope) |
| nền: `security` | `security/` | Bộ lọc đăng nhập, `@Require...Permission`, kiểm quyền |

- SQL: `backend/src/main/resources/mapper/platform/` (schema platform) và `mapper/tenant/` (schema từng tenant); migration ở `db/migration/platform/` và `db/migration/tenant/`.
- Hướng phụ thuộc: `common ← tenancy, audit ← identity ← security ← platform`; `management` dùng nền; `learning` dùng nền và service của `management`. Không có vòng; `ArchitectureTest` bảo vệ.
- Frontend (TASK-013) sẽ là một ứng dụng Next.js với ba route group `(platform)`, `(management)`, `(learning)`.
- Test: `backend/src/test/java/com/classos/` theo cùng cấu trúc; test tích hợp (`*IT`) cần Docker.

## Chạy dự án
Yêu cầu: JDK 21 (đặt `JAVA_HOME`). Maven đã có sẵn qua Maven Wrapper.

```powershell
cd backend
.\mvnw.cmd verify          # build + test
.\mvnw.cmd spring-boot:run # chạy ứng dụng, kiểm tra http://localhost:8080/actuator/health
```

### Database local (cần Docker Desktop đang chạy)

```powershell
Copy-Item .env.example .env          # lần đầu: rồi thay mọi change_me bằng mật khẩu dev của bạn
docker compose up -d                 # PostgreSQL 18 tại 127.0.0.1:5432
docker compose ps                    # chờ trạng thái healthy

# Nạp biến môi trường từ .env, rồi chạy migration platform (một lần, tự thoát)
Get-Content .env | Where-Object { $_ -match '^\s*[A-Z_]+=' } | ForEach-Object { $k,$v = $_ -split '=',2; Set-Item "env:$k" $v }
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=migrate-platform"
```

- Dừng database: `docker compose down`. Không thêm `-v` nếu muốn giữ dữ liệu local.
- Script tạo role (`infra/postgres/init/`) chỉ chạy khi volume còn trống. Đổi script sau đó cần tạo lại volume (mất dữ liệu local).
- `.\mvnw.cmd verify` chạy cả test tích hợp bằng Testcontainers nên **cần Docker đang chạy**.

Chạy ứng dụng (cần `.env` đã nạp như trên, vì thiếu `CLASSOS_DB_PLATFORM_PASSWORD` ứng dụng sẽ không khởi động):

```powershell
.\mvnw.cmd spring-boot:run          # http://localhost:8080/actuator/health
```

Chạy local qua HTTP (không phải HTTPS) thì phải tắt cờ `Secure` của cookie: `$env:CLASSOS_SECURITY_COOKIE_SECURE = "false"`. Mặc định cờ này bật.

Xác thực hai lớp (TOTP, ADR-021): đặt `CLASSOS_SECURITY_MFA_SECRET_KEY` (base64 của 32 byte, ví dụ `openssl rand -base64 32`) thì mọi tài khoản bật được MFA ở trang Bảo mật tài khoản; thêm `CLASSOS_SECURITY_REQUIRE_PLATFORM_MFA=true` để bắt buộc với quản trị platform (nên bật ở production). Mặc định tắt khi dev.

Tạo tài khoản dev để thử đăng nhập (chưa có đăng ký công khai), chạy một lần rồi tự thoát:

```powershell
$env:CLASSOS_NEW_USER_EMAIL = "dev@example.com"      # và/hoặc CLASSOS_NEW_USER_PHONE
$env:CLASSOS_NEW_USER_DISPLAY_NAME = "Tai khoan thu"
$env:CLASSOS_NEW_USER_PASSWORD = "<mật khẩu dev, từ 8 ký tự>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=create-user"
```

API đăng nhập: `GET /api/v1/auth/csrf` (lấy cookie `XSRF-TOKEN`), `POST /api/v1/auth/login` (`{identifier, password}`, kèm header `X-XSRF-TOKEN`), `GET /api/v1/auth/me`, `POST /api/v1/auth/logout`. Mọi đường dẫn khác cần đăng nhập.
Phân quyền: `GET /api/v1/auth/memberships` trả các tổ chức đang hoạt động của tôi kèm role và permission. Role: OWNER, MANAGER, TEACHER, ACCOUNTANT, GUARDIAN (và PLATFORM_ADMIN ở cấp platform); ma trận quyền nằm trong migration V003 và được khóa bằng test.

Quản trị tổ chức (chỉ PLATFORM_ADMIN): `POST /api/v1/platform/tenants` (`{slug, name, ownerIdentifier}`, chủ phải là tài khoản đã có), `GET /api/v1/platform/tenants?status=&page=&size=`, `GET /api/v1/platform/tenants/{id}`, `POST /api/v1/platform/tenants/{id}/suspend|reactivate|archive` (`{"reason":"NON_PAYMENT"}`, lý do là mã cố định). Tổ chức mới ở trạng thái PROVISIONING cho đến khi worker tạo xong schema (ACTIVE) hoặc thất bại (FAILED, thử lại bằng `POST /api/v1/platform/tenants/{id}/retry-provision`). Cấp quản trị platform chỉ qua profile `create-user` với `CLASSOS_NEW_USER_PLATFORM_ADMIN=true` và `CLASSOS_ALLOW_PLATFORM_ADMIN_CREATION=true`.

Worker tạo schema tenant (tiến trình riêng, cần `.env` đã nạp như trên; không chạy trong API vì cần quyền DDL):

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=provision-worker"   # chạy mãi, kiểm tra job mỗi 5 giây
$env:CLASSOS_PROVISIONING_RUN_ONCE = "true"                                # hoặc: xử lý hết job đang chờ rồi thoát
```

Hiện backend có: khung Spring Boot, health, migration platform (tenants, users, credentials, sessions, audit), MyBatis + MapStruct, lỗi chuẩn Problem Details kèm `traceId`, đăng nhập bằng email hoặc số điện thoại (session cookie + CSRF), membership và phân quyền theo role, Admin API tổ chức kèm audit, worker tạo schema tenant (Flyway tenant, chi nhánh mặc định). Chưa có API nghiệp vụ giáo dục (bắt đầu từ TASK-014). Frontend chưa tạo.

## Bảo mật
Không commit `.env`, khóa, token hay dữ liệu cá nhân thật. Chỉ dùng `.env.example` với giá trị giả.
