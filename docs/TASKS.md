# ClassOS — Tasks

Nguồn: AGENTS.md §12. Trạng thái: TODO / IN PROGRESS / DONE. Chỉ ghi DONE khi acceptance criteria đạt và đã duyệt.

| ID | Task | Trạng thái | Phụ thuộc | Ghi chú |
|---|---|---|---|---|
| TASK-001 | Phân tích yêu cầu và pilot persona | DONE | — | PO duyệt phạm vi MVP 2026-12-03 (PRODUCT.md §6). Q2–Q6, Q10, Q11 vẫn mở, chặn TASK-019/020/024 |
| TASK-002 | Chốt ADR và mô hình DB logic | DONE | 001 | Công nghệ (ADR-001) và đặt tên (ADR-002) đã duyệt; còn tenant boundary, auth, permissions, ERD logic |
| TASK-003 | Khởi tạo repository và tài liệu | DONE | 002 | git init (nhánh main, chưa commit); CLAUDE.md, .gitignore, .env.example, README.md |
| TASK-004 | Bootstrap Java Spring Boot | DONE | 003 | Spring Boot 4.1.3, Java 21, Maven Wrapper (Maven 3.10.2); `mvnw verify` xanh, 2 test. Chưa khóa MyBatis/MapStruct/Flyway/Testcontainers (làm ở TASK-005/006) |
| TASK-005 | PostgreSQL local và Flyway platform | DONE | 004 | PostgreSQL 18.7 qua compose, 3 role, V001 `platform.tenants`, 11 test IT xanh (2026-12-03) |
| TASK-006 | MyBatis + MapStruct + error handling | DONE | 005 | MyBatis starter 4.1.0, MapStruct 1.6.3, Problem Details + traceId; 11 unit + 24 IT xanh (2026-12-03). Chưa có endpoint tenant (chờ TASK-007) |
| TASK-007 | Authentication | DONE | 006 | ADR-013: login/logout/me/csrf, phiên trong DB, CSRF, khóa tạm; 41 unit + 64 IT xanh (2026-12-03). Chưa có role/permission (TASK-008) |
| TASK-008 | Membership và RBAC | DONE | 007 | ADR-014: memberships, roles/permissions trong DB, @RequireTenantPermission, 404 cho người ngoài, OWNER cuối cùng; 41 unit + 101 IT xanh (2026-12-03). Chưa lọc dữ liệu theo lớp/con (TASK-014+) |
| TASK-009 | Tenant registry và Admin API | DONE | 008 | ADR-015: V004 (tenants.name + audit_events chỉ thêm), Admin API `/api/v1/platform/tenants` (tạo, danh sách, chi tiết, suspend/reactivate/archive), audit cùng transaction, cờ quản trị platform ở `create-user`; 71 unit + 132 IT xanh (2026-12-03). Tenant tạo xong ở PROVISIONING; tạo schema thật là TASK-010 |
| TASK-010 | Tenant provisioning | DONE | 009 | ADR-016: V005 provision_jobs, worker riêng (profile provision-worker) tạo schema tn…, Flyway tenant V001 (branches + chi nhánh mặc định), kiểm tra rồi mới ACTIVE, retry-provision, không tự thử lại; DB-001/DB-002 qua test PostgreSQL thật (2026-12-03) |
| TASK-011 | Tenant context và transaction | DONE | 010 | |
| TASK-011B | Ba vùng và bốn module nền | DONE | 011 | ADR-018: platform/management/learning, module nền common/tenancy/audit/identity/security, phá 6 vòng phụ thuộc, ArchUnit; chỉ di chuyển, không đổi hành vi/API/DB |
| TASK-012 | Tenant isolation gate | DONE | 011 | ADR-019: ma trận đối kháng (TenantRoleAdversarialIT, TenantMapperSqlGuardTest, ArchUnit XML-only, TenantRequiresNewIT), review độc lập Codex (5 phát hiện, đã xử lý), công cụ migrate mọi tenant, rủi ro schema-không-là-ranh-giới-cứng được đo và ghi nhận. SEC-005 chờ TASK-016/018/024 |
| TASK-013 | Next.js shell | IN PROGRESS (Codex, worktree D:assOS-fe) | 007 | |
| TASK-014 | Branch & Teacher | DONE | 012 | Tenant V002 teachers, API /branches (đổi tên, khóa lạc quan) và /teachers (CRUD, lưu trữ/khôi phục, phân trang); TEACHER chưa có teacher.read (platform V006) cho tới khi có phân công lớp |
| TASK-015 | Student & Guardian | DONE | 014 | Tenant V003 (students, guardians, student_guardians), API học viên/người giám hộ/liên kết giám hộ (nhiều người, một người chính, thu hồi giữ lịch sử); phạm vi dữ liệu fail-closed cho TEACHER tới TASK-016; 10 IT. Chưa có import CSV, UI (Codex), audit tenant (TASK-018) |
| TASK-016 | Classroom & Enrollment | DONE | 015 | Tenant V004 (classes, class_teachers, enrollments); vòng đời lớp có bảng chuyển trạng thái, phân công/gỡ/phân công lại giáo viên, ghi danh theo hiệu lực, chặn trùng bằng unique index một phần (BR-003, kể cả đồng thời), tái ghi danh sau khi kết thúc; 9 IT (ClassEnrollmentApiIT). TEACHER vẫn fail-closed tới TASK-016A. Chưa có chuyển lớp, danh sách chờ |
| TASK-016A | Nhân sự (members) API, liên kết giáo viên, phạm vi dữ liệu TEACHER | DONE | 016 | `/members` (thêm tài khoản có sẵn, đổi role, thu hồi, gắn/gỡ hồ sơ giáo viên; không bỏ được OWNER cuối), TEACHER thấy đúng lớp/học viên/ghi danh được phân công (fail-closed khi chưa gắn hồ sơ); 8 IT (StaffAndTeacherScopeApiIT). Chưa có lời mời tài khoản mới (xem OPEN_QUESTIONS) |
| TASK-017 | Schedule | DONE | 016 | Tenant V005 `class_sessions`; tạo buổi, sinh lặp tuần (idempotent), đổi lịch có khóa lạc quan, hủy; chống chồng giờ bằng khóa dòng lớp + unique một phần; lịch nhiều lớp theo khoảng ngày; TEACHER thấy đúng lớp được phân công; 11 IT (ClassSessionApiIT). Chưa có học bù, nghỉ lễ hàng loạt, lịch lặp phức tạp |
| TASK-018 | Attendance | DONE | 017 | Tenant V006 (`attendance`, `audit_events` append-only, cột chốt buổi), platform V007 (`attendance.adjust`); điểm danh hàng loạt theo ghi danh còn hiệu lực, chốt buổi, điều chỉnh sau chốt có lý do + audit; khóa dòng buổi để điểm danh/chốt/điều chỉnh xếp hàng; giáo viên chỉ lớp mình; 12 IT (AttendanceApiIT). SEC-005 phía giáo viên đạt; phía phụ huynh chờ TASK-024. Chưa có UI (Codex), ảnh hưởng hóa đơn khi điều chỉnh (TASK-020/021) |
| TASK-019 | Fee policy | DONE | 016 | Tenant V007 (`fee_policies` bất biến loại/giá bằng trigger, `enrollment_fee_policies` theo hiệu lực, một dòng mở mỗi ghi danh); tiền NUMERIC(14,0) VND, JSON là chuỗi; gán/đổi chính sách đóng dòng cũ, khóa dòng ghi danh khi đồng thời, audit; `FeeAmount` (28 test) + 10 IT (FeePolicyApiIT). Giới hạn: PostgreSQL làm tròn số lẻ ở NUMERIC(14,0) nên chặn số lẻ chỉ ở lớp ứng dụng. Chưa có giảm giá/prorate/khóa học trọn gói |
| TASK-020 | Invoice calculation | DONE | 018, 019 | Tenant V008 (`invoices`, `invoice_items`: một hóa đơn sống mỗi học viên/kỳ bằng chỉ mục duy nhất, dòng snapshot, số học dòng kiểm ở DB); `InvoiceCalculator` hàm thuần (12 test) tính từ buổi COMPLETED + chính sách hiệu lực theo ngày buổi; tạo nháp idempotent (201/200) khóa dòng học viên, tạo hàng loạt theo kỳ/lớp, hủy nháp có lý do, cảnh báo (buổi chưa chốt, ghi danh chưa có chính sách); audit; 14 IT (InvoiceApiIT, FIN-001/002). Chưa phát hành/đánh số/điều chỉnh (TASK-021) |
| TASK-021 | Invoice finalization | TODO | 020 | |
| TASK-022 | Payment & Allocation | TODO | 021 | |
| TASK-023 | Reports & Export | TODO | 022 | |
| TASK-024 | Parent Portal | TODO | 022, Q11 | Lời mời từ giáo viên |
| TASK-025 | Platform Admin UI & Subscription | TODO | 012, 013 | |
| TASK-026 | Operational hardening | TODO | 023 | |
| TASK-027 | End-to-end & Pilot | TODO | 024, 025, 026 | |
