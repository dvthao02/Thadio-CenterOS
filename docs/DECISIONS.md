# ClassOS — Decisions (ADR)

## ADR-001 — Lựa chọn công nghệ

- Trạng thái: **Approved** (Product Owner duyệt qua Decision Gate A, 2026-12-03)
- Bối cảnh: dự án Greenfield, vừa học vừa xây; SaaS đa tenant, nghiệp vụ tài chính (học phí, công nợ) cần chính xác; người dùng muốn học Java/Spring.
- Phương án đã xét:
  - A. Java Modular Monolith: Next.js + Spring Boot + MyBatis + Flyway + PostgreSQL, Schema-per-Tenant.
  - B. Full-stack TypeScript: Next.js + NestJS + PostgreSQL, Schema-per-Tenant.
  - C. Next.js + Supabase: shared schema + `tenant_id` + RLS.
- **Quyết định: phương án A.** Giữ nguyên stack và kiến trúc ở AGENTS.md §3, §4, §6, §7.
- Lý do: nhất quán với blueprint; mạnh nhất cho transaction và tiền (BigDecimal/NUMERIC); kiểm thử PostgreSQL thật bằng Testcontainers; phù hợp mục tiêu học dài hạn.
- Đánh đổi: học lâu hơn, nhiều boilerplate, bản thử ra chậm hơn B và C.
- Phiên bản đã khóa tại TASK-004 (2026-12-03): Java 21 (Temurin 21.0.13), Spring Boot 4.1.3. Spring Boot 3.5 bị loại vì hết hỗ trợ mã nguồn mở 30/6/2026 (nguồn thứ cấp). Đã chạy `mvnw verify` thành công.
- MyBatis, MapStruct, Flyway, Testcontainers đã khóa ở ADR-011 và ADR-012.

## ADR-002 — Quy tắc đặt tên

- Trạng thái: **Approved** (Product Owner duyệt qua Decision Gate B, 2026-12-03)
- Quyết định: áp dụng toàn bộ gợi ý N1–N11 và đổi `sessions` (buổi học) thành `class_sessions`. Chi tiết tại [CONVENTIONS.md](CONVENTIONS.md).
- Lý do: theo thông lệ phổ biến của Java/Spring + Next.js, tên tự giải thích, tránh nhầm `session` nghiệp vụ với phiên đăng nhập.
- Đánh đổi: không có tên tiếng Việt trong code, cần bảng thuật ngữ để thống nhất.

## ADR-006 — Định danh bổ sung (UUID, tên schema, quy tắc DB/API)

- Trạng thái: **Approved** (2026-12-03). Chi tiết: [CONVENTIONS.md](CONVENTIONS.md).
- Điểm chính: UUID v7 cho dữ liệu nghiệp vụ, v4 cho tenant/user/token; schema tenant là `tn` + 6 ký tự ngẫu nhiên (thay `tenant_<32 hex>`).
- Đánh đổi tên schema: ngắn, không chứa dữ liệu cá nhân; không tự giải thích nên phải tra `platform.tenants`; 36^6 tổ hợp, trùng thì sinh lại nhờ ràng buộc UNIQUE.

## ADR-007 — Liên kết user, phạm vi pilot, vai trò gia sư

- Trạng thái: **Approved** (2026-12-03).
- `user_id` trong bảng tenant là UUID thường, **không FK** sang `platform.users`; quyền kiểm tra qua membership ở platform. Lý do: backup/restore từng tenant, tránh phụ thuộc chéo schema. Đánh đổi: phải tự kiểm tra tính hợp lệ ở tầng ứng dụng.
- Pilot đầu: **thu sau, theo buổi**; thu trước, theo tháng, prorate làm sau.
- Gia sư cá nhân dùng một tài khoản mang cả OWNER và TEACHER.
- Học phí theo buổi (Q2): buổi tính phí khi điểm danh là PRESENT, LATE hoặc ABSENT_UNEXCUSED; ABSENT_EXCUSED không tính. Buổi CANCELLED không tự thu phí. Chưa làm học bù và giảm phí khi đi muộn ở pilot đầu.
- Tiền (Q6): VND, số nguyên đồng, không lẻ. Lưu bằng kiểu số chính xác (NUMERIC), không float/double; kèm cột `currency`.

## ADR-008 — Cách ly tenant

- Trạng thái: **Approved** (2026-12-03). Chi tiết bắt buộc: AGENTS.md §6.3.
- Cơ chế đặt `search_path` và context tenant đã triển khai ở ADR-017 (TASK-011).
- Mỗi tổ chức một schema `tn` + 6 ký tự ngẫu nhiên, registry ở `platform.tenants` (`schema_name` UNIQUE, bất biến).
- Mỗi request tenant: một transaction, `search_path` đặt bằng `set_config(..., true)` trên đúng connection MyBatis dùng; tên schema lấy từ registry, không từ client. Một pool theo role (migration, platform, tenant), không pool theo tenant. Tắt cache cấp hai MyBatis.
- Rủi ro đã biết: nếu role runtime đọc được mọi schema thì schema không phải ranh giới bảo mật cứng; TASK-012 kiểm chứng bằng PostgreSQL thật (pool size 1, tenant A/B xen kẽ).

## ADR-009 — Đăng nhập

- Trạng thái: **Approved** (2026-12-03).
- Session cookie `HttpOnly`, `Secure`, `SameSite=Lax` + CSRF token; session lưu `platform.sessions`, chưa dùng Redis. Hash mật khẩu bằng encoder mặc định Spring Security; giới hạn số lần đăng nhập sai. MFA cho platform admin trước production.
- Phụ huynh vào bằng link mời (ADR-007); DB chỉ lưu băm của token.
- Đánh đổi: session trong DB chịu tải kém hơn Redis, chấp nhận ở quy mô pilot.

## ADR-010 — Phân quyền

- Trạng thái: **Approved** (2026-12-03).
- Permission là hằng số trong code; role gom permission; membership gắn role; mặc định từ chối. Backend kiểm tra membership + permission + data scope.
- Data scope MVP: cả tổ chức (OWNER), lớp được phân công (TEACHER), con có liên kết giám hộ (GUARDIAN). Phạm vi theo chi nhánh để sau.

## ADR-011 — PostgreSQL 18 và cách chạy migration platform

- Trạng thái: **Approved** (2026-12-03), đã triển khai ở TASK-005.
- PostgreSQL **18** (image `postgres:18.7-alpine`) cho local, CI và Testcontainers; có `uuidv7()` native cho UUID v7 (ADR-006). Volume mount vào `/var/lib/postgresql` (thư mục dữ liệu của bản 18 nằm trong thư mục con theo phiên bản).
- Ba role riêng: `classos_migration` (DDL, sở hữu schema `platform`), `classos_platform` (runtime, chỉ đọc/thêm tenant và sửa `status`), `classos_tenant` (chưa có quyền nào). Thu hồi quyền mặc định của PUBLIC trên database, schema `public` và `TEMP`. Tên role cố định, migration tham chiếu trực tiếp.
- Migration platform chạy bằng **Spring profile `migrate-platform`** (Flyway Java API, một lần rồi thoát, credential migration). API chạy bình thường không tự migrate và không giữ quyền DDL. Không dùng `spring-boot-starter-flyway`.
- `schema_name` và `id` của `platform.tenants` bất biến: runtime chỉ được UPDATE cột `status`, `updated_at`, `version`.
- Bản V001 chỉ có `platform.tenants`; `users`, `credentials`, `sessions` thêm ở V002 (TASK-007, ADR-013), `memberships` ở TASK-008.
- Đánh đổi: `mvnw verify` từ nay cần Docker chạy (test `*IT`); script tạo role chỉ chạy ở lần khởi tạo volume đầu tiên, đổi script sau đó cần tạo lại volume (mất dữ liệu local).
- Phiên bản đã khóa qua Spring Boot BOM 4.1.3: Flyway 12.4.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5.

## ADR-012 — Persistence, DTO và lỗi chuẩn (TASK-006)

- Trạng thái: **Approved** (2026-12-03), đã triển khai.
- Phiên bản khóa trong `pom.xml`: `mybatis-spring-boot-starter` **4.1.0** (POM của nó dựng trên Spring Boot 4.1.0; MyBatis 3.5.19, MyBatis-Spring 4.1.0), MapStruct **1.6.3** (1.7.0 mới chỉ có beta). Bean Validation do Spring Boot BOM quản lý.
- Cấu hình tường minh theo từng DataSource (`PlatformPersistenceConfig`: HikariCP + `SqlSessionFactory` + transaction manager + `@MapperScan` theo gói), để thêm pool tenant ở TASK-011 không phải làm lại. MyBatis: tắt cache cấp hai, `localCacheScope=STATEMENT`, `mapUnderscoreToCamelCase`. Tự đăng ký `UuidTypeHandler` vì MyBatis 3.5 không có handler cho UUID.
- Tiến trình migration (profile `migrate-platform`) loại DataSource/MyBatis/service runtime ra, chỉ dùng credential migration.
- MapStruct biên dịch với `unmappedTargetPolicy=ERROR` (đã kiểm chứng bằng thử nghiệm đột biến): thêm trường vào DTO mà không ánh xạ thì không biên dịch được. DTO `TenantResponse` cố ý không có `schemaName` và `version`.
- Lỗi chuẩn: Problem Details (RFC 9457) với `code` ổn định (`ErrorCode`) và `traceId`; `TraceIdFilter` luôn tự sinh traceId (không tin client), trả header `X-Trace-Id`. Không lộ stacktrace, SQL hay tên ràng buộc.
- **Chưa mở endpoint tenant nào** cho đến khi có đăng nhập (TASK-007), theo SEC-001.
- Test chặn `${...}` trong mapper XML (`MapperXmlGuardTest`).
- Đánh đổi: ứng dụng không khởi động nếu thiếu biến `CLASSOS_DB_PLATFORM_PASSWORD` (cố ý, fail closed).


## ADR-013 — Đăng nhập, phiên và CSRF (TASK-007)

- Trạng thái: **Approved** (2026-12-03), đã triển khai. Cụ thể hóa ADR-009.
- Quyết định của PO: đăng nhập bằng **email hoặc số điện thoại** (mỗi tài khoản có ít nhất một, mỗi loại UNIQUE); khóa 15 phút sau 5 lần sai liên tiếp, đếm theo tài khoản trong DB; phiên hết hạn sau 30 ngày không dùng, tối đa 90 ngày; tài khoản dev tạo bằng profile `create-user`.
- Bảng `platform.users`, `credentials`, `sessions` (migration V002). Email lưu chữ thường, số điện thoại lưu E.164 (`+84...`); `0901234567` và `84901234567` đều được hiểu là số Việt Nam. Role runtime chỉ có SELECT/INSERT và UPDATE đúng cột cần; không có DELETE; định danh và `token_hash` bất biến.
- Phiên tự viết (không dùng Spring Session JDBC): cookie giữ token ngẫu nhiên 256-bit, DB chỉ lưu SHA-256. Mỗi lần đăng nhập sinh token mới. `last_seen_at` chỉ ghi lại mỗi 5 phút. Cookie `HttpOnly`, `SameSite=Lax`, `Secure` mặc định bật (`classos.security.cookie-secure`), Max-Age = hạn tuyệt đối 90 ngày.
- Mật khẩu: `DelegatingPasswordEncoder` (bcrypt), có `upgradeEncoding`. Khi tạo: từ 8 ký tự và tối đa 72 byte UTF-8 (giới hạn bcrypt, từ chối thay vì cắt). Khi đăng nhập, mật khẩu quá dài luôn bị từ chối 401.
- Chống dò tài khoản: mọi lý do thất bại (không có tài khoản, sai mật khẩu, đang bị khóa, tài khoản bị vô hiệu) trả cùng `401 INVALID_CREDENTIALS` và đều tốn một lần băm. Khi đang khóa, mật khẩu đúng cũng bị từ chối và bộ đếm không tăng. Hết khóa thì đếm lại từ 0.
- CSRF: cookie `XSRF-TOKEN` (JS đọc được) + header `X-XSRF-TOKEN`, áp dụng cả cho đăng nhập; client gọi `GET /api/v1/auth/csrf` để lấy cookie (gọi lại nếu mất cookie).
- Từ chối mặc định: chỉ `/actuator/health`, `GET /api/v1/auth/csrf`, `POST /api/v1/auth/login` công khai; mọi đường dẫn khác cần phiên (kể cả đường dẫn không tồn tại trả 401, không lộ cấu trúc API). Lỗi 401/403 đi qua `GlobalExceptionHandler` nên cùng dạng Problem Details. Thêm mã `UNAUTHENTICATED`, `INVALID_CREDENTIALS`, `ACCESS_DENIED`, `CSRF_REJECTED`.
- Rủi ro đã biết: (1) số điện thoại chưa xác minh bằng OTP nên chưa mở đăng ký công khai; (2) khóa theo tài khoản cho phép kẻ xấu cố ý khóa tài khoản người khác 15 phút, giảm bằng giới hạn theo IP ở TASK-026; (3) chưa có job dọn phiên hết hạn (TASK-026); (4) `Authentication` chưa có role/permission (TASK-008).

## ADR-014 — Membership và RBAC (TASK-008)

- Trạng thái: **Approved** (2026-12-03), đã triển khai. Cụ thể hóa và điều chỉnh ADR-010.
- **Điều chỉnh ADR-010:** role, permission và ánh xạ role→permission nằm trong DB (bảng `roles`, `permissions`, `role_permissions`, đúng blueprint §6) thay vì chỉ trong code. Để không lệch nhau: mã permission vẫn là enum `Permission` trong code (dùng cho annotation); role runtime chỉ có `SELECT` trên ba bảng này nên quyền chỉ đổi qua migration có review; test `RbacMatrixIT` khóa ma trận (viết tay) và bảo đảm enum khớp DB hai chiều. Role tùy biến do tổ chức tự tạo: chưa làm.
- Bảng (migration V003): `memberships` (UNIQUE tenant+user, trạng thái `ACTIVE`/`SUSPENDED`/`REVOKED`, không xóa dòng), `membership_roles` (một người có thể mang nhiều role, ví dụ gia sư là OWNER + TEACHER), `user_platform_roles` (PLATFORM_ADMIN tách hẳn khỏi membership). Khóa ngoại kép (code, scope) ép role/permission tenant và platform không lẫn nhau: role tenant không thể có permission platform, PLATFORM_ADMIN không có permission nào đọc dữ liệu học viên (SEC-006).
- **Ma trận pilot** (OWNER có mọi quyền tenant trừ `parent.read`):
  - MANAGER: vận hành toàn tổ chức; chỉ XEM `tuition.read`, `payment.read`, `report.read`; không chốt hóa đơn, không ghi thu, không phân quyền.
  - TEACHER: `branch.read`, `teacher.read`, `student.read`, `class.read`, `attendance.read/write`; không có quyền tài chính.
  - ACCOUNTANT: `student.read`, `class.read`, học phí (`tuition.read/manage/finalize`), thu tiền (`payment.read/record`), `report.read`.
  - GUARDIAN: chỉ `parent.read`.
  - PLATFORM_ADMIN: `platform.tenant.read/manage`.
- **Phạm vi dữ liệu (chốt Q8 cho pilot):** MANAGER và ACCOUNTANT xem cả tổ chức (`ORGANIZATION`), TEACHER chỉ lớp được phân công (`ASSIGNED_CLASSES`), GUARDIAN chỉ con có liên kết giám hộ (`LINKED_CHILDREN`). TASK-008 chỉ cung cấp loại phạm vi trong `AccessContext`; việc lọc thật do module nghiệp vụ làm từ TASK-014. Phạm vi theo chi nhánh để sau.
- **Cách kiểm quyền:** annotation `@RequireTenantPermission(Permission.X)` (đường dẫn `/api/v1/tenants/{tenantId}/...`) và `@RequirePlatformPermission` (`/api/v1/platform/...`), kiểm bởi `AuthorizationManager` gắn qua advisor của Spring Security (có `LazyAuthorizationManager` để advisor hạ tầng không kéo bean nghiệp vụ dậy sớm). `tenantId` chỉ lấy từ đường dẫn rồi đối chiếu membership trong DB; header, query hay body của client không có tác dụng. Mỗi request tra DB, không cache, nên đổi role hay thu hồi có hiệu lực ngay.
- **Phản hồi:** chưa đăng nhập 401; tổ chức không tồn tại hoặc không có membership `ACTIVE` đều 404 `TENANT_NOT_FOUND` (cùng phản hồi, không dò được tổ chức có thật); có membership nhưng tenant không `ACTIVE` thì 403 `TENANT_UNAVAILABLE` (kiểm membership trước nên người ngoài không biết trạng thái tenant); thiếu permission 403 `ACCESS_DENIED`.
- **Chốt chặn:** `AuthorizationCoverageIT` quét mọi handler `/api/v1`; endpoint mới thiếu annotation quyền, không `public`, hoặc không thuộc nhóm `/auth`, `/tenants/{tenantId}`, `/platform` thì build đỏ.
- `MembershipService` (cấp, đổi role, thu hồi; chưa có API công khai riêng): không bao giờ bỏ OWNER cuối cùng (`LAST_OWNER_REQUIRED`, khóa dòng membership của tổ chức để hai thu hồi đồng thời không lách được); từ TASK-009 mọi thay đổi ghi `audit_events` (ADR-015).
- `GET /api/v1/auth/memberships`: các tổ chức đang hoạt động của tôi kèm role và permission (chỉ để frontend ẩn/hiện chức năng; backend luôn kiểm tra lại).
- Lỗi đã gặp và sửa khi làm: mặc định Spring Security coi mỗi request được xác thực bởi filter phiên tự viết là "vừa đăng nhập" và xóa cookie CSRF, buộc client gọi lại `/auth/csrf` trước mỗi lần ghi. Đã tắt bằng `csrf.sessionAuthenticationStrategy(NullAuthenticatedSessionStrategy)`; test hồi quy `AuthIT.shouldKeepCsrfCookieAcrossAuthenticatedRequests`. (Bug này tồn tại từ TASK-007 nhưng chưa lộ vì các test cũ chỉ ghi một lần sau đăng nhập.)
- Rủi ro đã biết: quyền nằm trong SQL migration nên sai một dòng seed là sai quyền (giảm bằng test khóa ma trận); mỗi request thêm vài truy vấn (chấp nhận ở quy mô pilot); chưa có cách tạo membership từ bên ngoài đến TASK-009/010; CSRF double-submit chưa xoay token khi đăng nhập (xem xét ở TASK-026).

## ADR-015 — Tenant registry, Admin API và audit (TASK-009)

- Trạng thái: Approved (2026-12-03). Chốt Q7 cho pilot.
- **Ai tạo tổ chức:** chỉ platform admin, qua `POST /api/v1/platform/tenants` (`{slug, name, ownerIdentifier}`). Chủ phải là tài khoản **đã có** (email hoặc số điện thoại, cùng quy tắc chuẩn hóa với đăng nhập) và đang ACTIVE; không tạo tài khoản ngầm. Tự đăng ký công khai chưa làm (cần xác minh email/SĐT).
- **Tạo xong ở `PROVISIONING`:** một transaction ghi tenant + membership OWNER + audit; không có schema thật cho đến TASK-010 (worker tạo schema, migration, seed rồi mới ACTIVE). Chủ chưa vào được dữ liệu tổ chức trong lúc đó vì membership chỉ tính khi tenant ACTIVE.
- **`schema_name`:** `tn` + 6 ký tự `[a-z0-9]` do `SecureRandom` ở server sinh (ADR-006); client có gửi `schemaName`/`status` cũng bị bỏ qua; không bao giờ có trong response. Trùng schema_name (cực hiếm) thì sinh lại tối đa 5 lần, mỗi lần một transaction riêng (PostgreSQL hủy cả transaction khi vi phạm ràng buộc). Trùng slug trả 409 `SLUG_UNAVAILABLE`; slug dành riêng (`admin`, `app`, `api`...) cũng vậy.
- **Đổi trạng thái do admin:** `suspend` (ACTIVE→SUSPENDED), `reactivate` (SUSPENDED→ACTIVE), `archive` (ACTIVE/SUSPENDED/FAILED→ARCHIVED, điểm cuối). Chuyển do hệ thống (PROVISIONING→ACTIVE/FAILED, FAILED→PROVISIONING) thuộc TASK-010. Dùng so-sánh-và-đặt (`UPDATE ... WHERE status = <cũ>`) nên hai thao tác đồng thời chỉ một thắng, còn lại 409. Lý do là **mã cố định** (`REQUESTED_BY_OWNER`, `NON_PAYMENT`, `POLICY_VIOLATION`, `OTHER`), không văn bản tự do, để audit không chứa dữ liệu cá nhân. Tạm khóa có hiệu lực ngay (mỗi request kiểm lại, ADR-014): thành viên nhận 403 `TENANT_UNAVAILABLE`.
- **Audit (`platform.audit_events`, migration V004):** chỉ thêm; role runtime chỉ có `SELECT, INSERT` (không UPDATE/DELETE/TRUNCATE). Cột thường (không jsonb): người thực hiện, hành động `nhom.hanh_dong`, đối tượng, tenant, giá trị cũ/mới (mã trạng thái/role, không email/SĐT), mã lý do, `traceId`. Cố ý không có khóa ngoại để audit sống độc lập với user/tenant. `AuditService.record` dùng `Propagation.MANDATORY`: bắt buộc nằm trong transaction của thay đổi nên không có thay đổi thiếu dấu vết, cũng không có dấu vết của thay đổi đã hoàn tác. Ghi cho: tạo tenant, đổi trạng thái, cấp/đổi role/thu hồi membership, cấp quản trị platform. Chưa có API đọc audit (TASK-025).
- **Cấp quản trị platform:** không có API. Chỉ profile `create-user` với `CLASSOS_NEW_USER_PLATFORM_ADMIN=true` **và** `CLASSOS_ALLOW_PLATFORM_ADMIN_CREATION=true` (thiếu cờ thứ hai thì dừng trước khi tạo gì). Production cần MFA cho admin trước khi mở (TASK-026).
- **API đọc:** `GET /platform/tenants?status=&page=&size=` (size ≤ 100, kèm `totalItems`) và `GET /platform/tenants/{id}` (kèm chủ đang hoạt động: chỉ id và tên hiển thị). Quyền `platform.tenant.read/manage`; PLATFORM_ADMIN vẫn không đọc được dữ liệu học viên (SEC-006).
- Đã thêm: `tenants.name` (1..100 ký tự; tenant cũ lấy slug làm tên).
- Rủi ro còn lại: tenant mồ côi ở PROVISIONING nếu TASK-010 chưa chạy (chỉ lưu trữ được khi đã FAILED/ACTIVE/SUSPENDED); tên tổ chức không duy nhất (chỉ slug duy nhất); chưa giới hạn tần suất gọi Admin API (TASK-026).

## ADR-016 — Tạo schema tenant (provisioning) (TASK-010)

- Trạng thái: **Approved** (2026-12-03), đã triển khai. Cụ thể hóa ADR-008 và AGENTS.md §5.2, §6.4.
- **Hàng đợi:** bảng `platform.provision_jobs` (migration V005; trạng thái `PENDING/RUNNING/SUCCEEDED/FAILED`, `attempts`, `error_code`, `locked_until`). Unique một phần: mỗi tổ chức tối đa **một job đang mở** (PENDING hoặc RUNNING). Job tạo trong **cùng transaction** với tenant (`TenantRegistrar`) nên không có tenant PROVISIONING mồ côi thiếu job; V005 bù job cho tenant PROVISIONING đã có từ trước.
- **Worker là tiến trình riêng** (`provision-worker`, chạy mãi hoặc `classos.provisioning.run-once=true`), không chạy trong API vì cần quyền DDL. Bean worker chỉ tồn tại khi `classos.provisioning.enabled=true` (profile bật sẵn); API runtime không bật nên không có credential DDL (có test). Hai bộ credential tách nhau: pool `classos_platform` cho metadata (job, trạng thái tenant, audit) và kết nối `classos_migration` chỉ cho DDL (tạo schema, grant, Flyway).
- **Nhận job:** `UPDATE ... WHERE id = (SELECT ... FOR UPDATE SKIP LOCKED LIMIT 1) RETURNING`, đặt `locked_until` (mặc định 10 phút). Job RUNNING quá hạn (worker đã chết) được nhận lại; vượt 3 lần nhận thì FAILED `ATTEMPTS_EXCEEDED`. `SKIP LOCKED` chỉ để không đứng chờ (tính đúng nhờ kiểm lại trạng thái sau khi khóa); có test riêng cho hành vi bỏ qua dòng bị khóa.
- **Các bước DDL (đều idempotent, chạy lại an toàn):** khóa advisory theo tenant trên kết nối DDL → `CREATE SCHEMA` (chủ sở hữu `classos_migration`) nếu chưa có → thu hồi quyền PUBLIC, cấp `USAGE` và quyền mặc định `SELECT/INSERT/UPDATE/DELETE` trên bảng cho `classos_tenant` → Flyway (`defaultSchema` riêng, `createSchemas=false`, `cleanDisabled`) → thu lại mọi quyền của `classos_tenant` trên `flyway_schema_history` → kiểm tra sau cùng. Không bao giờ xóa schema.
- **Schema đã tồn tại:** chỉ dùng tiếp nếu đúng chủ sở hữu và (có lịch sử Flyway hoặc còn trống); ngược lại `SCHEMA_CONFLICT` và không đụng vào.
- **Kiểm tra sau cùng:** không còn migration chờ/lỗi, đúng một chi nhánh mặc định, `classos_tenant` có đủ quyền DML trên bảng nghiệp vụ nhưng không CREATE trong schema và không đụng lịch sử Flyway, `classos_platform` không dùng được schema tenant. **Chỉ khi đạt mới `ACTIVE`**, trong một transaction duy nhất (so-sánh-và-đặt PROVISIONING→ACTIVE + job SUCCEEDED + audit `tenant.provisioned`).
- **Lỗi:** mã cố định `MIGRATION_FAILED`, `SCHEMA_CONFLICT`, `VERIFICATION_FAILED`, `ATTEMPTS_EXCEEDED`, `TENANT_STATE_CHANGED`, `UNEXPECTED` (có ràng buộc CHECK ở DB). Thông điệp ngoại lệ (có thể chứa SQL) chỉ ở log kèm `traceId`; DB, audit và API chỉ có mã. Tenant → FAILED kèm audit `tenant.provisioning_failed`. **Không tự thử lại** (chốt 2026-12-03): admin gọi `POST /platform/tenants/{id}/retry-provision` (FAILED→PROVISIONING + job mới + audit `tenant.provision_retried`; trạng thái khác 409).
- **Tên schema trong DDL:** luôn lấy từ `platform.tenants`, kiểm tra `^tn[a-z0-9]{6}$` rồi đặt trong dấu nháy kép (DDL không bind được tên đối tượng).
- **Migration tenant đầu tiên** (`db/migration/tenant/V001__branches.sql`): chỉ bảng `branches` (đúng một chi nhánh mặc định bằng unique một phần) và dòng seed "Chi nhánh chính" ngay trong migration (nguyên tử, tự idempotent). Các bảng khác thêm ở task tương ứng.
- **Rủi ro còn lại (chấp nhận):** `classos_tenant` đọc/ghi được mọi schema tenant nên schema chưa phải ranh giới cứng (AGENTS.md §6.3) — TASK-012 kiểm chứng và quyết định có cần role theo tenant; chưa có lệnh "migrate mọi tenant đang ACTIVE" khi có migration tenant mới (V002 ở TASK-014 phải kèm lệnh này); tenant ACTIVE tạo trước TASK-010 bằng SQL tay (`lop-co-hoa` trên máy dev) không có schema thật; worker một tiến trình là đủ cho pilot (đã an toàn khi chạy nhiều).

## ADR-017 — Tenant context và transaction (TASK-011)

- Trạng thái: **Approved** (2026-12-03), đã triển khai. Cụ thể hóa AGENTS.md §6.3 và ADR-003/008.
- Cập nhật vị trí mã (ADR-018): `tenancy` chỉ phụ thuộc `common`; Tenant/TenantStatus/TenantMapper ở `tenancy.registry`; mapper tenant nằm ở `com.classos.management` và `com.classos.learning` (không còn `com.classos.modules`); `AccessContext` ở `identity.access` và đọc qua `TenantScoped`.
- **Một pool tenant** (role `classos_tenant`, không DDL, không thấy `platform`), không pool theo tenant. Pool đặt `connectionInitSql = SET search_path = pg_catalog`: truy vấn ngoài transaction tenant không rơi vào schema nào và báo lỗi "bảng không tồn tại".
- **Nơi duy nhất đặt `search_path`:** `TenantTransactionManager.doBegin` (kế thừa `DataSourceTransactionManager`). Thứ tự: lấy tenantId từ `TenantContextSource` → `TenantRegistry.resolveActive` (tra `platform.tenants`, bắt buộc ACTIVE, không cache nên tạm khóa có hiệu lực ở transaction kế tiếp) → lấy connection → `SELECT set_config('search_path', ?, true)` với giá trị `pg_catalog, tnxxxxxx` do server dựng (bind parameter, đã kiểm `^tn[a-z0-9]{6}$`). Tham số `true` = chỉ trong transaction, tự về mặc định khi commit/rollback nên connection trả về pool sạch. MyBatis-Spring lấy connection qua cùng DataSource nên dùng đúng connection này. Không có đường nào bắt đầu transaction tenant mà không qua đây, nên dev không thể quên.
- **Nguồn context (`TenantContextSource`):** (1) `AccessContext` của request, chỉ có sau khi `@RequireTenantPermission` đã kiểm quyền; (2) phạm vi tường minh `open(tenantId)` (qua `TenantExecutor`) cho job, test, tác vụ nền. Hai nguồn mâu thuẫn, hoặc đổi sang tenant khác khi đang trong phạm vi/transaction, đều ném `TenantContextException` (500 chung chung, không lộ chi tiết). Luồng khác không thừa kế gì (ThreadLocal thường) nên async phải tự `open`.
- **Đóng cửa:** thiếu context, tenant lạ hoặc không ACTIVE thì lỗi TRƯỚC khi lấy connection. Đặt `search_path` lỗi thì rollback và trả connection ngay. Ngăn xếp context trên luồng hỗ trợ `REQUIRES_NEW`.
- **Ranh giới hai pool:** transaction tenant và platform là hai connection riêng, không chung transaction; audit của hành động tenant phải ghi trong tenant (chưa làm). Mapper nghiệp vụ tenant nằm ở `com.classos.modules` (`@MapperScan` riêng, XML ở `mapper/tenant`, không nhắc `platform.`); `TenantTransactionGuardTest` bắt `@Transactional` nghiệp vụ dùng nhầm manager. MyBatis cache cấp 2 tắt, local cache cấp STATEMENT.
- **Kiểm chứng:** `TenantTransactionIT` (pool size 1: A→B→A, rollback, chỉ-đọc, lồng nhau, không rò connection), `TenantContextFailClosedIT`, `TenantConcurrencyIT` (8 luồng × 60 vòng, pool 3), `TenantHttpContextIT` (HTTP thật, header/query giả mạo vô tác dụng). Test dùng mapper/service thăm dò đặt trong test, chưa có mapper nghiệp vụ.
- **Đột biến đã thử:** `set_config(..., false)`, bỏ `connectionInitSql`, bỏ `pop()` khi dọn, bỏ chặn đổi tenant trong phạm vi, registry nhận tenant không ACTIVE đều bị test bắt. Ngoại lệ: kiểm tra đổi tenant trong `TenantExecutor` thừa so với kiểm tra ở `open()` nên bỏ nó không đổi hành vi (giữ làm lớp phòng thủ thứ hai).
- **Bug tìm ra khi chạy tay:** `classpath:mapper/tenant/*.xml` ném lỗi khi thư mục chưa tồn tại ở bản chạy thật (chỉ test mới có XML); đã đổi sang `classpath*:`.
- **Rủi ro còn lại (chấp nhận):** `classos_tenant` vẫn đọc/ghi được mọi schema tenant nên chưa là ranh giới cứng. TASK-012 làm ma trận đối kháng (SEC-002/003/004/006, DB-001/002) và review độc lập, quyết định có cần role-per-tenant không.

## ADR-018 — Ba vùng và bốn module nền của backend (TASK-011B)

- Trạng thái: **Approved** (2026-12-03), đã triển khai. Cụ thể hóa AGENTS.md §2 và §7. Không đổi API, DB, migration hay hành vi (chỉ di chuyển package, đổi import, namespace mapper XML và cấu hình quét).
- **Ba vùng** (tên thống nhất ở backend, frontend và tài liệu): `platform` (Admin Portal), `management` (Management Portal), `learning` (Learning Portal; học sinh, người học, phụ huynh). "Center Portal" đổi thành Management vì gia sư cá nhân không phải trung tâm; "Parent Portal" đổi thành Learning vì người dùng không chỉ là phụ huynh. Không dùng `family`, `parent`, `member` (đụng `membership`), `center`, `workspace` làm tên vùng. Role `GUARDIAN` giữ nguyên.
- **Bốn module nền** + `audit`: `common`, `tenancy` (kèm `tenancy.registry`), `audit`, `identity` (`account`, `membership`, `access`), `security`.
- **Hướng phụ thuộc (DAG, ArchUnit bảo vệ):** `common ← tenancy`, `common ← audit`, `tenancy+audit ← identity ← security ← platform`; `management` dùng nền, không dùng `platform`; `learning` dùng nền và service công khai của `management`, không chạm Mapper của `management`. `common` không phụ thuộc module nào.
- **Điều chỉnh so với bản đề xuất ban đầu (do đồ thị phụ thuộc thật có 6 vòng):** (D1) `audit` cấp cao, không trong `platform`, vì `identity`/`membership` ghi audit cùng transaction (`MANDATORY`); (D2) `Tenant`, `TenantStatus`, `TenantMapper` vào `tenancy.registry` (cả identity, provisioning và Admin API cần), nên `tenancy` không phụ thuộc `platform`; (D3) `AuthenticatedUser` vào `common.auth` để `audit` không import `identity`; (D4) `Permission`, `DataScope`, `AccessContext` vào `identity.access`, `SecurityProperties` đổi thành `AuthProperties` (tiền tố `classos.security` giữ nguyên) để `identity` không import `security`; (D5) interface `TenantScoped` trong `tenancy` (AccessContext implements), khóa request attribute nay là `TenantScoped.REQUEST_ATTRIBUTE`; (D6) `PlatformPersistenceConfig` vào `common.persistence` (chỉ tham chiếu gói bằng chuỗi); (D7) module hiện có giữ phẳng, chưa tách thư mục con `controller/ service/ mapper/` (quyền `package-private`, diff lớn), chỉ áp dụng cho module mới khi đủ lớn; (D8) `management` không được phụ thuộc `platform` (chặt hơn đề xuất).
- **Mapper:** pool platform quét `platform`, `audit`, `tenancy.registry`, `identity`; pool tenant quét `management`, `learning`; hai nhóm không giao nhau (`ArchitectureTest` + `MapperXmlGuardTest` kiểm namespace, lớp được nhắc tới và nhóm quét). `PlatformPersistenceConfig` liệt kê tường minh các gói.
- **Frontend (định hướng, chưa tạo):** một ứng dụng Next.js (App Router), route group `(public) (auth) (platform) (management) (learning)`; route group không tạo URL segment nên URL phải thiết kế: `/` đăng nhập hoặc landing, `/manage/...`, `/learning/...`. `features/{platform,management,learning}`. Không monorepo nhiều app trong MVP.
- **Tài khoản (định hướng):** model phải mở được cho học sinh, người học trưởng thành, người giám hộ, một phụ huynh nhiều học sinh, một tài khoản nhiều vai trò hoặc nhiều tổ chức; không giả định mọi người dùng Learning Portal là phụ huynh. Role hiện có `OWNER, MANAGER, TEACHER, ACCOUNTANT, GUARDIAN`; thêm role (ví dụ `STUDENT`) cần migration, là task riêng.
- **Thuật ngữ:** Tenant = ranh giới cô lập dữ liệu (schema); Organization = tổ chức giáo dục; Account = tài khoản đăng nhập (class `User`); Membership = quan hệ tài khoản và tổ chức; Student; Guardian; Role; Permission.
- **Kiểm chứng:** 128 unit + 185 integration, 0 lỗi (baseline 115 + 185; thêm 12 test ArchUnit và 1 test guard mapper); SHA-256 6 file migration không đổi; thử lại 3 đột biến tenant isolation (`set_config` false, bỏ `connectionInitSql`, registry nhận tenant không ACTIVE) đều bị bắt; chạy tay API: health UP, 401 khi chưa đăng nhập.
- **Nợ và câu hỏi mở:** subdomain theo tenant và cookie giữa các host (`OPEN_QUESTIONS` Q14), đường dẫn API Learning (Q15), audit cục bộ trong tenant (Q16), tài khoản học sinh (Q17). Chưa tạo `management/*`, `learning/*`, `platform/{subscription,billing,setting}`.

## ERD logic — lát cắt pilot gia sư (thu sau, theo buổi)

`branches` (một mặc định) → `teachers`, `students`, `guardians`, `student_guardians` → `classes`, `class_teachers`, `enrollments` → `class_sessions` → `attendance` → `fee_policies`, `enrollment_fee_policies` → `invoices`, `invoice_items` → `payments`, `payment_allocations`.

Ràng buộc bắt buộc đưa vào thiết kế vật lý:
- `attendance.class_id` + khóa ngoại kép tới `class_sessions(id, class_id)` và `enrollments(id, class_id)`; unique (`class_session_id`, `enrollment_id`) (BR-004).
- `invoices` unique (`student_id`, kỳ tính) (BR-006).
- `payments.student_id`; allocation dùng khóa ngoại kép để không gán vào hóa đơn học viên khác; unique `idempotency_key` trên `payments` (BR-009).
- `invoice_items` lưu snapshot đơn giá và chính sách khi chốt (BR-005).
- Số dư trả trước = phiếu thu chưa phân bổ; chưa cần ở pilot đầu.
- `user_id` trong bảng tenant là UUID thường, không FK (ADR-007).
- Rủi ro còn lại: Q4, Q5 (prorate, hóa đơn gộp nhiều lớp) chưa chốt nên `invoices`/`invoice_items` chỉ thiết kế cho một học viên, theo kỳ.
- Link mời phụ huynh: dùng một lần, chỉ để tạo tài khoản và liên kết với con (không phải link xem hồ sơ); hết hạn sau **7 ngày** nếu chưa dùng; hết hạn không ảnh hưởng quyền đã cấp. Còn mở: nhiều người giám hộ, thu hồi quyền (OPEN_QUESTIONS Q11).

## ADR-019 — Cổng cách ly tenant và công cụ migrate mọi tenant (TASK-012)

- Trạng thái: **Approved** theo ủy quyền của PO ("chọn phương án tối ưu", 2026-12-06); PO có thể đổi. Cụ thể hóa AGENTS.md §6.3, ADR-008 và ADR-017.
- **Quyết định về ranh giới:** giữ schema-per-tenant + một pool tenant + `search_path` theo transaction cho pilot; **không** làm role-per-tenant hay database-per-tenant bây giờ. Lý do: `SET LOCAL ROLE` trong một pool chung chỉ chặn lỗi mapper (viết nhầm tên schema), không chặn kẻ đã chạy được SQL tùy ý (họ gọi `SET ROLE` sang tenant khác); cách ly cứng thật cần credential riêng theo tenant, kéo theo pool theo tenant (ADR-017 cấm ở MVP). Chi phí và độ phức tạp không cân xứng với 3–5 tổ chức pilot.
- **Rủi ro còn lại (đã đo, không giấu):** role `classos_tenant` đọc/ghi được mọi schema tenant nếu SQL ghi tên schema tường minh. `TenantRoleAdversarialIT` ghi nhận điều này bằng test (đỏ nếu sau này siết, để cập nhật ADR) và đo thêm những gì role KHÔNG làm được: đổi/leo role, tạo schema/bảng/hàm/bảng tạm/extension, COPY PROGRAM, đọc file máy chủ, đọc `platform.*` và `pg_authid`, sửa lịch sử Flyway, TRUNCATE/DROP.
- **Biện pháp bù (bắt buộc):** `TenantMapperSqlGuardTest` chặn SQL trong mapper tenant (XML ở `mapper/tenant`, Java ở `management`, `learning`) tự chọn schema (`schema.bang`, tên `tnxxxxxx`), đụng `search_path`/`set_config`/`SET ROLE`, hay có DDL/GRANT/COPY; kèm test tự kiểm bộ lọc không vô hiệu. Cộng với `MapperXmlGuardTest` (không `${}`), `TenantTransactionGuardTest`, `AuthorizationCoverageIT`.
- **Khi nào xem lại:** trước khi có khách thật ngoài pilot, hoặc khi có hơn khoảng 20 tổ chức, hoặc khách yêu cầu cách ly hợp đồng: đánh giá role/credential theo tenant có pool nhỏ hoặc database-per-tenant (ADR mới).
- **Công cụ migrate mọi tenant (trả nợ ADR-016):** profile `migrate-tenants` (`MigrateTenantsRunner` → `TenantMigrationService`): lần lượt từng tổ chức ACTIVE (không song song), dùng cùng khóa advisory với provisioning, từ chối schema không có lịch sử Flyway, kiểm tra sau cùng như khi tạo mới; một tổ chức lỗi không dừng tổ chức khác, kết quả có danh sách thất bại và mã thoát 1. Đường dẫn migration cấu hình được nhiều vị trí (phân tách bằng dấu phẩy) để test giả lập migration mới. `TenantMigrationIT` (3 test). Quy trình rollout thật: backup → chạy với một tổ chức (canary) → chạy toàn bộ; app phải tương thích schema cũ và mới trong lúc chạy. Chưa tự động chặn tổ chức lỗi (nợ TASK-026).
- **API cho frontend:** thêm `GET /api/v1/auth/platform-access` → `{permissions: [...]}` (rỗng với tài khoản thường) vì `/auth/me` không mang quyền platform; chỉ để ẩn/hiện giao diện, không phải bảo mật.
- **Ma trận kiểm thử:** `docs/TEST_PLAN.md`. SEC-005 chưa làm được vì chưa có lớp/giám hộ (TASK-016/018/024).

### ADR-019 — Phụ lục: review độc lập TASK-012 (Codex, 2026-12-06) và cách xử lý

Reviewer đọc mã (không chạy test) và nêu 5 phát hiện; kết luận chung: chưa thấy đường HTTP hiện tại cho phép tenant A điều khiển SQL hay `schema_name`.
1. **Cao — role tenant đọc/ghi chéo schema:** đúng như ADR-019 đã ghi; đồng ý không coi `search_path`/regex là ranh giới bảo mật; bắt buộc xem lại trước khách thật ngoài pilot (credential theo tenant hoặc database-per-tenant). Bổ sung: quy tắc ArchUnit `shouldKeepTenantBusinessCodeOnXmlMappersOnly` (mã `management`/`learning` không dùng DataSource/JDBC/SqlSession, không SQL bằng annotation hay Provider) — đóng lỗ hổng "nối chuỗi tên schema" mà regex không thấy.
2. **Trung bình — TEACHER đọc danh bạ giáo viên (kèm điện thoại, email) dù data scope là lớp được phân công:** đã xử lý bằng migration platform `V006` rút `teacher.read` khỏi TEACHER (thu hẹp quyền); cấp lại có lọc theo lớp ở TASK-016. `RbacMatrixIT` khóa ma trận mới.
3. **Trung bình — worker cũ ghi đè kết quả worker mới sau khi job bị nhận lại:** đã sửa bằng rào chắn `lockIfStillOwned` (cùng `attempts`, đang RUNNING, khóa dòng đến hết transaction) cho cả `markSucceeded` và `markFailed`; test `shouldIgnoreResultFromStaleWorker`. Chưa làm heartbeat gia hạn khóa (nợ TASK-026 nếu DDL có thể lâu hơn 10 phút).
4. **Trung bình — guard SQL bằng regex có thể bị vượt:** xem mục 1; guard chỉ là lớp lint bổ trợ.
5. **Thấp — chưa có test `REQUIRES_NEW`:** bổ sung test (xem `TenantTransactionIT`).

## ADR-020 — Mỗi cổng một tên miền con (2026-12-06, Product Owner quyết định)
- **Bối cảnh:** ADR-018/AGENTS.md §2 đề xuất một địa chỉ cho ba cổng, tách theo đường dẫn, và chỉ dùng tên miền riêng khi tách deployment. PO chọn hướng tên miền con riêng ngay từ đầu.
- **Quyết định:** `admin.<miền>` = Admin Portal (`/platform`), `center.<miền>` = Management Portal (`/manage`), `parent.<miền>` = Learning Portal (`/learning`). Vẫn là MỘT ứng dụng Next.js và MỘT backend; `src/proxy.ts` định tuyến theo host (cổng nào chỉ vào đường dẫn của cổng đó, `/` chuyển về trang chính của cổng). Dev local: `admin.localhost:3000`, `center.localhost:3000`, `parent.localhost:3000` (Chrome tự trỏ `*.localhost` về máy). Host trung tính (`localhost`, tên miền gốc) không bị ràng buộc, dùng khi demo.
- **Hệ quả:** (1) Cookie phiên là host-only nên mỗi cổng có phiên đăng nhập riêng, một XSS/phiên ở cổng này không tự dùng được ở cổng khác; (2) trang đăng nhập ở mỗi cổng chỉ nhận đúng loại tài khoản (phụ huynh đăng nhập ở `center.` bị từ chối, và phiên vừa tạo bị thu hồi); (3) vẫn cùng origin qua reverse proxy nên không cần CORS; (4) backend không đổi, quyền vẫn do Spring Security quyết định, tên miền chỉ là UX; (5) production cần chứng chỉ cho ba tên miền con (hoặc wildcard) và reverse proxy chuyển đúng `Host`/`X-Forwarded-Host`.
- **Chưa quyết (OPEN_QUESTIONS Q14):** mỗi tenant một tên miền con riêng (`thaynam.<miền>`) cho Management/Learning. ADR này không đổi nội dung đó; nếu chọn sau, `center.`/`parent.` sẽ trở thành cổng chung hoặc được thay bằng `<tenant>.`.
- **Cần sửa AGENTS.md (chờ PO duyệt):** §2 câu "MVP dùng một ứng dụng Next.js với ba route group (ADR-018)" thêm "tách theo tên miền con (ADR-020)", và dòng "Tên miền minh họa… (nháp cũ…)".
- Trạng thái: Approved (PO, 2026-12-06).

## ADR-021 — Xác thực hai lớp TOTP cho tài khoản, bắt buộc với quản trị platform (TASK-026, 2026-12-07)

- Trạng thái: **Approved** theo ủy quyền của PO ("quyết định tối ưu nhất", 2026-12-07); PO có thể đổi. Cụ thể hóa AGENTS.md §8 (MFA cho platform admin trước production) và §11.
- **Quyết định:** TOTP chuẩn RFC 6238 (SHA-1, 6 số, bước 30 giây, lệch ±1 bước) — tương thích mọi ứng dụng xác thực phổ biến. Không dùng SMS/Zalo OTP (tốn phí nhà cung cấp, chưa có hợp đồng, dễ bị SIM-swap). Không thêm dependency: HMAC dùng `javax.crypto` có sẵn, kiểm bằng test vector RFC 6238. Mọi tài khoản có thể bật; **quản trị platform bắt buộc** khi cấu hình `classos.security.require-platform-mfa=true` (mặc định tắt cho dev; phải bật ở production). Học sinh/phụ huynh chưa bắt buộc.
- **Lưu trữ:** bí mật TOTP phải đọc lại được nên không băm được → mã hóa AES-256-GCM (IV ngẫu nhiên, AAD = userId nên chép bản mã sang người khác không giải được), khóa ở cấu hình máy chủ `classos.security.mfa-secret-key`, không nằm trong DB. Mã khôi phục (8 mã, 50 bit entropy mỗi mã, dùng một lần) chỉ lưu SHA-256. Thiếu khóa mà bật `require-platform-mfa` thì ứng dụng không khởi động (không để quản trị tự khóa mình).
- **Luồng:** enroll (bí mật chưa có hiệu lực) → confirm bằng một mã hợp lệ (mới bật, trả mã khôi phục một lần) → đăng nhập sau đó phải kèm `mfaCode`. Mã TOTP dùng một lần (`last_used_step` tăng đơn điệu, chặn replay). Mã MFA sai tính vào cùng bộ đếm khóa tạm với mật khẩu (6 chữ số dễ dò hơn mật khẩu). Tắt MFA cần mật khẩu **và** mã hợp lệ, thu hồi các phiên khác; có audit `user.mfa_enabled/mfa_disabled`.
- **Cưỡng chế:** `PlatformPermissionAuthorizationManager` kiểm sau quyền: có quyền platform nhưng chưa bật MFA → 403 `MFA_ENROLLMENT_REQUIRED`; không có quyền → vẫn `ACCESS_DENIED` (không lộ thông tin). Phiên của tài khoản đã bật MFA luôn đã qua mã thứ hai vì login bắt buộc mã.
- **Đánh đổi / giới hạn còn lại:** (1) mất cả điện thoại lẫn mã khôi phục = phải do người có quyền DB gỡ MFA (chưa có quy trình hỗ trợ khôi phục tài khoản; ghi vào OPS_RUNBOOK khi có staging); (2) MFA chỉ bảo vệ lúc đăng nhập — phiên đã cấp trước khi bật MFA vẫn sống đến khi hết hạn/đổi mật khẩu; (3) chưa có "tin cậy thiết bị 30 ngày"; (4) khóa mã hóa chưa có quy trình xoay vòng (xoay khóa = bắt người dùng đăng ký lại MFA); (5) rate limit theo IP cho `/auth/login` vẫn chưa làm (chỉ khóa theo tài khoản).

## ADR-022 — Phạm vi dữ liệu tính theo quyền đang kiểm (2026-12-08)

- Điều chỉnh ADR-010/ADR-014. Trạng thái: Product Owner chọn làm phần phân quyền của Admin Portal trước (đợt 1, PLATFORM_ADMIN.md §8).
- **Lỗi đã chứng minh bằng test:** người vừa TEACHER vừa ACCOUNTANT đọc và ghi được điểm danh của lớp không được giao, vì phạm vi toàn tổ chức của ACCOUNTANT được gộp với quyền `attendance.write` của TEACHER.
- **Quyết định:** `dataScopes` của một request chỉ lấy từ các role cấp đúng quyền mà endpoint yêu cầu. Người một role không đổi gì.
- **Giới hạn:** service kiểm thêm quyền thứ hai (`access.has(...)`) vẫn dùng phạm vi của quyền endpoint; hiện chỉ có nhập học viên (OWNER/MANAGER, đều toàn tổ chức).

## ADR-023 — Sao lưu theo yêu cầu từ Admin Portal (2026-12-08)

- Trạng thái: Product Owner chọn "có nút sao lưu trên web" (trợ lý đã đề xuất chỉ xem trạng thái).
- **Quyết định:** API chỉ ghi yêu cầu vào `platform.backup_runs`; worker (tiến trình duy nhất giữ credential `classos_migration`) chạy `pg_dump`. Web không tải tệp, không khôi phục, không thấy đường dẫn.
- **Lý do:** tệp chứa toàn bộ dữ liệu cá nhân của mọi trung tâm; một tài khoản quản trị bị chiếm không được kéo theo mất cả dữ liệu.
- **Đánh đổi:** worker làm thêm việc; thiếu retention, mã hóa, bản sao ngoài máy; chỉ `backup.ps1` + `restore-check.ps1` mới chứng minh khôi phục được.

## ADR-024 — Theo dõi lỗi nội bộ và Developer Console (2026-12-08)

- Trạng thái: Product Owner yêu cầu Developer Console và truy vết lỗi; cách làm dưới đây do trợ lý chọn trong phạm vi đó.
- **Quyết định:** mọi dòng log mức ERROR của API và worker, cùng lỗi giao diện gửi về `/api/v1/client-errors`, được gom nhóm vào `platform.error_events` / `error_occurrences`. Chỉ quyền `platform.diagnostics.manage` xem được. Không thêm dịch vụ hay dependency ngoài.
- **Lý do:** một máy, chưa có hạ tầng giám sát; dữ liệu lỗi có thể chứa thông tin cá nhân nên không gửi ra bên thứ ba.
- **Đánh đổi:** database lỗi thì không ghi được (vẫn còn log tệp); ghi bất đồng bộ, hàng đợi đầy thì bỏ; che dữ liệu nhạy cảm theo mẫu, không bảo đảm tuyệt đối; stack trace giao diện bản build đã bị nén; số liệu request nằm trong bộ nhớ, mất khi khởi động lại; không cảnh báo chủ động.

## ADR-025 — Quản lý tài khoản, chủ trung tâm và quản trị từ web (2026-12-08)

- Trạng thái: Product Owner chọn gói "Quản lý người dùng". Thay đổi một phần ADR-015 (trước đây quản trị platform chỉ được cấp bằng lệnh).
- **Quyết định:** quản trị tạo được tài khoản, thêm/gỡ chủ trung tâm và thêm/gỡ quản trị. Bốn việc cấp hoặc gỡ quyền phải nhập lại mật khẩu (và mã hai lớp nếu đã bật); sai được tính vào giới hạn thử. Tài khoản đang thuộc trung tâm không làm quản trị; tài khoản quản trị không làm chủ trung tâm; không tự gỡ mình; trung tâm luôn còn ít nhất một chủ, hệ thống luôn còn một quản trị. Mật khẩu chỉ do người dùng tự đặt qua link một lần. Mọi việc ghi audit.
- **Rủi ro chấp nhận cần Product Owner biết:** một quản trị (hoặc người chiếm được phiên **và** mật khẩu) thêm được một tài khoản do mình giữ làm chủ trung tâm rồi đọc dữ liệu học viên. Điều này nới nguyên tắc "platform admin không mặc định đọc hồ sơ học viên" (AGENTS §5.1). Hiện chỉ có audit để phát hiện; chưa báo cho chủ cũ. Khi có email/SMS nên gửi thông báo cho chủ trung tâm, và bật bắt buộc MFA cho quản trị ở production.

## ADR-026 — Quản trị platform xem mức dùng của trung tâm bằng con số tổng (2026-12-08)

- Trạng thái: Product Owner duyệt "đợt 1", gồm mức dùng (số học viên so với hạn mức).
- **Quyết định:** giao diện `tenancy.TenantUsage` chỉ trả số học viên đang hoạt động; `management` hiện thực trong transaction của đúng tenant, vùng `platform` không có mapper tenant nào. Lần đăng nhập gần nhất và số thành viên lấy từ schema `platform`.
- **Lý do:** cần biết trung tâm nào sắp chạm hạn mức hoặc bỏ không mà vẫn giữ AGENTS §5.1: quản trị không đọc hồ sơ học viên.
- **Đánh đổi:** đây là lần đầu một yêu cầu của platform mở transaction tenant. Thêm chỉ số mới phải giữ nguyên tắc chỉ trả số tổng. "Đăng nhập gần nhất" tính theo người, không phân biệt họ vào trung tâm nào.

**Bổ sung (2026-12-08, PO duyệt):** `TenantUsage` trả thêm bốn số đếm cho màn Sức khỏe khách hàng (học viên, lớp, buổi đã điểm danh, hóa đơn phát hành); vẫn không có mapper tenant nào trong vùng `platform`. Admin cũng thêm được nhân sự cho trung tâm (không chỉ chủ), cùng điều kiện và rủi ro như ADR-025; admin không đăng nhập thay người của trung tâm.

## ADR-027 — Danh mục gói, thông báo và xuất dữ liệu trên Admin Portal (2026-12-08)

- Trạng thái: Product Owner duyệt "đợt 2"; các chi tiết dưới đây do trợ lý chọn trong phạm vi đó.
- **Quyết định:** gói không bao giờ bị xóa, chỉ ngừng bán, và ngừng bán không đụng thuê bao đang có. Giảm giá là phần trăm lúc ghi thu, lưu giá niêm yết vào khoản thu, không có mã khuyến mãi. Thông báo chỉ hiện trong ứng dụng, quyền soạn dùng chung `platform.support.manage`, không sửa nội dung đã đăng. Phiếu thu dùng mã suy từ mã khoản thu.
- **Lý do:** đủ cho giai đoạn một người vận hành, không thêm hạ tầng gửi thư hay bảng khuyến mãi.
- **Đánh đổi:** role platform nay thêm được gói và đổi tên gói (trước chỉ sửa giá, hạn mức). Mã phiếu không liên tục nên không dùng làm chứng từ kế toán. Ai cũng có thể tắt thông báo trên máy mình, không biết được trung tâm đã đọc chưa.

## ADR-028 — Hai bảng phân quyền tích chọn (2026-12-08)

- Trạng thái: Product Owner duyệt "ok duyệt, làm hai bảng phân quyền đi". Thay phần "vai chỉ đổi bằng migration" của ADR-010 đối với vai tự thêm và quyền mặc định của Quản lý, Giáo viên, Kế toán.
- **Quyết định:** hai bảng độc lập. (1) Nhân viên ClassOS: người Toàn quyền tạo vai và tích quyền `platform.*`; mọi thay đổi phải nhập lại mật khẩu. (2) Trung tâm: chủ trung tâm đổi quyền của Quản lý, Giáo viên, Kế toán và thêm vai riêng, chỉ trong trung tâm mình. Toàn quyền và Chủ không sửa được.
- **Cách lưu:** `role_permissions` giữ nguyên là mặc định, runtime chỉ đọc. Trung tâm chỉ lưu phần khác mặc định (`tenant_role_changes`), nên quyền mới thêm sau này vẫn đến được các trung tâm đã tùy chỉnh. Quyền hiệu lực đọc qua view `membership_grants` và `user_platform_grants`.
- **Giới hạn (kiểm ở service và ràng buộc DB):** `membership.manage`, `settings.manage`, `data.export`, `parent.read`, `platform.access.manage` không tích được; vai "chỉ lớp được giao" chỉ nhận quyền mà API đã lọc theo lớp, nên không có quyền tiền và không xem danh bạ giáo viên; tích quyền ghi tự kèm quyền xem.
- **Quyền chi tiết hơn:** `platform.billing.manage` tách thành xem, ghi thu, hủy; thêm quyền riêng cho thuê bao, chủ trung tâm, khôi phục tài khoản, thông báo, tình trạng hệ thống, sao lưu; `guardian.read` tách khỏi `guardian.manage`.
- **Đánh đổi:** quyền của một người không còn đọc được chỉ từ migration, phải xem DB; `RbacMatrixIT` chỉ khóa phần mặc định, giới hạn do `PermissionTablesIT` giữ. Thêm quyền vào vai "lớp được giao" phải kèm test phạm vi.

## ADR-029 — Trung tâm cấp lại mật khẩu cho thành viên (2026-12-09)

- Trạng thái: Product Owner duyệt "cấp lại mật khẩu"; các giới hạn dưới đây do trợ lý chọn trong phạm vi đó.
- **Quyết định:** dùng lại link một lần (24 giờ) sẵn có. Nhân sự: quyền `membership.manage`. Phụ huynh: quyền `guardian.manage`. Cả hai nhập lại mật khẩu.
- **Giới hạn:** không cấp cho chính mình, chủ sở hữu, nhân viên ClassOS, tài khoản còn là thành viên trung tâm khác; qua đường phụ huynh thì tài khoản không được kiêm vai nhân sự. `password_links` lưu `tenant_id` và `audience` (platform `V028`), điều kiện được kiểm cả lúc cấp lẫn lúc dùng bằng cùng một đoạn SQL.
- **Lý do:** quên mật khẩu là việc hằng ngày; chưa có email/SMS để người dùng tự lấy lại.
- **Đánh đổi:** trung tâm đăng nhập thay được thành viên của mình (xem SECURITY.md). Tài khoản dùng chung nhiều trung tâm vẫn phải nhờ ClassOS.
