# Platform Admin — Giai đoạn 0: hiện trạng và kế hoạch

2026-12-08 · Trạng thái: **PA-01 đến PA-05 đã commit**; database dev ở platform V015; làm tiếp từng bước theo §7 · Phần hiện trạng xét tại nhánh `feature/TASK-013-frontend`, commit `34adca3`

## 1. Hiện trạng

- Giao diện: 4 trang (trang chủ chỉ có một đường dẫn, danh sách tổ chức, tạo, chi tiết kèm thuê bao).
- API: 11 endpoint dưới `/api/v1/platform` (tổ chức 7, gói và thuê bao 4).
- Quyền: một vai `PLATFORM_ADMIN` với hai quyền `platform.tenant.read` và `platform.tenant.manage`. Cấp quản trị chỉ bằng lệnh (ADR-015, cố ý).
- Dữ liệu: `tenants`, `users`, `sessions`, `credentials`, `user_mfa`, `plans`, `subscriptions`, `provision_jobs`, `audit_events`. Không có bảng tiền thuê bao.
- Vận hành: worker tạo schema chạy riêng; migration tổ chức chạy bằng lệnh; sao lưu bằng script chạy tay.

**Mốc kiểm tra:** chạy ngày 2026-12-08 trên đúng mã của commit này (các commit sau chỉ gói lại và sửa tài liệu, không chạy lại): backend 211 unit + 371 integration, frontend lint, typecheck, 75 test, build — đều đạt. Giao diện Platform chỉ có test cho phần thuê bao. Không có bộ E2E.

## 2. Phân loại chức năng

KEEP giữ nguyên · FIX sửa · COMPLETE làm cho đủ · IMPLEMENT làm mới · DEFER để sau

| Chức năng | Loại | Ghi chú |
|---|---|---|
| Tạm khóa, mở lại, lưu trữ, lý do, audit | KEEP | Có test đồng thời |
| Tạo schema, thử lại an toàn | KEEP | |
| Đổi, hủy thuê bao trong chi tiết | FIX | Ghi nhầm là KEEP lúc đầu: `/auth/me` không trả quyền platform nên giao diện ẩn mọi nút ghi (tạo tổ chức, tạm khóa, thuê bao) kể cả với quản trị. Đã sửa trong PA-01 |
| Vô hiệu tài khoản có hiệu lực ngay | KEEP | Đăng nhập và phiên đã lọc `status = ACTIVE`, nhưng chưa có gì đặt `DISABLED` |
| Cổng vào `/platform` | FIX | Giao diện chỉ kiểm tra đã đăng nhập; người không có quyền vẫn thấy khung trang (API vẫn chặn) |
| MFA cho quản trị | FIX | `require-platform-mfa` mặc định tắt |
| Danh sách tổ chức | COMPLETE | Chỉ lọc trạng thái; thiếu tìm, sắp xếp, chủ, gói |
| Chi tiết tổ chức | COMPLETE | Thiếu tab, phiên bản dữ liệu, lịch sử; chưa sửa được tên |
| Đưa khách mới vào | IMPLEMENT | Chủ phải có sẵn tài khoản tạo bằng lệnh |
| Tài khoản: tìm, đặt lại, khóa, thu hồi phiên, gỡ MFA | IMPLEMENT | |
| Xem nhật ký | IMPLEMENT | Đã ghi, đã có quyền đọc ở DB, chưa có API |
| Dashboard | IMPLEMENT | |
| Danh sách thuê bao sắp hết hạn | IMPLEMENT | |
| Job tạo schema, phiên bản migration | IMPLEMENT (đợt vận hành) | |
| Tạo, sửa gói | DEFER | 4 gói cố định đủ cho giai đoạn đầu |
| Tiền thuê bao, MRR, ARR | DEFER | Không có dữ liệu để tính |
| Nhiều vai quản trị platform | DEFER | |
| Security Center, Settings, Backup, System Health trên màn hình | DEFER | Làm hạ tầng thật trước |

Mục DEFER **không** xuất hiện trên menu.

## 3. Kiểm lại các lỗi audit liên quan

| Lỗi | Kết quả kiểm trên mã hiện tại |
|---|---|
| AUD-007 vòng đời tài khoản | Còn. Nhân sự cũng chưa có màn đổi mật khẩu (chỉ Learning có) |
| AUD-022 migration | Còn. Chỉ chạy cho tổ chức ACTIVE, không lưu phiên bản; hôm nay một tổ chức lỗi migration vẫn ACTIVE |
| AUD-023 nhật ký | Còn. Không ghi đăng nhập, không có API đọc |
| AUD-025 tạo chủ bằng lệnh | Còn |
| AUD-030 phiên 30/90 ngày, không dọn | Còn |
| AUD-035 đua hạn mức học viên | Còn khả năng (đếm rồi mới thêm, không khóa); chưa tái hiện |
| AUD-009, 010, 011 hạ tầng | Còn. Chưa có remote, CI, Dockerfile, giám sát; sao lưu cùng máy |
| AUD-015 giới hạn đăng nhập sau proxy | Có tùy chọn tin `X-Forwarded-For`; chưa kiểm lại hành vi |
| AUD-016, 024, 032 | Thuộc phía trung tâm (`/manage`). Làm Platform **không** đóng được các lỗi này |

## 4. Việc theo thứ tự (phạm vi đề xuất)

| Mã | Việc | Phụ thuộc | Xong khi |
|---|---|---|---|
| PA-01 | Chặn cổng Platform theo quyền; bật bắt buộc MFA theo môi trường | — | Người không có quyền thấy trang "không có quyền"; quản trị chưa bật MFA bị chặn API |
| PA-02 | Link kích hoạt / đặt lại mật khẩu dùng một lần; đổi mật khẩu cho mọi tài khoản | — | Link hết hạn, dùng một lần, thu hồi phiên cũ; token chỉ lưu dạng băm; không ghi log |
| PA-03 | Thêm khách mới không cần lệnh; sửa tên và liên hệ; tìm và sắp xếp | PA-02 | Tạo → chủ đặt mật khẩu qua link → vào được tổ chức; gửi hai lần không tạo trùng |
| PA-04 | Quản lý tài khoản: tìm, khóa, mở, thu hồi phiên, cấp lại link, gỡ MFA | PA-02 | Khóa có hiệu lực ngay; không tự khóa mình, không khóa quản trị cuối; có audit |
| PA-05 | Nhật ký: API lọc, phân trang và màn xem; ghi thêm sự kiện đăng nhập | — | Không sửa, xóa được; không lộ mật khẩu, token |
| PA-06 | Dashboard và danh sách thuê bao sắp hết hạn | PA-03 | Mỗi số có định nghĩa và truy vấn thật; trên 100 bản ghi vẫn đúng |
| PA-07 | Job tạo schema, phiên bản migration, nhịp sống worker | — | Thấy được tổ chức lạc hậu hoặc lỗi; mở lại tổ chức phải kiểm phiên bản |

Dữ liệu: migration platform mới (token kích hoạt; thêm quyền `UPDATE` cho tên tổ chức và trạng thái tài khoản; cột liên hệ). Không sửa migration đã chạy. Quyền mới (`platform.user.manage`, `platform.audit.read`) kéo theo cập nhật `RbacMatrixIT`.

**Cách kiểm:** integration test trên PostgreSQL thật cho mọi API (gồm người ngoài và chủ tổ chức bị từ chối, yêu cầu đồng thời, trên 100 bản ghi); test component cho màn mới; `infra/ops/check.ps1` sau mỗi việc; kiểm trình duyệt thật bằng tay. Thêm bộ E2E tự động là dependency mới, cần duyệt riêng.

## 5. Cần Product Owner quyết

| # | Câu hỏi | Đề xuất |
|---|---|---|
| D1 | Phạm vi | PA-01 → PA-06, rồi PA-07. Không làm đủ 14 mục menu |
| D2 | Đưa chủ trung tâm vào bằng gì | Link dùng một lần, người vận hành chép gửi qua Zalo (chưa có email/SMS) |
| D3 | Vai quản trị platform | Giữ một vai, cấp bằng lệnh như ADR-015 |
| D4 | Kho mã từ xa riêng | Nên có trước khi làm tiếp: mã hiện chỉ nằm trên một máy |

[P1_CUSTOMERS.md](P1_CUSTOMERS.md) được thay bằng tài liệu này; khác biệt chính: dùng link kích hoạt thay cho mật khẩu tạm.

## 6. Tiến độ

| Mã | Trạng thái | Bằng chứng (2026-12-08) |
|---|---|---|
| PA-01 | Xong, đã commit | Giao diện đọc quyền từ `/auth/platform-access`; profile `prod` ép cookie Secure + MFA quản trị (`ProdProfileTest`); `platform-access.test.tsx` |
| PA-02 | Xong, đã commit | Migration platform V012; `PasswordLinkApiIT` (7 test), `LoginRateLimitIT`; `activate-form.test.tsx`, `owner-password-link.test.tsx` |
| PA-03 | Xong, đã commit | Migration platform V013; `TenantOnboardingIT` (7 test, gồm trọn đường tạo → đặt mật khẩu → vào tổ chức và gửi hai lần đồng thời); `tenant-onboarding.test.tsx` |
| PA-04 | Xong, đã commit | Migration platform V014; `AccountAdminIT` (7 test, gồm hai quản trị khóa nhau đồng thời); `account-admin.test.tsx` |
| PA-05 | Xong, đã commit | Migration platform V015; `AuditLogIT` (3 test); `audit-log.test.tsx` |

Kiểm tra thật: backend 212 unit + 378 integration, frontend lint, typecheck, 86 test, build đều đạt. Thử trình duyệt trên database tạm (đã xóa): quản trị tạo tổ chức → tạo link → chủ đặt mật khẩu → mật khẩu cũ bị từ chối, mật khẩu mới vào được; dùng lại link bị từ chối; chủ tổ chức mở `/platform` bị chặn. Chưa thử MFA quản trị trên trình duyệt với profile `prod`.

Lỗi audit: AUD-007 **mới một phần** (đặt lại mật khẩu cho chủ tổ chức; nhân sự đổi được mật khẩu; tìm, khóa tài khoản, thu hồi phiên là PA-04). Màn hình mới chỉ cấp link cho chủ tổ chức. AUD-025 chưa đóng (PA-03).

**PA-03 (2026-12-08):** backend 212 unit + 385 integration, frontend lint, typecheck, 90 test, build đều đạt; bản dev chạy cùng worker tạo schema. Màn PA-03 chưa được bấm thử trên trình duyệt. Liên hệ của tổ chức gồm người, điện thoại, email (đều không bắt buộc) — chọn tạm, chờ Product Owner xác nhận. AUD-025 đóng được phần tạo chủ không cần lệnh; tạo **quản trị platform** vẫn bằng lệnh theo ADR-015.

**PA-04 (2026-12-08):** backend 212 unit + 392 integration, frontend lint, typecheck, 94 test, build đều đạt; bản dev đã chạy ở V014, thử đọc danh sách và chi tiết tài khoản qua API đạt. Màn PA-04 chưa được bấm thử trên trình duyệt và chưa thử thao tác ghi trên dữ liệu dev. Một khẳng định của `IdentityMigrationIT` đổi có chủ đích: vai platform nay sửa được cột `status` của người dùng. AUD-007: đã có tìm, khóa, mở, thu hồi phiên, đặt lại mật khẩu, gỡ MFA; còn thiếu thông báo cho chủ tài khoản, tự khôi phục qua email/SMS và khôi phục quản trị duy nhất. Rủi ro mới xem SECURITY.md.

**PA-05 (2026-12-08):** backend 212 unit + 395 integration, frontend lint, typecheck, 96 test, build đều đạt; bản dev chạy ở V015, đọc nhật ký qua API đạt. Màn Nhật ký chưa được bấm thử trên trình duyệt. `TenantAdminIT` đổi có chủ đích: đếm nhật ký không tính sự kiện đăng nhập, danh sách quyền quản trị thêm `platform.audit.read`. AUD-023: đã ghi đăng nhập và có API, màn xem cho nhật ký platform; còn thiếu IP/thiết bị, thời hạn lưu và màn xem nhật ký trong từng tổ chức.

## 7. Menu quản trị (Product Owner đưa ngày 2026-12-08), làm từng bước

Mục chỉ lên menu khi đã dùng được.

| Bước | Việc | Trạng thái |
|---|---|---|
| 1 | Chốt PA-05 (Nhật ký) | Xong |
| 2 | Xếp menu theo nhóm: Tổng quan, Kinh doanh, Quản trị, Hệ thống | Xong, đã commit (2026-12-08: frontend 97 test, build đạt; xem 4 màn trên trình duyệt). Cổng quản trị gọi tenant là "trung tâm" |
| 3 | Gói dịch vụ (chỉ xem) | Xong, đã commit (2026-12-08: frontend 98 test, build đạt; xem trên trình duyệt) |
| 4 | Đăng ký gói: danh sách thuê bao, lọc sắp hết hạn (còn ≤ 14 ngày) | Xong, đã commit (2026-12-08: backend 212 unit + 396 integration, frontend 99 test, build đạt; bản dev đã build lại, xem trên trình duyệt) |
| 5 | Dashboard (cùng bước 4 là PA-06) | Xong, đã commit (2026-12-08: backend 212 unit + 397 integration, frontend 100 test, build đạt; bản dev đã build lại, số trên Dashboard khớp danh sách đã lọc) |
| 6 | System Health và Database (PA-07) | Xong, đã commit (2026-12-08: backend 212 unit + 404 integration, frontend 103 test, build đạt; bản dev đã lên V016, xem hai màn trên trình duyệt; chưa thử nút Thử lại và việc chặn mở lại trên dữ liệu dev) |
| 7 | Phân quyền: trình thiết kế trước khi code | Đợt 1 xong, đã commit (2026-12-08: backend 212 unit + 407 integration, frontend 104 test, build đạt; bản dev đã chạy, xem màn trên trình duyệt). Đợt 2 (vai tự tạo) để sau |
| 8 | Thanh toán: ghi thu và gia hạn gói | Xong, đã commit (2026-12-08). Trên bản dev mới xem màn và xem trước, chưa ghi khoản thu nào |
| 9 | Cài đặt: gói và dùng thử | Xong, đã commit (2026-12-08). Trên bản dev mới xem màn, chưa sửa giá trị nào |
| 10 | Backup: có nút sao lưu trên web (ADR-023) | Xong, đã commit (2026-12-08). Bản dev: sao lưu từ web thành công và khôi phục thử đạt |
| 11 | Hỗ trợ: sổ hỗ trợ nội bộ | Xong, đã commit (2026-12-08). Trên bản dev mới xem màn, chưa ghi yêu cầu nào |

Bốn mục 8–11 được Product Owner chọn phương án ngày 2026-12-08.

## 8. Phân quyền (2026-12-08): Product Owner chọn làm phần Admin Portal trước (đợt 1); đợt 2 chưa duyệt

**Hiện trạng:** 5 vai trò tổ chức (OWNER, MANAGER, TEACHER, ACCOUNTANT, GUARDIAN) và 1 vai platform; ma trận quyền nằm trong DB, runtime chỉ đọc, đổi bằng migration và được `RbacMatrixIT` khóa (ADR-010). Chưa có vai trò tự tạo.

**Tồn tại cần sửa (đọc từ mã, chưa có test chứng minh):** quyền và phạm vi dữ liệu của nhiều vai được gộp rời nhau. Người vừa TEACHER vừa ACCOUNTANT nhận phạm vi toàn tổ chức từ ACCOUNTANT và quyền `attendance.write` từ TEACHER, nên điểm danh được mọi lớp. Cách sửa: phạm vi dữ liệu của một thao tác chỉ lấy từ các vai có cấp đúng quyền đang kiểm.

| Phương án | Nội dung | Đánh giá |
|---|---|---|
| A. Vai cho nhân sự ClassOS | Admin Portal gán vai "toàn quyền / hỗ trợ / kinh doanh" | Chưa cần khi chỉ có một người vận hành; mở đường cấp quyền quản trị từ giao diện (hiện chỉ cấp bằng lệnh, ADR-015) |
| **B. Vai trò riêng của từng trung tâm (đề xuất)** | Chủ trung tâm tự tạo vai và tích chọn quyền trong Management Portal; Admin Portal chỉ xem ma trận hệ thống | Linh hoạt đúng chỗ khách cần; sai chỉ ảnh hưởng một trung tâm |
| C. Quản trị ClassOS tích chọn ma trận chung | Sửa một ô là đổi cho mọi trung tâm | Không đề xuất: rủi ro lan rộng, mất khóa ma trận bằng test |

**Phương án B:**
- Đợt 1: sửa phạm vi theo quyền; màn "Phân quyền" chỉ xem ở Admin Portal (vai × quyền). Không cần migration.
- Đợt 2: vai trò tự tạo. Bảng platform mới `tenant_roles`, `tenant_role_permissions`, `membership_tenant_roles`; khóa ngoại kép theo `tenant_id` để không gán được vai của trung tâm khác. Bảng vai hệ thống giữ nguyên chỉ đọc.
- Vai tự tạo luôn có phạm vi toàn trung tâm; người chỉ dạy lớp được giao dùng vai TEACHER có sẵn.
- Bốn quyền không cho tích: `membership.manage`, `settings.manage`, `data.export`, `parent.read`. Còn 21 quyền tích được; tích quyền ghi tự kèm quyền xem.
- Chỉ OWNER tạo, sửa, gán; mỗi thay đổi có audit; hiệu lực ngay ở request kế tiếp; chỉ xóa vai không còn ai dùng.
- Kiểm thử bắt buộc: không gán chéo trung tâm, không tự nâng quyền, bốn quyền khóa bị từ chối ở API, vai hệ thống không đổi.

## 9. Nghiệp vụ trên Admin Portal và nền tảng kỹ thuật (2026-12-08)

Product Owner nhận xét Admin Portal "chỉ hiển thị", chọn cả bốn gói và yêu cầu nền tảng kỹ thuật.

| Việc | Nội dung |
|---|---|
| Thu phí, chăm hạn | Dashboard nêu việc cần xử lý và trung tâm hết hạn; ghi thu, gia hạn dùng thử, soạn tin nhắc phí kèm VietQR |
| Nút trên danh sách | Trung tâm (ghi thu, tạm khóa/mở), Đăng ký gói, Tài khoản (khóa, mở, đăng xuất) |
| Quản lý người dùng | Tạo tài khoản, thêm/gỡ chủ và quản trị (ADR-025) |
| Doanh thu | Theo tháng và theo gói, tải CSV, dẫn tới danh sách hết hạn |
| Nền tảng kỹ thuật | Bắt lỗi tập trung, log có ngữ cảnh, Developer Console, System Health mở rộng (ADR-024) |

Lỗi audit: AUD-035 giữ nguyên là **hạn mức mềm** đã ghi trong mã (hai yêu cầu đồng thời sát ngưỡng có thể vượt vài học viên). AUD-007, AUD-015 chưa đóng. Việc thêm quản trị trên web thay phần "cấp bằng lệnh" ở D3.

## 10. Đợt 1 giao diện và hồ sơ trung tâm (2026-12-08, Product Owner duyệt)

| Việc | Nội dung |
|---|---|
| Ngăn trượt | Xem nhanh trung tâm, ghi thu, nhắc phí, tạo tài khoản, thêm chủ, ghi yêu cầu hỗ trợ |
| Hộp xác nhận | Tạm khóa/mở/lưu trữ, khóa tài khoản, gỡ chủ, gỡ quản trị, hủy khoản thu |
| Thông báo góc màn hình | Báo việc đã xong |
| Hồ sơ trung tâm theo tab | Tổng quan, Gói và thu phí, Người dùng, Chăm sóc, Nhật ký |
| Chăm sóc khách | Ghi chú, hẹn gọi lại; việc đến hẹn hiện trên Dashboard (platform `V023`) |
| Mức dùng | Học viên so với hạn mức, số người có quyền vào, lần đăng nhập gần nhất (ADR-026) |

## 11. Đợt 2 (2026-12-08, Product Owner duyệt)

| Việc | Nội dung |
|---|---|
| Phiếu thu | Mỗi khoản thu mở được phiếu để in; ghi rõ không phải hóa đơn điện tử; phiếu đã hủy được đánh dấu. Mã phiếu suy từ mã khoản thu, không phải số chứng từ liên tục |
| Xuất CSV | Khoản thu (theo bộ lọc) và danh sách trung tâm kèm liên hệ; tối đa 5000 dòng; mỗi lần xuất ghi nhật ký |
| Thông báo đến trung tâm | Gửi mọi trung tâm hoặc một trung tâm; cho mọi nhân sự hoặc chỉ chủ và quản lý; hiện trong Management Portal theo khoảng ngày; gỡ được |
| Gói dịch vụ | Thêm, đổi tên, sửa giá và hạn mức, ngừng bán / bán lại (trang Gói dịch vụ, chuyển khỏi Cài đặt) |
| Giảm giá | Nhập phần trăm khi ghi thu; khoản thu lưu giá niêm yết lúc đó (platform `V024`) |
| Tìm nhanh | Ctrl+K: trang, trung tâm, tài khoản |
| Việc còn lại của đợt 1 | Đổi gói, ngừng thuê bao, thêm ngày thử dùng hộp xác nhận của ứng dụng; danh sách trung tâm trên điện thoại có "Xem nhanh" |

Đợt 3 (nhiều vai quản trị, tự đăng ký, email) **chưa duyệt**. Chưa làm: gửi thông báo qua email/SMS, mã giảm giá, số phiếu thu liên tục, xuất Excel.

## 12. Làm lại bố cục hai cổng (2026-12-08, Product Owner duyệt: "cả hai", giữ màu và khung)

| Cổng | Việc |
|---|---|
| Trung tâm | Tổng quan có việc cần làm, buổi hôm nay, học phí đã thu 6 tháng, nợ nhiều nhất. Lớp có sĩ số, giáo viên, buổi tiếp theo, buổi chưa chốt, nút điểm danh. Học viên có lớp, phụ huynh, còn nợ. Công nợ có "Nhắc phí" (soạn tin để sao chép, không tự gửi) và "Thu tiền" chọn sẵn học viên. Lập hóa đơn nháp theo lớp |
| Quản trị | Tổng quan có tiền đã thu và biểu đồ; trung tâm và đăng ký gói lọc bằng tab có số đếm; mỗi dòng một nút chính và menu ⋯; nhóm menu mở sẵn (ban đầu "Hệ thống" đóng sẵn, bỏ vì tự đóng lại khi chuyển trang) |

Chưa làm: ước tính tiền sắp thu (Tổng quan chỉ đếm trung tâm cần gia hạn), gửi tin nhắc qua SMS/Zalo, làm lại các màn kỹ thuật.

## 13. Hai bảng phân quyền (2026-12-08, Product Owner duyệt; thay §8)

| | Bảng ClassOS | Bảng trung tâm |
|---|---|---|
| Ở đâu | Admin Portal, Phân quyền | Cổng quản lý, Nhân sự, tab Phân quyền |
| Ai tích | Người Toàn quyền | Chủ trung tâm |
| Áp dụng cho | Nhân viên ClassOS | Nhân sự của trung tâm đó |
| Cột | Toàn quyền (khóa), vai tự thêm | Chủ (khóa), Quản lý, Giáo viên, Kế toán, vai tự thêm |

- Thêm hoặc gỡ người Toàn quyền vẫn ở màn Tài khoản (có sẵn từ trước, nhập lại mật khẩu), nay cần `platform.access.manage`. Màn Phân quyền chỉ gán vai tự thêm.
- Nhân viên ClassOS dùng tài khoản riêng, không thuộc trung tâm nào. Gỡ hết vai thì bị đăng xuất.
- Menu và tìm nhanh của Admin Portal chỉ hiện trang tài khoản dùng được.
- Thêm vai được ở cả hai tab; chưa có vai nào thì tab Nhân viên hiện nút "Tạo vai" thay cho nút "Thêm nhân viên".
- Quy tắc và giới hạn: ADR-028.
- Hạn chế: nhân viên mới làm mất link đặt mật khẩu thì phải gỡ vai, cấp link ở màn Tài khoản, rồi gán lại.

## 14. Bốn chức năng vận hành khách hàng (2026-12-08, Product Owner duyệt)

| Việc | Ở đâu | Nội dung |
|---|---|---|
| Tài khoản trong trung tâm | Hồ sơ trung tâm, tab Người dùng | Mọi tài khoản đăng nhập (nhân sự, phụ huynh): email/SĐT, vai, trạng thái, lần vào gần nhất. Cấp link mật khẩu, khóa/mở, đăng xuất, gỡ xác thực hai lớp tại chỗ. Thêm và gỡ nhân sự (Quản lý, Giáo viên, Kế toán), nhập lại mật khẩu. Không ai xem được mật khẩu; không có đăng nhập thay |
| Sức khỏe khách hàng | Menu cùng tên | Mỗi trung tâm đang hoạt động: học viên, lớp, buổi đã điểm danh 30 ngày, hóa đơn phát hành 60 ngày, nhân sự đăng nhập gần nhất, liên hệ. Tình trạng theo thứ tự: không đọc được, chưa đăng nhập, chưa nhập lớp/học viên, bỏ dùng hơn 14 ngày, chưa điểm danh, chưa thu phí qua ClassOS, đang dùng tốt. Tối đa 200 trung tâm |
| Thu gia hạn | Menu cùng tên | Gói sắp hoặc đã hết hạn, số dự kiến thu theo 1/3/6/12 tháng (giá niêm yết, chưa giảm giá), tin soạn sẵn, đánh dấu đã nhắc rồi sang trung tâm kế, ghi thu tại chỗ. Dấu đã nhắc gắn với kỳ hạn: gia hạn xong thì hết (platform `V026`) |
| Đăng ký chờ duyệt | Trang công khai `/register` (link ở trang đăng nhập cổng trung tâm) và menu cùng tên | Trung tâm để lại tên, người liên hệ, số di động. Duyệt thì tạo trung tâm dùng thử và tài khoản chủ trong cùng một giao dịch; từ chối có mã lý do. Không gửi email hay tin nhắn (platform `V027`) |

- Một số điện thoại hoặc email là một tài khoản. Gõ trúng tài khoản có sẵn khi tạo trung tâm, duyệt đăng ký, thêm chủ hoặc nhân sự thì phải tích "Dùng tài khoản này"; một người vẫn làm chủ nhiều trung tâm được (BR-002).
- Ngưỡng 30/60/14 ngày do trợ lý chọn, sửa trong `CareService` và `CustomerStage`.
- Endpoint công khai: CSRF, giới hạn theo IP chung với đăng nhập, tối đa 200 đăng ký đang chờ, một số điện thoại một đăng ký đang chờ, trả lời như nhau dù số đã đăng ký hay chưa.
- Chưa làm: gửi tin tự động, xác minh số điện thoại (OTP), CAPTCHA, thời hạn xóa đăng ký đã xử lý.

## 15. Giao diện nhiều lớp và nút biểu tượng (2026-12-09, Product Owner duyệt; cả ba cổng)

| Việc | Nội dung |
|---|---|
| Ngăn chồng lớp | Bấm một dòng thì chi tiết trượt ra trên danh sách; thêm, sửa, xác nhận mở thêm một lớp; Esc đóng lớp trên cùng. Ctrl hoặc ⌘ bấm vào tên vẫn mở trang riêng, trong ngăn có nút "Mở trang riêng" |
| Nút | Thao tác phụ (sửa, xóa, gỡ, khóa, tải, chép, nhắc phí) là biểu tượng, rê chuột hiện tên. Nút chính giữ chữ kèm biểu tượng |
| Hộp hỏi lại | Thay hết hộp `confirm`/`prompt` của trình duyệt |
| Bỏ | "Xem nhanh" trung tâm (§10, §11): bấm dòng mở thẳng hồ sơ đầy đủ trong ngăn |
| Đổi luồng | Duyệt đăng ký mở ngăn trung tâm vừa tạo thay vì chuyển trang. "Thu tiền" mở ngăn tại chỗ. Cổng phụ huynh: bấm tên con mở ngăn có tab Lịch học, Chuyên cần, Hóa đơn, Thanh toán |

Điểm danh và nhập CSV vẫn là trang riêng (nhiều bước, đóng nhầm sẽ mất dữ liệu đang nhập).
