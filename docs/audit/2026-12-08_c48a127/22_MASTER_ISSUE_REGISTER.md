# 22 — Master Issue Register

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

Tổng 36 vấn đề: CRITICAL 0 · HIGH 12 · MEDIUM 15 · LOW 7 · INFORMATIONAL 2. Độ tin cậy: CONFIRMED 32 · HIGH_CONFIDENCE 2 · SUSPECTED 1 · NOT_VERIFIED 1.

Priority khác severity khi: sửa rất rẻ nhưng chặn mất mát lớn (AUD-004 HIGH/P0), là lỗi dữ liệu/tiền ở luồng lõi (AUD-001, AUD-002 HIGH/P0), hoặc mức nhỏ nhưng nên xử lý trước khi mở ra ngoài (AUD-026, AUD-029, AUD-036).

## Bảng tổng hợp

| ID | Category | Module | Title | Severity | Priority | Confidence | File Reference | User Impact | Root Cause | Recommended Fix | Effort | Dependencies | Acceptance Criteria | Status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| AUD-001 | Frontend / Toàn vẹn dữ liệu | Điểm danh | Chốt buổi và quét thẻ làm mất lựa chọn điểm danh chưa lưu | HIGH | P0 | CONFIRMED | frontend/src/features/management/attendance/attendance-screen.tsx:71-75 | Giáo viên tin đã ghi vắng nhưng hệ thống ghi có mặt. | Màn hình không theo dõi trạng thái chưa lưu; load() thay toàn bộ items. | complete() gọi save trước rồi mới complete (hoặc để API complete nhận marks trong cùng transaction); đánh dấu dirty, merge kết quả check-in vào items thay vì load() toàn bộ; cảnh báo khi rời trang còn thay đổi. | S | Không | Chốt sau khi đổi trạng thái cho ra đúng trạng thái đang hiển thị; quét thẻ không đổi lựa chọn của học viên khác; có test. | OPEN |
| AUD-002 | Nghiệp vụ / Database | Ghi danh, Hóa đơn | Cho phép ghi danh chồng kỳ cùng lớp, học viên bị tính học phí hai lần | HIGH | P0 | CONFIRMED | backend/src/main/java/com/classos/management/enrollment/EnrollmentService.java:54-65; backend/src/main/resources/db/migration/tenant/V004__classes_and_enrollments.sql:61; backend/src/main/resources/mapper/tenant/InvoiceMapper.xml:141 | Phụ huynh nhận hóa đơn gấp đôi; danh sách điểm danh có thể lặp học viên (suy ra từ truy vấn roster, chưa tái hiện). | Ràng buộc là unique index một phần theo status, không kiểm khoảng ngày. | Kiểm tra giao khoảng trong enroll() (khóa dòng học viên/lớp) và thêm exclusion constraint daterange bằng migration mới sau khi rà dữ liệu hiện có. | M | PO xác nhận quy tắc tái ghi danh; rà dữ liệu trước migration | Không thể tạo hai ghi danh giao khoảng cho cùng học viên/lớp; hóa đơn không có dòng lặp. | OPEN |
| AUD-003 | Nghiệp vụ | Học viên, Lớp, Hóa đơn | Học viên đã lưu trữ (và lớp đã kết thúc) vẫn được lập hóa đơn | HIGH | P1 | CONFIRMED | backend/src/main/resources/mapper/tenant/InvoiceMapper.xml:132-170; backend/src/main/java/com/classos/management/student/StudentService.java:103-120 | Gia đình đã nghỉ vẫn bị tính phí tháng. | Vòng đời học viên/lớp không liên kết với ghi danh. | Khi archive/COMPLETED: đóng ghi danh với effective_to trong cùng transaction (hỏi người dùng xác nhận ngày). | M | PO chọn một trong hai cách | Sau khi lưu trữ/kết thúc, kỳ sau ngày ngừng không sinh khoản phí mới. | OPEN |
| AUD-004 | DevOps / Source control | Toàn dự án | Mã nguồn không có remote; main tụt 40 commit; 65 mục chưa commit | HIGH | P0 | CONFIRMED | (repository) | — | Quy trình chủ ý chưa push/merge (PROGRESS.md) và chưa chốt remote. | PO duyệt: commit, tạo remote private, push, merge về main. | XS | PO duyệt commit/push | Clone từ remote build được; main không tụt. | OPEN |
| AUD-005 | Frontend / Phân quyền | Chi tiết lớp, Chi tiết học viên | TEACHER không mở được chi tiết lớp; TEACHER và ACCOUNTANT không mở được chi tiết học viên | HIGH | P1 | CONFIRMED | frontend/src/features/management/classes/class-detail.tsx:60; frontend/src/features/management/students/student-detail.tsx:140 | Giáo viên không xem được lớp mình, không vào được buổi cũ để điểm danh (màn Điểm danh chỉ liệt kê hôm nay). | UI không xét permission khi tải dữ liệu. | Gọi có điều kiện theo membership.permissions; ẩn panel/nút tương ứng. | S | Không | Mỗi vai trò mở được trang trong phạm vi và không thấy nút không dùng được. | OPEN |
| AUD-006 | Tính năng | Người giám hộ | Không có giao diện tạo hoặc sửa người giám hộ | HIGH | P1 | CONFIRMED | frontend/src/services/student-service.ts; frontend/src/features/management/students/student-detail.tsx | Không cấp được tài khoản phụ huynh cho học viên nhập tay. | UI chỉ làm một phần API. | Form 'Thêm người giám hộ mới' + sửa trong GuardianCard. | S | Không | OWNER/MANAGER tạo và sửa người giám hộ không cần CSV. | OPEN |
| AUD-007 | Security / Tính năng | Tài khoản | Thiếu vòng đời tài khoản: nhân sự không đổi được mật khẩu trên UI; không đặt lại/khôi phục; không vô hiệu hóa tài khoản | HIGH | P1 | CONFIRMED | frontend/src/app/(learning)/learning/layout.tsx:12; backend/src/main/resources/db/migration/platform/V002__identity.sql:68 | Mất truy cập. | Chưa làm (phụ thuộc kênh email/SMS cho tự phục vụ). | Đưa trang đổi mật khẩu vào /account; API đặt lại do OWNER/platform admin kèm bắt buộc đổi lần đầu; API disable user (migration cấp UPDATE cột status). | M | Quyết định kênh gửi tin cho tự phục vụ | Mọi vai trò đổi được mật khẩu; tài khoản bị vô hiệu hóa không đăng nhập được và mất phiên. | OPEN |
| AUD-008 | Frontend / Nghiệp vụ | Phiếu thu | Form thu tiền chỉ chọn được 100 học viên đang hoạt động đầu tiên | HIGH | P1 | CONFIRMED | frontend/src/features/management/finance/payments.tsx:22 | Không ghi được phiếu thu. | Dùng select tĩnh. | Ô tìm kiếm server-side, bỏ lọc ACTIVE cho thu nợ; nút 'Thu tiền' ngay trên chi tiết hóa đơn. | S | Không | Mọi học viên còn nợ đều chọn được. | OPEN |
| AUD-009 | Reliability | Vận hành | Sao lưu thủ công, không mã hóa, chưa lưu ngoài máy, chưa khôi phục sang máy khác, chưa có RPO/RTO | HIGH | P1 | CONFIRMED | infra/ops/backup.ps1; infra/ops/restore-check.ps1; docs/OPS_RUNBOOK.md §3-4 | Mất dữ liệu học phí. | Chưa có hạ tầng đích. | Chốt RPO/RTO; job định kỳ + mã hóa + object storage; diễn tập khôi phục máy sạch. | M | Chọn hạ tầng | Khôi phục thành công trong RTO từ bản sao ngoài máy. | OPEN |
| AUD-010 | DevOps | Triển khai | Không có CI, Dockerfile ứng dụng, cấu hình HTTPS/reverse proxy, quản lý secret hay quy trình deploy/rollback | HIGH | P1 | CONFIRMED | (không có .github/, Dockerfile); compose.yml | Không dùng được ngoài máy dev. | Chưa tới giai đoạn. | CI (mvnw verify + pnpm lint/typecheck/test/build), Dockerfile, compose/staging với reverse proxy TLS, secret ngoài file, runbook rollback. | L | AUD-004, chọn hạ tầng | Một lệnh/pipeline deploy và rollback được trên staging. | OPEN |
| AUD-011 | Observability | Vận hành | Không có metrics, cảnh báo, log tập trung; worker provisioning không được theo dõi | HIGH | P1 | CONFIRMED | backend/src/main/resources/application.yml; backend/src/main/java/com/classos/platform/provisioning/ProvisionWorkerRunner.java | Sự cố kéo dài. | Chưa làm. | Actuator prometheus nội bộ, log JSON với MDC tenantId/userId, uptime check, cảnh báo job kẹt. | M | AUD-010 | Cảnh báo đến người trực trước khi khách báo. | OPEN |
| AUD-012 | Privacy | Dữ liệu cá nhân | Chưa có xóa/ẩn danh theo yêu cầu, retention, thông báo/đồng ý cho dữ liệu trẻ em | HIGH | P1 | CONFIRMED | docs/PRIVACY.md §3; docs/OPEN_QUESTIONS.md Q12-Q13 | Phụ huynh không thực hiện được quyền. | Chờ quyết định. | Rà pháp lý; định nghĩa retention; công cụ ẩn danh giữ chứng từ. | L | Tư vấn pháp lý | Có văn bản được duyệt và quy trình chạy được. | OPEN |
| AUD-013 | QA | Frontend | Không có test cho điểm danh, phiếu thu, hóa đơn, chi tiết lớp/học viên; không có E2E UI; không đo coverage | MEDIUM | P1 | CONFIRMED | frontend/src (25 tệp test); backend/pom.xml (không JaCoCo) | Lỗi lọt đến người dùng. | Test tập trung ở backend. | Thêm test trước khi sửa AUD-001/005; thêm Playwright E2E (dependency mới cần duyệt); bật coverage. | M | Duyệt dependency | Luồng A/B/C có E2E; mỗi lỗi sửa có test. | OPEN |
| AUD-014 | UX / Xử lý lỗi | Toàn frontend | Thông báo lỗi cụ thể của backend bị thay bằng câu chung chung | MEDIUM | P1 | CONFIRMED | frontend/src/lib/api-error.ts:37,47,58 | Không biết sửa gì. | Thứ tự ưu tiên trong FRIENDLY_MESSAGES ?? detail. | Với VALIDATION_FAILED, RESOURCE_CONFLICT dùng detail trước. | XS | Không | Thông điệp trùng giờ/trùng ghi danh hiển thị đúng. | OPEN |
| AUD-015 | Security | Đăng nhập | Giới hạn đăng nhập theo IP dùng chung một bucket khi đi qua proxy Next.js | MEDIUM | P1 | HIGH_CONFIDENCE | backend/src/main/java/com/classos/security/LoginRateLimitFilter.java:36-70; frontend/next.config.ts:8-11 | Không đăng nhập được giờ cao điểm. | Cấu hình proxy chưa được thiết kế. | Reverse proxy ghi đè XFF, bật trust-forwarded-for chỉ khi API không mở trực tiếp; giới hạn thêm ở proxy. | S | AUD-010 | IP A bị chặn không ảnh hưởng IP B; header giả không lách được. | OPEN |
| AUD-016 | Security / Privacy | Nhân sự, Tài khoản phụ huynh | Chủ tổ chức gắn được tài khoản bất kỳ của nền tảng mà không cần đồng ý, và nhận lại thông tin của tài khoản đó | MEDIUM | P1 | CONFIRMED | backend/src/main/java/com/classos/management/staff/StaffService.java:54-61; backend/src/main/java/com/classos/management/guardian/GuardianAccountService.java:52-74 | Bị thêm vào tổ chức lạ. | Chưa có kênh gửi lời mời. | Luồng lời mời token một lần; trước mắt che thông tin trong phản hồi và giới hạn tần suất. | L | Kênh gửi tin | OWNER không suy ra được tài khoản có tồn tại. | OPEN |
| AUD-017 | Tính năng | Thông báo | Bước 'Gửi thông báo' trong giá trị cốt lõi chưa có dưới bất kỳ hình thức nào | MEDIUM | P1 | CONFIRMED | docs/PRODUCT.md §1, §5C; AGENTS.md §5.4 | Không biết đến hạn. | Chưa lên task. | Nút 'Sao chép tin nhắn học phí' (không cần nhà cung cấp). | S | PO | Từ hóa đơn phát hành tạo được nội dung gửi phụ huynh. | OPEN |
| AUD-018 | Frontend | Danh sách | Danh sách hóa đơn, phiếu thu, chính sách, giáo viên cắt ở 100 dòng (buổi học 50), không phân trang | MEDIUM | P2 | CONFIRMED | frontend/src/services/finance-service.ts:8-45; frontend/src/services/class-service.ts:41,59-68,98 | Không tìm thấy chứng từ. | Chỉ làm phân trang cho một số màn. | Thành phần phân trang dùng chung. | M | Không | Truy cập được mọi bản ghi. | OPEN |
| AUD-019 | Tính năng | Nhiều module | Nhiều chức năng chỉ có ở backend, không có giao diện | MEDIUM | P2 | CONFIRMED | frontend/src/services/*.ts | Thao tác lặp, bế tắc. | Frontend làm sau backend, chưa đủ. | Bổ sung theo thứ tự ưu tiên của PO. | L | PO | Mỗi chức năng hoặc có UI hoặc được ghi hoãn. | OPEN |
| AUD-020 | Nghiệp vụ | Điểm danh, Hóa đơn | Điều chỉnh điểm danh sau khi phát hành hóa đơn không báo cho ai | MEDIUM | P2 | CONFIRMED | backend/src/main/java/com/classos/management/attendance/AttendanceService.java; frontend/src/features/management/finance/invoice-detail.tsx | Tính sai tiền. | Chưa nối hai luồng. | Hiển thị recalculation difference ở hóa đơn đã phát hành; trả cảnh báo khi adjust. | M | Không | Người lập hóa đơn thấy chênh lệch sau điều chỉnh. | OPEN |
| AUD-021 | Nghiệp vụ | Học phí trọn khóa/gói | Học phí COURSE/PACKAGE không bao giờ được tính nếu bỏ lỡ kỳ bắt đầu | MEDIUM | P2 | HIGH_CONFIDENCE | backend/src/main/java/com/classos/management/invoice/InvoiceCalculator.java:26,98-111 | — | Thiết kế theo kỳ. | Cảnh báo/tính bù nếu chưa có dòng nào cho ghi danh+chính sách. | M | PO | Khoản một lần được lập đúng một lần dù bỏ kỳ. | OPEN |
| AUD-022 | Database / Vận hành | Migration tenant | migrate-tenants bỏ qua tenant SUSPENDED; tenant migration lỗi vẫn ACTIVE | MEDIUM | P2 | CONFIRMED | backend/src/main/java/com/classos/platform/provisioning/TenantMigrationService.java:41-55 | Lỗi 500 sau nâng cấp. | Không lưu version theo tenant. | Bao gồm SUSPENDED/FAILED-migration, bảng trạng thái migration, kiểm tra khi reactivate. | M | Migration platform mới | Không tenant nào phục vụ với schema chưa đạt version yêu cầu. | OPEN |
| AUD-023 | Security / Admin | Audit | Thiếu audit cho nhiều hành động và đăng nhập; không có API/màn hình xem audit | MEDIUM | P2 | CONFIRMED | backend/src/main/java/com/classos/management/{enrollment,schedule,classroom,guardian,student}/*Service.java | Tranh chấp không phân xử được. | Audit chỉ làm cho tài chính. | Thêm audit trong cùng transaction; ghi sự kiện đăng nhập; API đọc có phân quyền. | M | Không | Mọi hành động trong danh sách duyệt có bản ghi. | OPEN |
| AUD-024 | Nghiệp vụ | Membership | Một người không thể vừa là nhân sự vừa là phụ huynh của cùng trung tâm | MEDIUM | P2 | CONFIRMED | backend/src/main/java/com/classos/identity/membership/MembershipService.java:72-76; GuardianAccountService.java:74 | Phải dùng tài khoản thứ hai. | grant() coi membership là một lần. | Cộng/trừ role thay vì tạo/thu hồi cả membership. | M | Không | Một tài khoản giữ TEACHER và GUARDIAN; thu hồi một vai không mất vai kia. | OPEN |
| AUD-025 | Admin | Onboarding | Tạo tổ chức mới phải chạy CLI trên máy chủ để tạo tài khoản chủ | MEDIUM | P2 | CONFIRMED | backend/src/main/java/com/classos/identity/account/CreateUserRunner.java; TenantRegistrar.register() | — | Quyết định pilot Q7. | API tạo tài khoản chủ (mật khẩu tạm, bắt đổi). | M | AUD-007 | Onboard một trung tâm không cần shell. | OPEN |
| AUD-026 | Security | Frontend hosting | Trang HTML frontend không có CSP, X-Frame-Options, nosniff, Referrer-Policy; lộ X-Powered-By | LOW | P2 | CONFIRMED | frontend/next.config.ts | — | Chưa cấu hình. | headers() trong next.config hoặc ở reverse proxy. | S | — | Header có trên mọi trang, không lỗi CSP. | OPEN |
| AUD-027 | Documentation | docs | README, PROGRESS (đầu trang), TEST_PLAN, AGENTS §7 lỗi thời; SECURITY và OPS_RUNBOOK có câu sai | MEDIUM | P2 | CONFIRMED | README.md; docs/PROGRESS.md:3-4; docs/TEST_PLAN.md; docs/SECURITY.md; docs/OPS_RUNBOOK.md §5 | — | Chỉ nối thêm vào PROGRESS. | Cập nhật. | S | — | Không còn câu mâu thuẫn với mã. | OPEN |
| AUD-028 | Maintainability | Frontend | Component giao diện viết thành các dòng cực dài (tới 3.758 ký tự), lặp mẫu tải dữ liệu | MEDIUM | P3 | CONFIRMED | frontend/src/features/management/finance/payments.tsx; students/student-detail.tsx; classes/class-detail.tsx | — | Không có Prettier/quy tắc. | Prettier (dependency mới, cần duyệt) + hook useTenantResource, tách dần khi sửa. | M | Duyệt dependency | Không dòng > 160 ký tự ở tệp đã chạm. | OPEN |
| AUD-029 | UX | Chi tiết hóa đơn và các màn quản lý | Lỗi của một thao tác thay cả trang chi tiết; nút hiện bất kể quyền | LOW | P2 | CONFIRMED | frontend/src/features/management/finance/invoice-detail.tsx:37; payments.tsx; class-detail.tsx | Bối rối. | Chung biến error; không dùng permission. | Tách lỗi tải và lỗi thao tác; hook usePermission. | S | — | Trang giữ nguyên khi thao tác lỗi. | OPEN |
| AUD-030 | Security | Phiên | Phiên 30 ngày không hoạt động / 90 ngày tuyệt đối; phiên hết hạn không được dọn | LOW | P3 | CONFIRMED | backend/src/main/java/com/classos/identity/account/AuthProperties.java:17-18 | — | Mặc định tiện dụng. | Rút ngắn cho admin/kế toán, job dọn. | S | PO | Phiên hết hạn bị xóa. | OPEN |
| AUD-031 | Security | Mật khẩu | Chính sách mật khẩu chỉ kiểm độ dài 8; khóa 15 phút có thể bị lợi dụng để khóa người khác | LOW | P3 | CONFIRMED | backend/src/main/java/com/classos/identity/account/PasswordPolicy.java:15-30 | Bị khóa oan. | Mức MVP. | Danh sách mật khẩu cấm cục bộ; MFA cho vai trò tài chính. | S | — | Mật khẩu phổ biến bị từ chối. | OPEN |
| AUD-032 | Authorization | RBAC | Data scope hợp nhất giữa các role: TEACHER kiêm ACCOUNTANT điểm danh được mọi lớp | LOW | P3 | CONFIRMED | backend/src/main/java/com/classos/identity/membership/AccessService.java:49-54 | — | Mô hình đơn giản. | Tính scope theo role cấp permission. | M | PO | Hành vi khớp quyết định được ghi. | OPEN |
| AUD-033 | UX / Accessibility | Toàn frontend | Vấn đề UX nhỏ: tràn ngang 6px ở 320px, nhập liệu bằng window.prompt, bỏ qua returnTo, quét camera phụ thuộc BarcodeDetector, hiện mã kỹ thuật | LOW | P3 | CONFIRMED | class-detail.tsx; portal-guard.tsx:24; attendance/qr-scanner.ts | Khó dùng trên điện thoại. | Làm nhanh. | Dialog dùng chung; sửa CSS 320px. | M | — | Không tràn ở 320px; không còn window.prompt. | OPEN |
| AUD-034 | Code quality | Frontend | Route /manage/[section] và ComingSoon là mã chết | INFORMATIONAL | P4 | CONFIRMED | frontend/src/app/(management)/manage/[section]/page.tsx:5-17 | — | Sót từ TASK-013. | Xóa hai tệp. | XS | — | Build xanh sau khi xóa. | OPEN |
| AUD-035 | Concurrency | Hạn mức gói; Điểm danh/Hóa đơn | Khả năng đua: vượt hạn mức học viên; điều chỉnh điểm danh song song với phát hành hóa đơn | LOW | P3 | SUSPECTED | StudentService.requireCapacity; AttendanceService; InvoiceService | — | — | Viết test đồng thời trước khi quyết định. | S | — | Có kết luận bằng test. | OPEN |
| AUD-036 | Supply chain | Dependency | Chưa quét lỗ hổng dependency; Maven tra hai kho ngoài trả 401 | INFORMATIONAL | P2 | NOT_VERIFIED | backend/pom.xml; frontend/pnpm-lock.yaml | — | Chưa có CI. | PO duyệt chạy pnpm audit / OWASP dependency-check; chặn kho thừa. | S | AUD-004 | Không còn CVE High chưa xử lý/chấp nhận. | OPEN |

## Chi tiết

### AUD-001 — Chốt buổi và quét thẻ làm mất lựa chọn điểm danh chưa lưu

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P0 |
| Confidence | CONFIRMED |
| Verification status | Tái hiện trên UI thật, API giả lập |
| Category / Feature | Frontend / Toàn vẹn dữ liệu / Điểm danh |
| File, line | frontend/src/features/management/attendance/attendance-screen.tsx:71-75 |
| Function / endpoint | AttendanceScreen.complete(), Scanner onCheckedIn → load() |
| Evidence | complete() chỉ gửi POST …/complete, không gửi marks. Kịch bản Playwright: server đang lưu Có mặt/Có mặt; đổi học viên 1 sang Vắng rồi bấm Chốt buổi → request ghi duy nhất là POST /complete, màn hình quay về Có mặt/Có mặt. Cùng thao tác rồi ghi nhận một mã thẻ → lựa chọn Vắng bị load() ghi đè. |
| Hiện tại | Buổi được chốt với dữ liệu cũ trên server; thay đổi cục bộ biến mất, không cảnh báo. |
| Mong đợi | Chốt buổi lưu đúng những gì đang hiển thị (hoặc chặn chốt khi còn thay đổi chưa lưu); quét thẻ không ghi đè lựa chọn đang sửa. |
| Root cause | Màn hình không theo dõi trạng thái chưa lưu; load() thay toàn bộ items. |
| User impact | Giáo viên tin đã ghi vắng nhưng hệ thống ghi có mặt. |
| Business impact | Học phí theo buổi tính sai; sửa sau chốt cần quyền attendance.adjust (giáo viên không có). |
| Technical impact | Dữ liệu điểm danh sai nhưng hợp lệ về kỹ thuật, khó phát hiện. |
| Security impact | Không. |
| Giải pháp | complete() gọi save trước rồi mới complete (hoặc để API complete nhận marks trong cùng transaction); đánh dấu dirty, merge kết quả check-in vào items thay vì load() toàn bộ; cảnh báo khi rời trang còn thay đổi. |
| Phương án khác | Tự lưu từng lần chạm (autosave). |
| Dependencies | Không |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Component test mới cho hai kịch bản; chạy lại kịch bản Playwright. |
| Acceptance criteria | Chốt sau khi đổi trạng thái cho ra đúng trạng thái đang hiển thị; quét thẻ không đổi lựa chọn của học viên khác; có test. |

### AUD-002 — Cho phép ghi danh chồng kỳ cùng lớp, học viên bị tính học phí hai lần

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P0 |
| Confidence | CONFIRMED |
| Verification status | Tái hiện bằng integration test tạm (PostgreSQL thật, Testcontainers) |
| Category / Feature | Nghiệp vụ / Database / Ghi danh, Hóa đơn |
| File, line | backend/src/main/java/com/classos/management/enrollment/EnrollmentService.java:54-65; backend/src/main/resources/db/migration/tenant/V004__classes_and_enrollments.sql:61; backend/src/main/resources/mapper/tenant/InvoiceMapper.xml:141 |
| Function / endpoint | EnrollmentService.enroll(); POST …/classes/{classId}/enrollments |
| Evidence | Ghi danh từ ngày 1 tháng trước → kết thúc hôm nay → ghi danh lại cùng lớp từ đúng ngày đó: HTTP 201. Hai ghi danh cùng chính sách tháng 1.000.000đ → hóa đơn nháp total=2000000, hai dòng, warnings rỗng. |
| Hiện tại | Chỉ chặn trùng ghi danh ACTIVE. |
| Mong đợi | Khoảng hiệu lực của cùng học viên + lớp không được giao nhau (BR-003: không tạo trùng; quy tắc tái ghi danh cần PO xác nhận). |
| Root cause | Ràng buộc là unique index một phần theo status, không kiểm khoảng ngày. |
| User impact | Phụ huynh nhận hóa đơn gấp đôi; danh sách điểm danh có thể lặp học viên (suy ra từ truy vấn roster, chưa tái hiện). |
| Business impact | Thu sai tiền, mất uy tín. |
| Technical impact | Dữ liệu chồng lấn phải sửa tay. |
| Security impact | Không. |
| Giải pháp | Kiểm tra giao khoảng trong enroll() (khóa dòng học viên/lớp) và thêm exclusion constraint daterange bằng migration mới sau khi rà dữ liệu hiện có. |
| Phương án khác | Cấm effectiveFrom <= effective_to của ghi danh cũ. |
| Dependencies | PO xác nhận quy tắc tái ghi danh; rà dữ liệu trước migration |
| Effort | M |
| Implementation risk | Trung bình (migration trên dữ liệu đã chồng sẽ lỗi) |
| Cách xác minh | IT: ghi danh chồng trả 409; hai yêu cầu đồng thời. |
| Acceptance criteria | Không thể tạo hai ghi danh giao khoảng cho cùng học viên/lớp; hóa đơn không có dòng lặp. |

### AUD-003 — Học viên đã lưu trữ (và lớp đã kết thúc) vẫn được lập hóa đơn

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Học viên lưu trữ: tái hiện bằng integration test tạm. Lớp COMPLETED/ARCHIVED: chỉ đọc mã |
| Category / Feature | Nghiệp vụ / Học viên, Lớp, Hóa đơn |
| File, line | backend/src/main/resources/mapper/tenant/InvoiceMapper.xml:132-170; backend/src/main/java/com/classos/management/student/StudentService.java:103-120 |
| Function / endpoint | candidateStudents, enrollmentFacts; StudentService.archive(); ClassroomService.changeStatus() |
| Evidence | Ghi danh chính sách tháng → POST …/archive (200) → tạo nháp hàng loạt kỳ hiện tại: created=1, total=1000000. Truy vấn tính phí không lọc students.status hay classes.status; lưu trữ/kết thúc không đóng ghi danh. |
| Hiện tại | Ghi danh vẫn ACTIVE sau khi lưu trữ. |
| Mong đợi | Lưu trữ học viên hoặc kết thúc lớp phải đóng ghi danh (hoặc chặn và yêu cầu xử lý). Quy tắc tính phí phần đã học trước ngày ngừng giữ nguyên. |
| Root cause | Vòng đời học viên/lớp không liên kết với ghi danh. |
| User impact | Gia đình đã nghỉ vẫn bị tính phí tháng. |
| Business impact | Công nợ ảo. |
| Technical impact | Báo cáo công nợ sai; học viên lưu trữ không tính vào hạn mức gói nhưng vẫn học/được tính phí. |
| Security impact | Không. |
| Giải pháp | Khi archive/COMPLETED: đóng ghi danh với effective_to trong cùng transaction (hỏi người dùng xác nhận ngày). |
| Phương án khác | Chặn archive khi còn ghi danh ACTIVE. |
| Dependencies | PO chọn một trong hai cách |
| Effort | M |
| Implementation risk | Trung bình |
| Cách xác minh | IT cho archive và COMPLETED. |
| Acceptance criteria | Sau khi lưu trữ/kết thúc, kỳ sau ngày ngừng không sinh khoản phí mới. |

### AUD-004 — Mã nguồn không có remote; main tụt 40 commit; 65 mục chưa commit

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P0 |
| Confidence | CONFIRMED |
| Verification status | git remote, git status, git rev-list. Bản sao ngoài Git (nếu có) NOT_VERIFIED |
| Category / Feature | DevOps / Source control / Toàn dự án |
| File, line | (repository) |
| Function / endpoint | — |
| Evidence | git remote: 0 remote. git rev-list main...HEAD: 0/40; main = 8b108e3 (2026-12-03). git status: 65 mục (6 chưa theo dõi + 1 thư mục tạm .playwright-mcp do phiên audit tạo). |
| Hiện tại | Toàn bộ lịch sử chỉ nằm trên một ổ đĩa theo những gì kiểm được. |
| Mong đợi | Có remote riêng tư, main phản ánh bản đã duyệt, thay đổi đã commit. |
| Root cause | Quy trình chủ ý chưa push/merge (PROGRESS.md) và chưa chốt remote. |
| User impact | — |
| Business impact | Hỏng ổ đĩa là mất toàn bộ sản phẩm. |
| Technical impact | Không có CI, không review qua PR. |
| Security impact | Remote phải là private. |
| Giải pháp | PO duyệt: commit, tạo remote private, push, merge về main. |
| Phương án khác | Tối thiểu git bundle sang ổ khác định kỳ. |
| Dependencies | PO duyệt commit/push |
| Effort | XS |
| Implementation risk | Thấp |
| Cách xác minh | git remote -v; clone sang thư mục khác và build. |
| Acceptance criteria | Clone từ remote build được; main không tụt. |

### AUD-005 — TEACHER không mở được chi tiết lớp; TEACHER và ACCOUNTANT không mở được chi tiết học viên

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Tái hiện trên UI thật, API giả lập theo đúng annotation quyền của backend |
| Category / Feature | Frontend / Phân quyền / Chi tiết lớp, Chi tiết học viên |
| File, line | frontend/src/features/management/classes/class-detail.tsx:60; frontend/src/features/management/students/student-detail.tsx:140 |
| Function / endpoint | load() dùng Promise.all |
| Evidence | Chi tiết lớp gọi GET /fee-policies (cần tuition.read); chi tiết học viên gọi GET /students/{id}/guardians (cần guardian.manage). Một request 403 làm cả trang chỉ còn 'Bạn không có quyền thực hiện thao tác này.' (đã quan sát). TEACHER không có hai quyền này; ACCOUNTANT không có guardian.manage. |
| Hiện tại | Trang trắng thông báo lỗi. |
| Mong đợi | Hiện phần được phép, ẩn phần không được phép. |
| Root cause | UI không xét permission khi tải dữ liệu. |
| User impact | Giáo viên không xem được lớp mình, không vào được buổi cũ để điểm danh (màn Điểm danh chỉ liệt kê hôm nay). |
| Business impact | Vai trò giáo viên/kế toán dùng không được. |
| Technical impact | — |
| Security impact | Backend vẫn chặn đúng. |
| Giải pháp | Gọi có điều kiện theo membership.permissions; ẩn panel/nút tương ứng. |
| Phương án khác | Promise.allSettled và ẩn panel lỗi 403. |
| Dependencies | Không |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Component test cho TEACHER/ACCOUNTANT; smoke bằng tài khoản thật từng vai trò. |
| Acceptance criteria | Mỗi vai trò mở được trang trong phạm vi và không thấy nút không dùng được. |

### AUD-006 — Không có giao diện tạo hoặc sửa người giám hộ

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã: không có lời gọi tạo/sửa người giám hộ trong frontend/src |
| Category / Feature | Tính năng / Người giám hộ |
| File, line | frontend/src/services/student-service.ts; frontend/src/features/management/students/student-detail.tsx |
| Function / endpoint | GuardianLinker (chỉ tìm và liên kết); API POST/PATCH /guardians đã có |
| Evidence | grep createGuardian/updateGuardian/POST …/guardians: không có kết quả. Đường duy nhất qua UI để tạo người giám hộ là nhập CSV. |
| Hiện tại | Thêm một học viên mới bằng form thì không thêm được phụ huynh của em đó. |
| Mong đợi | Tạo, sửa, liên kết người giám hộ ngay tại hồ sơ học viên. |
| Root cause | UI chỉ làm một phần API. |
| User impact | Không cấp được tài khoản phụ huynh cho học viên nhập tay. |
| Business impact | Cổng phụ huynh khó dùng. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Form 'Thêm người giám hộ mới' + sửa trong GuardianCard. |
| Phương án khác | Hướng dẫn tạm dùng CSV. |
| Dependencies | Không |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Component test + smoke thật. |
| Acceptance criteria | OWNER/MANAGER tạo và sửa người giám hộ không cần CSV. |

### AUD-007 — Thiếu vòng đời tài khoản: nhân sự không đổi được mật khẩu trên UI; không đặt lại/khôi phục; không vô hiệu hóa tài khoản

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã + grant DB |
| Category / Feature | Security / Tính năng / Tài khoản |
| File, line | frontend/src/app/(learning)/learning/layout.tsx:12; backend/src/main/resources/db/migration/platform/V002__identity.sql:68 |
| Function / endpoint | ChangePasswordForm chỉ gắn ở cổng phụ huynh; role platform chỉ có SELECT, INSERT trên platform.users |
| Evidence | Chỉ layout /learning có liên kết đổi mật khẩu; proxy chuyển /learning/* về /manage trên host center.*. Không có endpoint reset/forgot/disable. |
| Hiện tại | Mật khẩu khởi tạo do chủ trung tâm đặt tồn tại mãi; quên mật khẩu là bế tắc; không khóa được tài khoản bị lộ. |
| Mong đợi | Đổi mật khẩu ở mọi cổng; đặt lại có kiểm soát; vô hiệu hóa tài khoản kèm thu hồi phiên; MFA mất thiết bị có đường khôi phục. |
| Root cause | Chưa làm (phụ thuộc kênh email/SMS cho tự phục vụ). |
| User impact | Mất truy cập. |
| Business impact | Hỗ trợ thủ công vào DB. |
| Technical impact | — |
| Security impact | Không phản ứng được khi lộ tài khoản (chỉ thu hồi membership). |
| Giải pháp | Đưa trang đổi mật khẩu vào /account; API đặt lại do OWNER/platform admin kèm bắt buộc đổi lần đầu; API disable user (migration cấp UPDATE cột status). |
| Phương án khác | Công cụ CLI đặt lại/khóa cho pilot. |
| Dependencies | Quyết định kênh gửi tin cho tự phục vụ |
| Effort | M |
| Implementation risk | Trung bình |
| Cách xác minh | IT + smoke. |
| Acceptance criteria | Mọi vai trò đổi được mật khẩu; tài khoản bị vô hiệu hóa không đăng nhập được và mất phiên. |

### AUD-008 — Form thu tiền chỉ chọn được 100 học viên đang hoạt động đầu tiên

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Frontend / Nghiệp vụ / Phiếu thu |
| File, line | frontend/src/features/management/finance/payments.tsx:22 |
| Function / endpoint | listStudents(status=ACTIVE, size=100), không tìm kiếm |
| Evidence | Select nạp một trang 100 phần tử, không có ô tìm; lọc ACTIVE nên không chọn được học viên đã lưu trữ. |
| Hiện tại | Gói CENTER cho tới 300 học viên nhưng 200 em không chọn được; nợ của học viên đã nghỉ không thu được qua UI. |
| Mong đợi | Tìm theo tên; thu được nợ của mọi học viên có công nợ. |
| Root cause | Dùng select tĩnh. |
| User impact | Không ghi được phiếu thu. |
| Business impact | Công nợ treo. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Ô tìm kiếm server-side, bỏ lọc ACTIVE cho thu nợ; nút 'Thu tiền' ngay trên chi tiết hóa đơn. |
| Phương án khác | Chọn học viên từ báo cáo công nợ. |
| Dependencies | Không |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Test với >100 học viên. |
| Acceptance criteria | Mọi học viên còn nợ đều chọn được. |

### AUD-009 — Sao lưu thủ công, không mã hóa, chưa lưu ngoài máy, chưa khôi phục sang máy khác, chưa có RPO/RTO

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc script + OPS_RUNBOOK. Audit này KHÔNG chạy backup/restore |
| Category / Feature | Reliability / Vận hành |
| File, line | infra/ops/backup.ps1; infra/ops/restore-check.ps1; docs/OPS_RUNBOOK.md §3-4 |
| Function / endpoint | — |
| Evidence | Runbook ghi rõ 'Chưa làm: lên lịch, mã hóa, PITR'; restore chỉ thử cùng container (2026-12-07, theo tài liệu). |
| Hiện tại | RPO = lần chạy tay gần nhất. |
| Mong đợi | Lịch tự động, mã hóa, off-host, diễn tập máy khác định kỳ. |
| Root cause | Chưa có hạ tầng đích. |
| User impact | Mất dữ liệu học phí. |
| Business impact | Rủi ro mất dữ liệu nghiêm trọng (release gate). |
| Technical impact | — |
| Security impact | Tệp dump chứa PII không mã hóa. |
| Giải pháp | Chốt RPO/RTO; job định kỳ + mã hóa + object storage; diễn tập khôi phục máy sạch. |
| Phương án khác | PostgreSQL managed có PITR. |
| Dependencies | Chọn hạ tầng |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | Biên bản khôi phục trên máy khác. |
| Acceptance criteria | Khôi phục thành công trong RTO từ bản sao ngoài máy. |

### AUD-010 — Không có CI, Dockerfile ứng dụng, cấu hình HTTPS/reverse proxy, quản lý secret hay quy trình deploy/rollback

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Kiểm kê repository; hạ tầng đang chạy ngoài repo NOT_VERIFIED |
| Category / Feature | DevOps / Triển khai |
| File, line | (không có .github/, Dockerfile); compose.yml |
| Function / endpoint | — |
| Evidence | compose.yml chỉ có PostgreSQL; chỉ có .env cho local. |
| Hiện tại | Chỉ chạy dev trên máy cá nhân. |
| Mong đợi | Staging dựng lại được, pipeline build/test, triển khai và rollback có tài liệu. |
| Root cause | Chưa tới giai đoạn. |
| User impact | Không dùng được ngoài máy dev. |
| Business impact | Chưa thể pilot. |
| Technical impact | Hồi quy không bị chặn tự động. |
| Security impact | Chưa có HTTPS/HSTS. |
| Giải pháp | CI (mvnw verify + pnpm lint/typecheck/test/build), Dockerfile, compose/staging với reverse proxy TLS, secret ngoài file, runbook rollback. |
| Phương án khác | PaaS. |
| Dependencies | AUD-004, chọn hạ tầng |
| Effort | L |
| Implementation risk | Trung bình |
| Cách xác minh | Deploy staging từ commit sạch và rollback thử. |
| Acceptance criteria | Một lệnh/pipeline deploy và rollback được trên staging. |

### AUD-011 — Không có metrics, cảnh báo, log tập trung; worker provisioning không được theo dõi

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc cấu hình và mã |
| Category / Feature | Observability / Vận hành |
| File, line | backend/src/main/resources/application.yml; backend/src/main/java/com/classos/platform/provisioning/ProvisionWorkerRunner.java |
| Function / endpoint | actuator chỉ mở health |
| Evidence | Không có cấu hình logging/metrics; nếu worker không chạy, tenant ở PROVISIONING vô thời hạn mà không cảnh báo. |
| Hiện tại | Chỉ biết lỗi khi người dùng báo. |
| Mong đợi | Log có cấu trúc kèm traceId/tenantId, metrics lỗi/độ trễ, uptime và cảnh báo backup/đĩa/job kẹt. |
| Root cause | Chưa làm. |
| User impact | Sự cố kéo dài. |
| Business impact | Không đo được SLA. |
| Technical impact | Khó điều tra (traceId trên lỗi có, tenant/user trong log không nhất quán). |
| Security impact | Không phát hiện dò mật khẩu. |
| Giải pháp | Actuator prometheus nội bộ, log JSON với MDC tenantId/userId, uptime check, cảnh báo job kẹt. |
| Phương án khác | Dịch vụ APM. |
| Dependencies | AUD-010 |
| Effort | M |
| Implementation risk | Thấp (chú ý không log PII) |
| Cách xác minh | Diễn tập: tắt worker/DB, cảnh báo phát. |
| Acceptance criteria | Cảnh báo đến người trực trước khi khách báo. |

### AUD-012 — Chưa có xóa/ẩn danh theo yêu cầu, retention, thông báo/đồng ý cho dữ liệu trẻ em

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | HIGH / P1 |
| Confidence | CONFIRMED |
| Verification status | Khoảng trống được chính docs/PRIVACY.md ghi nhận; nghĩa vụ pháp lý NOT_VERIFIED |
| Category / Feature | Privacy / Dữ liệu cá nhân |
| File, line | docs/PRIVACY.md §3; docs/OPEN_QUESTIONS.md Q12-Q13 |
| Function / endpoint | — |
| Evidence | Không có API xóa/ẩn danh; PRIVACY.md yêu cầu rà pháp lý trước pilot thật. |
| Hiện tại | Dữ liệu giữ vô thời hạn. |
| Mong đợi | Chính sách được PO và người có chuyên môn pháp lý duyệt, có quy trình thực hiện. |
| Root cause | Chờ quyết định. |
| User impact | Phụ huynh không thực hiện được quyền. |
| Business impact | Rủi ro pháp lý. |
| Technical impact | — |
| Security impact | Tăng phạm vi thiệt hại khi lộ dữ liệu. |
| Giải pháp | Rà pháp lý; định nghĩa retention; công cụ ẩn danh giữ chứng từ. |
| Phương án khác | Quy trình thủ công có biên bản cho pilot nhỏ. |
| Dependencies | Tư vấn pháp lý |
| Effort | L |
| Implementation risk | Trung bình |
| Cách xác minh | Thực hiện thử một yêu cầu trên dữ liệu giả. |
| Acceptance criteria | Có văn bản được duyệt và quy trình chạy được. |

### AUD-013 — Không có test cho điểm danh, phiếu thu, hóa đơn, chi tiết lớp/học viên; không có E2E UI; không đo coverage

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P1 |
| Confidence | CONFIRMED |
| Verification status | Liệt kê tệp test |
| Category / Feature | QA / Frontend |
| File, line | frontend/src (25 tệp test); backend/pom.xml (không JaCoCo) |
| Function / endpoint | — |
| Evidence | Các lỗi AUD-001, AUD-005 nằm đúng ở màn hình không có test; 62 test frontend đều xanh. |
| Hiện tại | Xanh nhưng không bắt lỗi luồng lõi. |
| Mong đợi | Component test cho luồng lõi + E2E điểm danh → hóa đơn → thu tiền trên backend thật. |
| Root cause | Test tập trung ở backend. |
| User impact | Lỗi lọt đến người dùng. |
| Business impact | — |
| Technical impact | Hồi quy. |
| Security impact | — |
| Giải pháp | Thêm test trước khi sửa AUD-001/005; thêm Playwright E2E (dependency mới cần duyệt); bật coverage. |
| Phương án khác | Checklist QA thủ công. |
| Dependencies | Duyệt dependency |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | Chạy trong CI. |
| Acceptance criteria | Luồng A/B/C có E2E; mỗi lỗi sửa có test. |

### AUD-014 — Thông báo lỗi cụ thể của backend bị thay bằng câu chung chung

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P1 |
| Confidence | CONFIRMED |
| Verification status | Tái hiện trên UI thật, API giả lập |
| Category / Feature | UX / Xử lý lỗi / Toàn frontend |
| File, line | frontend/src/lib/api-error.ts:37,47,58 |
| Function / endpoint | getFriendlyErrorMessage() |
| Evidence | Backend trả 409 với detail 'lớp đã có buổi học trùng giờ'; UI hiện 'Dữ liệu đã thay đổi. Hãy tải lại và thử lại.' Backend có 83 chỗ ném RESOURCE_CONFLICT và 70 chỗ VALIDATION_FAILED, phần lớn kèm giải thích tiếng Việt. |
| Hiện tại | Người dùng được khuyên tải lại, lỗi vẫn lặp. |
| Mong đợi | Ưu tiên detail tiếng Việt của server; câu chung chỉ khi không có. |
| Root cause | Thứ tự ưu tiên trong FRIENDLY_MESSAGES ?? detail. |
| User impact | Không biết sửa gì. |
| Business impact | Tăng yêu cầu hỗ trợ. |
| Technical impact | — |
| Security impact | Detail đã được backend kiểm soát, không lộ SQL. |
| Giải pháp | Với VALIDATION_FAILED, RESOURCE_CONFLICT dùng detail trước. |
| Phương án khác | Mã lỗi chi tiết hơn. |
| Dependencies | Không |
| Effort | XS |
| Implementation risk | Thấp |
| Cách xác minh | Unit test api-error. |
| Acceptance criteria | Thông điệp trùng giờ/trùng ghi danh hiển thị đúng. |

### AUD-015 — Giới hạn đăng nhập theo IP dùng chung một bucket khi đi qua proxy Next.js

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P1 |
| Confidence | HIGH_CONFIDENCE |
| Verification status | Phân tích tĩnh; không bắn tải thử |
| Category / Feature | Security / Đăng nhập |
| File, line | backend/src/main/java/com/classos/security/LoginRateLimitFilter.java:36-70; frontend/next.config.ts:8-11 |
| Function / endpoint | POST /api/v1/auth/login |
| Evidence | Mặc định không tin X-Forwarded-For nên remoteAddr là máy Next; 30 lần/phút chia cho mọi người dùng. |
| Hiện tại | Một client có thể làm mọi người bị 429. |
| Mong đợi | Đếm theo IP thật từ proxy tin cậy. |
| Root cause | Cấu hình proxy chưa được thiết kế. |
| User impact | Không đăng nhập được giờ cao điểm. |
| Business impact | — |
| Technical impact | — |
| Security impact | Từ chối dịch vụ dễ dàng. |
| Giải pháp | Reverse proxy ghi đè XFF, bật trust-forwarded-for chỉ khi API không mở trực tiếp; giới hạn thêm ở proxy. |
| Phương án khác | Đếm theo (IP, định danh). |
| Dependencies | AUD-010 |
| Effort | S |
| Implementation risk | Trung bình (tin sai XFF thì bị giả mạo) |
| Cách xác minh | Thử trên staging với hai IP. |
| Acceptance criteria | IP A bị chặn không ảnh hưởng IP B; header giả không lách được. |

### AUD-016 — Chủ tổ chức gắn được tài khoản bất kỳ của nền tảng mà không cần đồng ý, và nhận lại thông tin của tài khoản đó

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Security / Privacy / Nhân sự, Tài khoản phụ huynh |
| File, line | backend/src/main/java/com/classos/management/staff/StaffService.java:54-61; backend/src/main/java/com/classos/management/guardian/GuardianAccountService.java:52-74 |
| Function / endpoint | POST /members, POST /guardians/{id}/account |
| Evidence | Tìm bằng email/SĐT toàn nền tảng rồi cấp membership; phản hồi có tên hiển thị, email, điện thoại. Đã được ghi ở OPEN_QUESTIONS (mục lời mời). |
| Hiện tại | Dò được SĐT/email có tài khoản và danh tính. |
| Mong đợi | Lời mời được chấp nhận; phản hồi không phân biệt có/không có tài khoản. |
| Root cause | Chưa có kênh gửi lời mời. |
| User impact | Bị thêm vào tổ chức lạ. |
| Business impact | Rủi ro lòng tin giữa các trung tâm. |
| Technical impact | — |
| Security impact | CWE-204/CWE-359. |
| Giải pháp | Luồng lời mời token một lần; trước mắt che thông tin trong phản hồi và giới hạn tần suất. |
| Phương án khác | Chỉ platform admin gắn tài khoản có sẵn. |
| Dependencies | Kênh gửi tin |
| Effort | L |
| Implementation risk | Trung bình |
| Cách xác minh | IT phản hồi đồng nhất. |
| Acceptance criteria | OWNER không suy ra được tài khoản có tồn tại. |

### AUD-017 — Bước 'Gửi thông báo' trong giá trị cốt lõi chưa có dưới bất kỳ hình thức nào

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P1 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã + TASKS.md. Cần PO xác nhận có thuộc pilot không |
| Category / Feature | Tính năng / Thông báo |
| File, line | docs/PRODUCT.md §1, §5C; AGENTS.md §5.4 |
| Function / endpoint | — |
| Evidence | Không có module/endpoint/dependency gửi tin, không có nút chia sẻ, không có task hay quyết định hoãn. |
| Hiện tại | Phụ huynh phải tự mở cổng mới biết. |
| Mong đợi | Tối thiểu: sao chép/chia sẻ tin nhắn kèm số tiền và link cổng. |
| Root cause | Chưa lên task. |
| User impact | Không biết đến hạn. |
| Business impact | Giá trị cốt lõi hụt một bước. |
| Technical impact | — |
| Security impact | Link không được cấp quyền (BR-010). |
| Giải pháp | Nút 'Sao chép tin nhắn học phí' (không cần nhà cung cấp). |
| Phương án khác | Tích hợp email/Zalo. |
| Dependencies | PO |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Smoke. |
| Acceptance criteria | Từ hóa đơn phát hành tạo được nội dung gửi phụ huynh. |

### AUD-018 — Danh sách hóa đơn, phiếu thu, chính sách, giáo viên cắt ở 100 dòng (buổi học 50), không phân trang

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Frontend / Danh sách |
| File, line | frontend/src/services/finance-service.ts:8-45; frontend/src/services/class-service.ts:41,59-68,98 |
| Function / endpoint | listInvoices, listPayments, listClassSessions… |
| Evidence | size=100 / 50, page=0, không có điều khiển trang ở các màn này. |
| Hiện tại | Dữ liệu cũ biến mất khỏi UI; số đếm 'N hóa đơn' là số đã tải. |
| Mong đợi | Phân trang và hiển thị tổng thật. |
| Root cause | Chỉ làm phân trang cho một số màn. |
| User impact | Không tìm thấy chứng từ. |
| Business impact | Đối soát sai. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Thành phần phân trang dùng chung. |
| Phương án khác | Lọc bắt buộc theo kỳ. |
| Dependencies | Không |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | Test với >100 bản ghi. |
| Acceptance criteria | Truy cập được mọi bản ghi. |

### AUD-019 — Nhiều chức năng chỉ có ở backend, không có giao diện

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đối chiếu endpoint với frontend/src/services |
| Category / Feature | Tính năng / Nhiều module |
| File, line | frontend/src/services/*.ts |
| Function / endpoint | PATCH /classes/{id}, status COMPLETED/ARCHIVED; PATCH sessions, POST sessions/generate; fee-policies PATCH/archive; PATCH /branches; POST /invoices/drafts; GET /payments/{id}; GET /students/{id}/data-export |
| Evidence | Không có hàm service hoặc không có màn hình gọi. |
| Hiện tại | Muốn tạo lịch 8 buổi phải nhập 8 lần; không kết thúc lớp; không in phiếu thu. |
| Mong đợi | Ưu tiên sinh lịch lặp, kết thúc lớp, chi tiết/in phiếu thu. |
| Root cause | Frontend làm sau backend, chưa đủ. |
| User impact | Thao tác lặp, bế tắc. |
| Business impact | Giảm giá trị. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Bổ sung theo thứ tự ưu tiên của PO. |
| Phương án khác | Ghi rõ ngoài phạm vi pilot. |
| Dependencies | PO |
| Effort | L |
| Implementation risk | Thấp |
| Cách xác minh | Smoke từng chức năng. |
| Acceptance criteria | Mỗi chức năng hoặc có UI hoặc được ghi hoãn. |

### AUD-020 — Điều chỉnh điểm danh sau khi phát hành hóa đơn không báo cho ai

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Nghiệp vụ / Điểm danh, Hóa đơn |
| File, line | backend/src/main/java/com/classos/management/attendance/AttendanceService.java; frontend/src/features/management/finance/invoice-detail.tsx |
| Function / endpoint | adjust(); GET /invoices/{id}/recalculation (UI chỉ gọi cho DRAFT) |
| Evidence | adjust không chạm hóa đơn; UI không hiển thị chênh lệch cho hóa đơn ISSUED. AGENTS §5.3 bước 6 yêu cầu xử lý ảnh hưởng hóa đơn. |
| Hiện tại | Chênh lệch âm thầm. |
| Mong đợi | Cảnh báo hóa đơn lệch và gợi ý điều chỉnh. |
| Root cause | Chưa nối hai luồng. |
| User impact | Tính sai tiền. |
| Business impact | Tranh chấp. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Hiển thị recalculation difference ở hóa đơn đã phát hành; trả cảnh báo khi adjust. |
| Phương án khác | Báo cáo hóa đơn lệch. |
| Dependencies | Không |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | IT + component test. |
| Acceptance criteria | Người lập hóa đơn thấy chênh lệch sau điều chỉnh. |

### AUD-021 — Học phí COURSE/PACKAGE không bao giờ được tính nếu bỏ lỡ kỳ bắt đầu

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | HIGH_CONFIDENCE |
| Verification status | Đọc mã; chưa tái hiện |
| Category / Feature | Nghiệp vụ / Học phí trọn khóa/gói |
| File, line | backend/src/main/java/com/classos/management/invoice/InvoiceCalculator.java:26,98-111 |
| Function / endpoint | calculate() |
| Evidence | Chỉ tính khi effective_from thuộc kỳ đang lập; không có cảnh báo ở kỳ sau. |
| Hiện tại | Mất doanh thu âm thầm. |
| Mong đợi | Cảnh báo khoản một lần chưa từng lập hóa đơn. |
| Root cause | Thiết kế theo kỳ. |
| User impact | — |
| Business impact | Thất thu. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Cảnh báo/tính bù nếu chưa có dòng nào cho ghi danh+chính sách. |
| Phương án khác | Ẩn hai loại này trong pilot (pilot chốt theo buổi). |
| Dependencies | PO |
| Effort | M |
| Implementation risk | Trung bình (tránh tính hai lần) |
| Cách xác minh | IT. |
| Acceptance criteria | Khoản một lần được lập đúng một lần dù bỏ kỳ. |

### AUD-022 — migrate-tenants bỏ qua tenant SUSPENDED; tenant migration lỗi vẫn ACTIVE

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Database / Vận hành / Migration tenant |
| File, line | backend/src/main/java/com/classos/platform/provisioning/TenantMigrationService.java:41-55 |
| Function / endpoint | migrateAllActive() |
| Evidence | Chỉ liệt kê ACTIVE; lỗi chỉ ghi log. Reactivate không chạy migration. AGENTS §6.4 yêu cầu chặn tenant bị ảnh hưởng. |
| Hiện tại | Tenant được mở lại chạy trên schema cũ. |
| Mong đợi | Migrate cả SUSPENDED; ghi version; chặn tenant lệch. |
| Root cause | Không lưu version theo tenant. |
| User impact | Lỗi 500 sau nâng cấp. |
| Business impact | — |
| Technical impact | Schema lệch. |
| Security impact | — |
| Giải pháp | Bao gồm SUSPENDED/FAILED-migration, bảng trạng thái migration, kiểm tra khi reactivate. |
| Phương án khác | Runbook thủ công. |
| Dependencies | Migration platform mới |
| Effort | M |
| Implementation risk | Trung bình |
| Cách xác minh | IT. |
| Acceptance criteria | Không tenant nào phục vụ với schema chưa đạt version yêu cầu. |

### AUD-023 — Thiếu audit cho nhiều hành động và đăng nhập; không có API/màn hình xem audit

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | grep audit.record |
| Category / Feature | Security / Admin / Audit |
| File, line | backend/src/main/java/com/classos/management/{enrollment,schedule,classroom,guardian,student}/*Service.java |
| Function / endpoint | — |
| Evidence | EnrollmentService, ClassSessionService, ClassroomService, Guardian*Service, TeacherService không gọi audit; StudentService không audit tạo/sửa/lưu trữ; AuditAction không có login. Không controller đọc audit_events. (Cấp/thu hồi membership có audit.) |
| Hiện tại | Không truy được ai kết thúc ghi danh/hủy buổi (ảnh hưởng tiền). |
| Mong đợi | Audit hành động ảnh hưởng tiền, quyền, PII; có cách tra cứu. |
| Root cause | Audit chỉ làm cho tài chính. |
| User impact | Tranh chấp không phân xử được. |
| Business impact | — |
| Technical impact | — |
| Security impact | Không phát hiện tấn công đăng nhập. |
| Giải pháp | Thêm audit trong cùng transaction; ghi sự kiện đăng nhập; API đọc có phân quyền. |
| Phương án khác | Truy vấn DB theo runbook. |
| Dependencies | Không |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | IT. |
| Acceptance criteria | Mọi hành động trong danh sách duyệt có bản ghi. |

### AUD-024 — Một người không thể vừa là nhân sự vừa là phụ huynh của cùng trung tâm

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Nghiệp vụ / Membership |
| File, line | backend/src/main/java/com/classos/identity/membership/MembershipService.java:72-76; GuardianAccountService.java:74 |
| Function / endpoint | grant() |
| Evidence | Thành viên ACTIVE bị 409 'đã là thành viên'; cấp tài khoản phụ huynh luôn đi qua grant(). |
| Hiện tại | Giáo viên có con học tại trung tâm không xem được cổng phụ huynh. |
| Mong đợi | Thêm role GUARDIAN vào membership sẵn có (BR-002). |
| Root cause | grant() coi membership là một lần. |
| User impact | Phải dùng tài khoản thứ hai. |
| Business impact | — |
| Technical impact | replaceRoles từ màn nhân sự có thể làm mất role GUARDIAN (suy ra, chưa tái hiện). |
| Security impact | — |
| Giải pháp | Cộng/trừ role thay vì tạo/thu hồi cả membership. |
| Phương án khác | Ghi là giới hạn pilot. |
| Dependencies | Không |
| Effort | M |
| Implementation risk | Trung bình |
| Cách xác minh | IT. |
| Acceptance criteria | Một tài khoản giữ TEACHER và GUARDIAN; thu hồi một vai không mất vai kia. |

### AUD-025 — Tạo tổ chức mới phải chạy CLI trên máy chủ để tạo tài khoản chủ

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã + README |
| Category / Feature | Admin / Onboarding |
| File, line | backend/src/main/java/com/classos/identity/account/CreateUserRunner.java; TenantRegistrar.register() |
| Function / endpoint | profile create-user |
| Evidence | TenantRegistrar chỉ nhận tài khoản đã tồn tại; Admin Portal không tạo được user; cần worker chạy riêng để tenant ACTIVE. |
| Hiện tại | Vận hành cần shell và credential DB. |
| Mong đợi | Platform admin tạo/mời chủ ngay trên UI. |
| Root cause | Quyết định pilot Q7. |
| User impact | — |
| Business impact | Không mở rộng được. |
| Technical impact | — |
| Security impact | Nhiều người cần quyền máy chủ. |
| Giải pháp | API tạo tài khoản chủ (mật khẩu tạm, bắt đổi). |
| Phương án khác | Giữ CLI cho 3-5 khách pilot. |
| Dependencies | AUD-007 |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | IT + smoke. |
| Acceptance criteria | Onboard một trung tâm không cần shell. |

### AUD-026 — Trang HTML frontend không có CSP, X-Frame-Options, nosniff, Referrer-Policy; lộ X-Powered-By

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P2 |
| Confidence | CONFIRMED |
| Verification status | curl -D trên dev server local |
| Category / Feature | Security / Frontend hosting |
| File, line | frontend/next.config.ts |
| Function / endpoint | headers() chưa khai báo |
| Evidence | GET /login: chỉ Cache-Control, X-Powered-By: Next.js. API backend có nosniff và X-Frame-Options DENY. |
| Hiện tại | Trang có thể bị nhúng khung. |
| Mong đợi | Bộ header chuẩn. |
| Root cause | Chưa cấu hình. |
| User impact | — |
| Business impact | — |
| Technical impact | — |
| Security impact | Clickjacking (giảm nhẹ nhờ SameSite=Lax), thiếu lớp phòng XSS. |
| Giải pháp | headers() trong next.config hoặc ở reverse proxy. |
| Phương án khác | — |
| Dependencies | — |
| Effort | S |
| Implementation risk | CSP có thể chặn tài nguyên |
| Cách xác minh | curl -I; kiểm tra console. |
| Acceptance criteria | Header có trên mọi trang, không lỗi CSP. |

### AUD-027 — README, PROGRESS (đầu trang), TEST_PLAN, AGENTS §7 lỗi thời; SECURITY và OPS_RUNBOOK có câu sai

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P2 |
| Confidence | CONFIRMED |
| Verification status | Đối chiếu tài liệu với mã |
| Category / Feature | Documentation / docs |
| File, line | README.md; docs/PROGRESS.md:3-4; docs/TEST_PLAN.md; docs/SECURITY.md; docs/OPS_RUNBOOK.md §5 |
| Function / endpoint | — |
| Evidence | README: 'chưa có API nghiệp vụ, chưa có frontend'; TEST_PLAN: FIN-*, SEC-005, OPS-001 'chưa'; SECURITY ghi 'chính sách độ dài/độ mạnh' (chỉ có độ dài); RUNBOOK ghi tenant migration lỗi 'ở trạng thái lỗi' (mã không đổi trạng thái). |
| Hiện tại | Người mới và agent AI bị dẫn sai. |
| Mong đợi | Một nguồn trạng thái đúng. |
| Root cause | Chỉ nối thêm vào PROGRESS. |
| User impact | — |
| Business impact | — |
| Technical impact | Quyết định dựa trên thông tin cũ. |
| Security impact | Đánh giá sai mức bảo vệ. |
| Giải pháp | Cập nhật. |
| Phương án khác | Tự sinh bảng trạng thái. |
| Dependencies | — |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Rà lại. |
| Acceptance criteria | Không còn câu mâu thuẫn với mã. |

### AUD-028 — Component giao diện viết thành các dòng cực dài (tới 3.758 ký tự), lặp mẫu tải dữ liệu

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | MEDIUM / P3 |
| Confidence | CONFIRMED |
| Verification status | Đo độ dài dòng |
| Category / Feature | Maintainability / Frontend |
| File, line | frontend/src/features/management/finance/payments.tsx; students/student-detail.tsx; classes/class-detail.tsx |
| Function / endpoint | — |
| Evidence | Dòng dài nhất 3758/2068/1904 ký tự; mẫu setTimeout + getSelectedTenantId + try/catch lặp ở hầu hết màn. |
| Hiện tại | Khó đọc, review, xung đột merge. |
| Mong đợi | Formatter bắt buộc, hook dùng chung. |
| Root cause | Không có Prettier/quy tắc. |
| User impact | — |
| Business impact | Chậm sửa lỗi. |
| Technical impact | Lỗi như AUD-001 khó thấy khi review. |
| Security impact | — |
| Giải pháp | Prettier (dependency mới, cần duyệt) + hook useTenantResource, tách dần khi sửa. |
| Phương án khác | Format bằng IDE. |
| Dependencies | Duyệt dependency |
| Effort | M |
| Implementation risk | Diff lớn |
| Cách xác minh | lint/test/build. |
| Acceptance criteria | Không dòng > 160 ký tự ở tệp đã chạm. |

### AUD-029 — Lỗi của một thao tác thay cả trang chi tiết; nút hiện bất kể quyền

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P2 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | UX / Chi tiết hóa đơn và các màn quản lý |
| File, line | frontend/src/features/management/finance/invoice-detail.tsx:37; payments.tsx; class-detail.tsx |
| Function / endpoint | if (!invoice \|\| error) |
| Evidence | Điều chỉnh/phát hành lỗi → toàn trang chỉ còn thông báo, mất nút quay lại; MANAGER thấy form ghi phiếu thu dù không có payment.record. |
| Hiện tại | Phải tải lại; bấm rồi mới biết không có quyền. |
| Mong đợi | Lỗi tại chỗ; ẩn nút theo quyền. |
| Root cause | Chung biến error; không dùng permission. |
| User impact | Bối rối. |
| Business impact | — |
| Technical impact | — |
| Security impact | Backend vẫn chặn. |
| Giải pháp | Tách lỗi tải và lỗi thao tác; hook usePermission. |
| Phương án khác | — |
| Dependencies | — |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Component test. |
| Acceptance criteria | Trang giữ nguyên khi thao tác lỗi. |

### AUD-030 — Phiên 30 ngày không hoạt động / 90 ngày tuyệt đối; phiên hết hạn không được dọn

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P3 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Security / Phiên |
| File, line | backend/src/main/java/com/classos/identity/account/AuthProperties.java:17-18 |
| Function / endpoint | — |
| Evidence | Không có job xóa platform.sessions; cùng thời hạn cho platform admin. |
| Hiện tại | Bảng tăng mãi; cookie bị đánh cắp sống lâu. |
| Mong đợi | Thời hạn theo rủi ro vai trò; dọn định kỳ. |
| Root cause | Mặc định tiện dụng. |
| User impact | — |
| Business impact | — |
| Technical impact | Phình bảng. |
| Security impact | Cửa sổ lạm dụng dài. |
| Giải pháp | Rút ngắn cho admin/kế toán, job dọn. |
| Phương án khác | Cấu hình môi trường. |
| Dependencies | PO |
| Effort | S |
| Implementation risk | Người dùng phải đăng nhập lại |
| Cách xác minh | IT. |
| Acceptance criteria | Phiên hết hạn bị xóa. |

### AUD-031 — Chính sách mật khẩu chỉ kiểm độ dài 8; khóa 15 phút có thể bị lợi dụng để khóa người khác

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P3 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã |
| Category / Feature | Security / Mật khẩu |
| File, line | backend/src/main/java/com/classos/identity/account/PasswordPolicy.java:15-30 |
| Function / endpoint | — |
| Evidence | Không chặn mật khẩu phổ biến; 5 lần sai khóa tài khoản biết trước định danh. |
| Hiện tại | Mật khẩu yếu được chấp nhận. |
| Mong đợi | Chặn danh sách phổ biến; khóa tăng dần theo cả IP. |
| Root cause | Mức MVP. |
| User impact | Bị khóa oan. |
| Business impact | — |
| Technical impact | — |
| Security impact | Credential stuffing. |
| Giải pháp | Danh sách mật khẩu cấm cục bộ; MFA cho vai trò tài chính. |
| Phương án khác | — |
| Dependencies | — |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Unit test. |
| Acceptance criteria | Mật khẩu phổ biến bị từ chối. |

### AUD-032 — Data scope hợp nhất giữa các role: TEACHER kiêm ACCOUNTANT điểm danh được mọi lớp

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P3 |
| Confidence | CONFIRMED |
| Verification status | Đọc mã; cần PO xác nhận có mong muốn không |
| Category / Feature | Authorization / RBAC |
| File, line | backend/src/main/java/com/classos/identity/membership/AccessService.java:49-54 |
| Function / endpoint | loadTenantAccess() |
| Evidence | dataScopes là hợp của mọi role, không gắn theo permission. |
| Hiện tại | Quyền rộng hơn tổng từng vai. |
| Mong đợi | Scope theo từng permission, hoặc ghi nhận là chủ ý. |
| Root cause | Mô hình đơn giản. |
| User impact | — |
| Business impact | — |
| Technical impact | — |
| Security impact | Vượt phạm vi nhẹ. |
| Giải pháp | Tính scope theo role cấp permission. |
| Phương án khác | Ghi vào ADR. |
| Dependencies | PO |
| Effort | M |
| Implementation risk | Trung bình |
| Cách xác minh | RbacMatrixIT. |
| Acceptance criteria | Hành vi khớp quyết định được ghi. |

### AUD-033 — Vấn đề UX nhỏ: tràn ngang 6px ở 320px, nhập liệu bằng window.prompt, bỏ qua returnTo, quét camera phụ thuộc BarcodeDetector, hiện mã kỹ thuật

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P3 |
| Confidence | CONFIRMED |
| Verification status | Playwright (320px) + đọc mã |
| Category / Feature | UX / Accessibility / Toàn frontend |
| File, line | class-detail.tsx; portal-guard.tsx:24; attendance/qr-scanner.ts |
| Function / endpoint | — |
| Evidence | 11/26 màn tràn 6px ở 320px; ngày kết thúc ghi danh phải gõ YYYY-MM-DD trong hộp prompt; login không đọc returnTo; kỳ hiển thị '2026-11'. |
| Hiện tại | Thao tác thô. |
| Mong đợi | Dialog có date picker; quay lại đúng trang. |
| Root cause | Làm nhanh. |
| User impact | Khó dùng trên điện thoại. |
| Business impact | — |
| Technical impact | — |
| Security impact | Nếu đọc returnTo phải chỉ nhận đường dẫn nội bộ. |
| Giải pháp | Dialog dùng chung; sửa CSS 320px. |
| Phương án khác | — |
| Dependencies | — |
| Effort | M |
| Implementation risk | Thấp |
| Cách xác minh | Playwright viewport. |
| Acceptance criteria | Không tràn ở 320px; không còn window.prompt. |

### AUD-034 — Route /manage/[section] và ComingSoon là mã chết

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | INFORMATIONAL / P4 |
| Confidence | CONFIRMED |
| Verification status | Đọc cấu trúc route |
| Category / Feature | Code quality / Frontend |
| File, line | frontend/src/app/(management)/manage/[section]/page.tsx:5-17 |
| Function / endpoint | — |
| Evidence | Bốn slug của nó đều đã có route tĩnh được ưu tiên. |
| Hiện tại | Mã thừa. |
| Mong đợi | Xóa. |
| Root cause | Sót từ TASK-013. |
| User impact | — |
| Business impact | — |
| Technical impact | Gây hiểu nhầm. |
| Security impact | — |
| Giải pháp | Xóa hai tệp. |
| Phương án khác | — |
| Dependencies | — |
| Effort | XS |
| Implementation risk | Thấp |
| Cách xác minh | next build. |
| Acceptance criteria | Build xanh sau khi xóa. |

### AUD-035 — Khả năng đua: vượt hạn mức học viên; điều chỉnh điểm danh song song với phát hành hóa đơn

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | LOW / P3 |
| Confidence | SUSPECTED |
| Verification status | Chỉ suy luận từ mã, chưa tái hiện |
| Category / Feature | Concurrency / Hạn mức gói; Điểm danh/Hóa đơn |
| File, line | StudentService.requireCapacity; AttendanceService; InvoiceService |
| Function / endpoint | — |
| Evidence | Đếm rồi chèn không khóa (mã tự ghi là hạn mức mềm); luồng điểm danh không khóa dòng học viên. |
| Hiện tại | Có thể lệch trong tình huống hiếm. |
| Mong đợi | Được kiểm bằng test đồng thời. |
| Root cause | — |
| User impact | — |
| Business impact | Nhỏ. |
| Technical impact | — |
| Security impact | — |
| Giải pháp | Viết test đồng thời trước khi quyết định. |
| Phương án khác | Chấp nhận. |
| Dependencies | — |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | IT đồng thời. |
| Acceptance criteria | Có kết luận bằng test. |

### AUD-036 — Chưa quét lỗ hổng dependency; Maven tra hai kho ngoài trả 401

| Trường | Nội dung |
| --- | --- |
| Severity / Priority | INFORMATIONAL / P2 |
| Confidence | NOT_VERIFIED |
| Verification status | Không chạy quét vì sẽ gửi danh sách dependency ra dịch vụ ngoài khi chưa được phép |
| Category / Feature | Supply chain / Dependency |
| File, line | backend/pom.xml; frontend/pnpm-lock.yaml |
| Function / endpoint | — |
| Evidence | Log verify: 401 từ maven.pkg.github.com/flyway và red-gate.pkgs.visualstudio.com. |
| Hiện tại | Không biết có CVE hay không. |
| Mong đợi | Quét tự động trong CI. |
| Root cause | Chưa có CI. |
| User impact | — |
| Business impact | — |
| Technical impact | — |
| Security impact | Chưa xác định. |
| Giải pháp | PO duyệt chạy pnpm audit / OWASP dependency-check; chặn kho thừa. |
| Phương án khác | Dependabot khi có remote. |
| Dependencies | AUD-004 |
| Effort | S |
| Implementation risk | Thấp |
| Cách xác minh | Báo cáo quét. |
| Acceptance criteria | Không còn CVE High chưa xử lý/chấp nhận. |
