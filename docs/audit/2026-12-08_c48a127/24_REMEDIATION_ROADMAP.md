# 24 — Remediation Roadmap

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

Không kèm cam kết thời gian. **Chưa thực hiện bất kỳ task nào**; mỗi task cần PO duyệt trước khi sửa mã (AGENTS.md §0).

Thứ tự đề xuất: AUD-004 trước tiên (bảo toàn mã nguồn), rồi Wave 0. Test của từng lỗi viết cùng lúc sửa, không đợi Wave 1. Việc rà pháp lý (AUD-012) nên bắt đầu sớm vì phụ thuộc người ngoài.

## Wave 0 — Stabilization

### RM-001 · AUD-001 · P0 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Chốt buổi lưu đúng những gì đang hiển thị (hoặc chặn chốt khi còn thay đổi chưa lưu); quét thẻ không ghi đè lựa chọn đang sửa. |
| Files | frontend/src/features/management/attendance/attendance-screen.tsx:71-75 |
| Dependencies | Không |
| Approach | complete() gọi save trước rồi mới complete (hoặc để API complete nhận marks trong cùng transaction); đánh dấu dirty, merge kết quả check-in vào items thay vì load() toàn bộ; cảnh báo khi rời trang còn thay đổi. |
| Risk | Thấp |
| Acceptance criteria | Chốt sau khi đổi trạng thái cho ra đúng trạng thái đang hiển thị; quét thẻ không đổi lựa chọn của học viên khác; có test. |
| Test plan | Component test mới cho hai kịch bản; chạy lại kịch bản Playwright. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-001 |

### RM-002 · AUD-002 · P0 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Khoảng hiệu lực của cùng học viên + lớp không được giao nhau (BR-003: không tạo trùng; quy tắc tái ghi danh cần PO xác nhận). |
| Files | backend/src/main/java/com/classos/management/enrollment/EnrollmentService.java:54-65; backend/src/main/resources/db/migration/tenant/V004__classes_and_enrollments.sql:61; backend/src/main/resources/mapper/tenant/InvoiceMapper.xml:141 |
| Dependencies | PO xác nhận quy tắc tái ghi danh; rà dữ liệu trước migration |
| Approach | Kiểm tra giao khoảng trong enroll() (khóa dòng học viên/lớp) và thêm exclusion constraint daterange bằng migration mới sau khi rà dữ liệu hiện có. |
| Risk | Trung bình (migration trên dữ liệu đã chồng sẽ lỗi) |
| Acceptance criteria | Không thể tạo hai ghi danh giao khoảng cho cùng học viên/lớp; hóa đơn không có dòng lặp. |
| Test plan | IT: ghi danh chồng trả 409; hai yêu cầu đồng thời. |
| Rollback | Revert mã; migration không sửa file đã apply, viết migration đảo ngược và backup trước |
| Outcome | Đóng AUD-002 |

### RM-004 · AUD-004 · P0 · XS

| Mục | Nội dung |
| --- | --- |
| Objective | Có remote riêng tư, main phản ánh bản đã duyệt, thay đổi đã commit. |
| Files | (repository) |
| Dependencies | PO duyệt commit/push |
| Approach | PO duyệt: commit, tạo remote private, push, merge về main. |
| Risk | Thấp |
| Acceptance criteria | Clone từ remote build được; main không tụt. |
| Test plan | git remote -v; clone sang thư mục khác và build. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-004 |

### RM-003 · AUD-003 · P1 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Lưu trữ học viên hoặc kết thúc lớp phải đóng ghi danh (hoặc chặn và yêu cầu xử lý). Quy tắc tính phí phần đã học trước ngày ngừng giữ nguyên. |
| Files | backend/src/main/resources/mapper/tenant/InvoiceMapper.xml:132-170; backend/src/main/java/com/classos/management/student/StudentService.java:103-120 |
| Dependencies | PO chọn một trong hai cách |
| Approach | Khi archive/COMPLETED: đóng ghi danh với effective_to trong cùng transaction (hỏi người dùng xác nhận ngày). |
| Risk | Trung bình |
| Acceptance criteria | Sau khi lưu trữ/kết thúc, kỳ sau ngày ngừng không sinh khoản phí mới. |
| Test plan | IT cho archive và COMPLETED. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-003 |

### RM-005 · AUD-005 · P1 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Hiện phần được phép, ẩn phần không được phép. |
| Files | frontend/src/features/management/classes/class-detail.tsx:60; frontend/src/features/management/students/student-detail.tsx:140 |
| Dependencies | Không |
| Approach | Gọi có điều kiện theo membership.permissions; ẩn panel/nút tương ứng. |
| Risk | Thấp |
| Acceptance criteria | Mỗi vai trò mở được trang trong phạm vi và không thấy nút không dùng được. |
| Test plan | Component test cho TEACHER/ACCOUNTANT; smoke bằng tài khoản thật từng vai trò. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-005 |

### RM-008 · AUD-008 · P1 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Tìm theo tên; thu được nợ của mọi học viên có công nợ. |
| Files | frontend/src/features/management/finance/payments.tsx:22 |
| Dependencies | Không |
| Approach | Ô tìm kiếm server-side, bỏ lọc ACTIVE cho thu nợ; nút 'Thu tiền' ngay trên chi tiết hóa đơn. |
| Risk | Thấp |
| Acceptance criteria | Mọi học viên còn nợ đều chọn được. |
| Test plan | Test với >100 học viên. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-008 |

### RM-014 · AUD-014 · P1 · XS

| Mục | Nội dung |
| --- | --- |
| Objective | Ưu tiên detail tiếng Việt của server; câu chung chỉ khi không có. |
| Files | frontend/src/lib/api-error.ts:37,47,58 |
| Dependencies | Không |
| Approach | Với VALIDATION_FAILED, RESOURCE_CONFLICT dùng detail trước. |
| Risk | Thấp |
| Acceptance criteria | Thông điệp trùng giờ/trùng ghi danh hiển thị đúng. |
| Test plan | Unit test api-error. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-014 |

## Wave 1 — Foundation

### RM-013 · AUD-013 · P1 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Component test cho luồng lõi + E2E điểm danh → hóa đơn → thu tiền trên backend thật. |
| Files | frontend/src (25 tệp test); backend/pom.xml (không JaCoCo) |
| Dependencies | Duyệt dependency |
| Approach | Thêm test trước khi sửa AUD-001/005; thêm Playwright E2E (dependency mới cần duyệt); bật coverage. |
| Risk | Thấp |
| Acceptance criteria | Luồng A/B/C có E2E; mỗi lỗi sửa có test. |
| Test plan | Chạy trong CI. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-013 |

### RM-027 · AUD-027 · P2 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Một nguồn trạng thái đúng. |
| Files | README.md; docs/PROGRESS.md:3-4; docs/TEST_PLAN.md; docs/SECURITY.md; docs/OPS_RUNBOOK.md §5 |
| Dependencies | — |
| Approach | Cập nhật. |
| Risk | Thấp |
| Acceptance criteria | Không còn câu mâu thuẫn với mã. |
| Test plan | Rà lại. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-027 |

## Wave 2 — Feature completion

### RM-006 · AUD-006 · P1 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Tạo, sửa, liên kết người giám hộ ngay tại hồ sơ học viên. |
| Files | frontend/src/services/student-service.ts; frontend/src/features/management/students/student-detail.tsx |
| Dependencies | Không |
| Approach | Form 'Thêm người giám hộ mới' + sửa trong GuardianCard. |
| Risk | Thấp |
| Acceptance criteria | OWNER/MANAGER tạo và sửa người giám hộ không cần CSV. |
| Test plan | Component test + smoke thật. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-006 |

### RM-017 · AUD-017 · P1 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Tối thiểu: sao chép/chia sẻ tin nhắn kèm số tiền và link cổng. |
| Files | docs/PRODUCT.md §1, §5C; AGENTS.md §5.4 |
| Dependencies | PO |
| Approach | Nút 'Sao chép tin nhắn học phí' (không cần nhà cung cấp). |
| Risk | Thấp |
| Acceptance criteria | Từ hóa đơn phát hành tạo được nội dung gửi phụ huynh. |
| Test plan | Smoke. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-017 |

### RM-018 · AUD-018 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Phân trang và hiển thị tổng thật. |
| Files | frontend/src/services/finance-service.ts:8-45; frontend/src/services/class-service.ts:41,59-68,98 |
| Dependencies | Không |
| Approach | Thành phần phân trang dùng chung. |
| Risk | Thấp |
| Acceptance criteria | Truy cập được mọi bản ghi. |
| Test plan | Test với >100 bản ghi. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-018 |

### RM-019 · AUD-019 · P2 · L

| Mục | Nội dung |
| --- | --- |
| Objective | Ưu tiên sinh lịch lặp, kết thúc lớp, chi tiết/in phiếu thu. |
| Files | frontend/src/services/*.ts |
| Dependencies | PO |
| Approach | Bổ sung theo thứ tự ưu tiên của PO. |
| Risk | Thấp |
| Acceptance criteria | Mỗi chức năng hoặc có UI hoặc được ghi hoãn. |
| Test plan | Smoke từng chức năng. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-019 |

### RM-020 · AUD-020 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Cảnh báo hóa đơn lệch và gợi ý điều chỉnh. |
| Files | backend/src/main/java/com/classos/management/attendance/AttendanceService.java; frontend/src/features/management/finance/invoice-detail.tsx |
| Dependencies | Không |
| Approach | Hiển thị recalculation difference ở hóa đơn đã phát hành; trả cảnh báo khi adjust. |
| Risk | Thấp |
| Acceptance criteria | Người lập hóa đơn thấy chênh lệch sau điều chỉnh. |
| Test plan | IT + component test. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-020 |

### RM-021 · AUD-021 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Cảnh báo khoản một lần chưa từng lập hóa đơn. |
| Files | backend/src/main/java/com/classos/management/invoice/InvoiceCalculator.java:26,98-111 |
| Dependencies | PO |
| Approach | Cảnh báo/tính bù nếu chưa có dòng nào cho ghi danh+chính sách. |
| Risk | Trung bình (tránh tính hai lần) |
| Acceptance criteria | Khoản một lần được lập đúng một lần dù bỏ kỳ. |
| Test plan | IT. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-021 |

### RM-024 · AUD-024 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Thêm role GUARDIAN vào membership sẵn có (BR-002). |
| Files | backend/src/main/java/com/classos/identity/membership/MembershipService.java:72-76; GuardianAccountService.java:74 |
| Dependencies | Không |
| Approach | Cộng/trừ role thay vì tạo/thu hồi cả membership. |
| Risk | Trung bình |
| Acceptance criteria | Một tài khoản giữ TEACHER và GUARDIAN; thu hồi một vai không mất vai kia. |
| Test plan | IT. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-024 |

### RM-025 · AUD-025 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Platform admin tạo/mời chủ ngay trên UI. |
| Files | backend/src/main/java/com/classos/identity/account/CreateUserRunner.java; TenantRegistrar.register() |
| Dependencies | AUD-007 |
| Approach | API tạo tài khoản chủ (mật khẩu tạm, bắt đổi). |
| Risk | Thấp |
| Acceptance criteria | Onboard một trung tâm không cần shell. |
| Test plan | IT + smoke. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-025 |

## Wave 3 — UX/UI

### RM-029 · AUD-029 · P2 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Lỗi tại chỗ; ẩn nút theo quyền. |
| Files | frontend/src/features/management/finance/invoice-detail.tsx:37; payments.tsx; class-detail.tsx |
| Dependencies | — |
| Approach | Tách lỗi tải và lỗi thao tác; hook usePermission. |
| Risk | Thấp |
| Acceptance criteria | Trang giữ nguyên khi thao tác lỗi. |
| Test plan | Component test. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-029 |

### RM-033 · AUD-033 · P3 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Dialog có date picker; quay lại đúng trang. |
| Files | class-detail.tsx; portal-guard.tsx:24; attendance/qr-scanner.ts |
| Dependencies | — |
| Approach | Dialog dùng chung; sửa CSS 320px. |
| Risk | Thấp |
| Acceptance criteria | Không tràn ở 320px; không còn window.prompt. |
| Test plan | Playwright viewport. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-033 |

## Wave 4 — Security hardening

### RM-007 · AUD-007 · P1 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Đổi mật khẩu ở mọi cổng; đặt lại có kiểm soát; vô hiệu hóa tài khoản kèm thu hồi phiên; MFA mất thiết bị có đường khôi phục. |
| Files | frontend/src/app/(learning)/learning/layout.tsx:12; backend/src/main/resources/db/migration/platform/V002__identity.sql:68 |
| Dependencies | Quyết định kênh gửi tin cho tự phục vụ |
| Approach | Đưa trang đổi mật khẩu vào /account; API đặt lại do OWNER/platform admin kèm bắt buộc đổi lần đầu; API disable user (migration cấp UPDATE cột status). |
| Risk | Trung bình |
| Acceptance criteria | Mọi vai trò đổi được mật khẩu; tài khoản bị vô hiệu hóa không đăng nhập được và mất phiên. |
| Test plan | IT + smoke. |
| Rollback | Revert mã; migration không sửa file đã apply, viết migration đảo ngược và backup trước |
| Outcome | Đóng AUD-007 |

### RM-012 · AUD-012 · P1 · L

| Mục | Nội dung |
| --- | --- |
| Objective | Chính sách được PO và người có chuyên môn pháp lý duyệt, có quy trình thực hiện. |
| Files | docs/PRIVACY.md §3; docs/OPEN_QUESTIONS.md Q12-Q13 |
| Dependencies | Tư vấn pháp lý |
| Approach | Rà pháp lý; định nghĩa retention; công cụ ẩn danh giữ chứng từ. |
| Risk | Trung bình |
| Acceptance criteria | Có văn bản được duyệt và quy trình chạy được. |
| Test plan | Thực hiện thử một yêu cầu trên dữ liệu giả. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-012 |

### RM-016 · AUD-016 · P1 · L

| Mục | Nội dung |
| --- | --- |
| Objective | Lời mời được chấp nhận; phản hồi không phân biệt có/không có tài khoản. |
| Files | backend/src/main/java/com/classos/management/staff/StaffService.java:54-61; backend/src/main/java/com/classos/management/guardian/GuardianAccountService.java:52-74 |
| Dependencies | Kênh gửi tin |
| Approach | Luồng lời mời token một lần; trước mắt che thông tin trong phản hồi và giới hạn tần suất. |
| Risk | Trung bình |
| Acceptance criteria | OWNER không suy ra được tài khoản có tồn tại. |
| Test plan | IT phản hồi đồng nhất. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-016 |

### RM-023 · AUD-023 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Audit hành động ảnh hưởng tiền, quyền, PII; có cách tra cứu. |
| Files | backend/src/main/java/com/classos/management/{enrollment,schedule,classroom,guardian,student}/*Service.java |
| Dependencies | Không |
| Approach | Thêm audit trong cùng transaction; ghi sự kiện đăng nhập; API đọc có phân quyền. |
| Risk | Thấp |
| Acceptance criteria | Mọi hành động trong danh sách duyệt có bản ghi. |
| Test plan | IT. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-023 |

### RM-026 · AUD-026 · P2 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Bộ header chuẩn. |
| Files | frontend/next.config.ts |
| Dependencies | — |
| Approach | headers() trong next.config hoặc ở reverse proxy. |
| Risk | CSP có thể chặn tài nguyên |
| Acceptance criteria | Header có trên mọi trang, không lỗi CSP. |
| Test plan | curl -I; kiểm tra console. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-026 |

### RM-036 · AUD-036 · P2 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Quét tự động trong CI. |
| Files | backend/pom.xml; frontend/pnpm-lock.yaml |
| Dependencies | AUD-004 |
| Approach | PO duyệt chạy pnpm audit / OWASP dependency-check; chặn kho thừa. |
| Risk | Thấp |
| Acceptance criteria | Không còn CVE High chưa xử lý/chấp nhận. |
| Test plan | Báo cáo quét. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-036 |

### RM-030 · AUD-030 · P3 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Thời hạn theo rủi ro vai trò; dọn định kỳ. |
| Files | backend/src/main/java/com/classos/identity/account/AuthProperties.java:17-18 |
| Dependencies | PO |
| Approach | Rút ngắn cho admin/kế toán, job dọn. |
| Risk | Người dùng phải đăng nhập lại |
| Acceptance criteria | Phiên hết hạn bị xóa. |
| Test plan | IT. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-030 |

### RM-031 · AUD-031 · P3 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Chặn danh sách phổ biến; khóa tăng dần theo cả IP. |
| Files | backend/src/main/java/com/classos/identity/account/PasswordPolicy.java:15-30 |
| Dependencies | — |
| Approach | Danh sách mật khẩu cấm cục bộ; MFA cho vai trò tài chính. |
| Risk | Thấp |
| Acceptance criteria | Mật khẩu phổ biến bị từ chối. |
| Test plan | Unit test. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-031 |

### RM-032 · AUD-032 · P3 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Scope theo từng permission, hoặc ghi nhận là chủ ý. |
| Files | backend/src/main/java/com/classos/identity/membership/AccessService.java:49-54 |
| Dependencies | PO |
| Approach | Tính scope theo role cấp permission. |
| Risk | Trung bình |
| Acceptance criteria | Hành vi khớp quyết định được ghi. |
| Test plan | RbacMatrixIT. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-032 |

## Wave 5 — Reliability & quality

### RM-009 · AUD-009 · P1 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Lịch tự động, mã hóa, off-host, diễn tập máy khác định kỳ. |
| Files | infra/ops/backup.ps1; infra/ops/restore-check.ps1; docs/OPS_RUNBOOK.md §3-4 |
| Dependencies | Chọn hạ tầng |
| Approach | Chốt RPO/RTO; job định kỳ + mã hóa + object storage; diễn tập khôi phục máy sạch. |
| Risk | Thấp |
| Acceptance criteria | Khôi phục thành công trong RTO từ bản sao ngoài máy. |
| Test plan | Biên bản khôi phục trên máy khác. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-009 |

### RM-011 · AUD-011 · P1 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Log có cấu trúc kèm traceId/tenantId, metrics lỗi/độ trễ, uptime và cảnh báo backup/đĩa/job kẹt. |
| Files | backend/src/main/resources/application.yml; backend/src/main/java/com/classos/platform/provisioning/ProvisionWorkerRunner.java |
| Dependencies | AUD-010 |
| Approach | Actuator prometheus nội bộ, log JSON với MDC tenantId/userId, uptime check, cảnh báo job kẹt. |
| Risk | Thấp (chú ý không log PII) |
| Acceptance criteria | Cảnh báo đến người trực trước khi khách báo. |
| Test plan | Diễn tập: tắt worker/DB, cảnh báo phát. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-011 |

### RM-022 · AUD-022 · P2 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Migrate cả SUSPENDED; ghi version; chặn tenant lệch. |
| Files | backend/src/main/java/com/classos/platform/provisioning/TenantMigrationService.java:41-55 |
| Dependencies | Migration platform mới |
| Approach | Bao gồm SUSPENDED/FAILED-migration, bảng trạng thái migration, kiểm tra khi reactivate. |
| Risk | Trung bình |
| Acceptance criteria | Không tenant nào phục vụ với schema chưa đạt version yêu cầu. |
| Test plan | IT. |
| Rollback | Revert mã; migration không sửa file đã apply, viết migration đảo ngược và backup trước |
| Outcome | Đóng AUD-022 |

### RM-035 · AUD-035 · P3 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Được kiểm bằng test đồng thời. |
| Files | StudentService.requireCapacity; AttendanceService; InvoiceService |
| Dependencies | — |
| Approach | Viết test đồng thời trước khi quyết định. |
| Risk | Thấp |
| Acceptance criteria | Có kết luận bằng test. |
| Test plan | IT đồng thời. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-035 |

## Wave 6 — Production infrastructure

### RM-010 · AUD-010 · P1 · L

| Mục | Nội dung |
| --- | --- |
| Objective | Staging dựng lại được, pipeline build/test, triển khai và rollback có tài liệu. |
| Files | (không có .github/, Dockerfile); compose.yml |
| Dependencies | AUD-004, chọn hạ tầng |
| Approach | CI (mvnw verify + pnpm lint/typecheck/test/build), Dockerfile, compose/staging với reverse proxy TLS, secret ngoài file, runbook rollback. |
| Risk | Trung bình |
| Acceptance criteria | Một lệnh/pipeline deploy và rollback được trên staging. |
| Test plan | Deploy staging từ commit sạch và rollback thử. |
| Rollback | Giữ cấu hình trước, quay về bản deploy trước |
| Outcome | Đóng AUD-010 |

### RM-015 · AUD-015 · P1 · S

| Mục | Nội dung |
| --- | --- |
| Objective | Đếm theo IP thật từ proxy tin cậy. |
| Files | backend/src/main/java/com/classos/security/LoginRateLimitFilter.java:36-70; frontend/next.config.ts:8-11 |
| Dependencies | AUD-010 |
| Approach | Reverse proxy ghi đè XFF, bật trust-forwarded-for chỉ khi API không mở trực tiếp; giới hạn thêm ở proxy. |
| Risk | Trung bình (tin sai XFF thì bị giả mạo) |
| Acceptance criteria | IP A bị chặn không ảnh hưởng IP B; header giả không lách được. |
| Test plan | Thử trên staging với hai IP. |
| Rollback | Giữ cấu hình trước, quay về bản deploy trước |
| Outcome | Đóng AUD-015 |

## Wave 7 — Optimization

### RM-028 · AUD-028 · P3 · M

| Mục | Nội dung |
| --- | --- |
| Objective | Formatter bắt buộc, hook dùng chung. |
| Files | frontend/src/features/management/finance/payments.tsx; students/student-detail.tsx; classes/class-detail.tsx |
| Dependencies | Duyệt dependency |
| Approach | Prettier (dependency mới, cần duyệt) + hook useTenantResource, tách dần khi sửa. |
| Risk | Diff lớn |
| Acceptance criteria | Không dòng > 160 ký tự ở tệp đã chạm. |
| Test plan | lint/test/build. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-028 |

### RM-034 · AUD-034 · P4 · XS

| Mục | Nội dung |
| --- | --- |
| Objective | Xóa. |
| Files | frontend/src/app/(management)/manage/[section]/page.tsx:5-17 |
| Dependencies | — |
| Approach | Xóa hai tệp. |
| Risk | Thấp |
| Acceptance criteria | Build xanh sau khi xóa. |
| Test plan | next build. |
| Rollback | git revert commit của task |
| Outcome | Đóng AUD-034 |
