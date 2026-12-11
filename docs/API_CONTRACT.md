# ClassOS — Hợp đồng API đã triển khai (cho frontend)

Cập nhật theo từng task backend. Nguồn chân lý là mã backend + test `*IT`; file này là bản tóm tắt để Codex/frontend dựng giao diện. Chưa thay thế `openapi.yaml` (sẽ sinh bằng SpringDoc ở TASK-026).

## Quy ước chung
- Cùng origin qua proxy `/api/*`. JSON `camelCase`. Mọi lỗi là Problem Details (RFC 9457) có `code` (ổn định), `title`, `detail`, `traceId`.
- Phiên bằng cookie HttpOnly. Mọi request ghi (POST/PUT/PATCH/DELETE) gửi header `X-XSRF-TOKEN` bằng giá trị cookie `XSRF-TOKEN` (lấy bằng `GET /api/v1/auth/csrf`).
- Chưa đăng nhập: 401 `UNAUTHENTICATED`. Không phải thành viên tổ chức hoặc tổ chức không tồn tại: 404. Tổ chức bị khóa: 403 `TENANT_UNAVAILABLE`. Thiếu quyền: 403 `ACCESS_DENIED`.
- Phân trang: `?page=0&size=20` (size 1–100) → `{ items, page, size, totalItems }`. Lỗi tham số: 400 `VALIDATION_FAILED`.
- Khóa lạc quan: mọi PATCH gửi `version` đang xem; lệch → 409 `RESOURCE_CONFLICT` (tải lại rồi thử lại). Ghi trùng đồng thời cũng 409.
- Lưu trữ thay vì xóa: `POST .../{id}/archive` và `.../restore` (409 nếu đã ở trạng thái đó). Hồ sơ đã lưu trữ không sửa được (409).
- Trường tùy chọn trong PATCH: vắng/null/"" nghĩa là xóa giá trị (PATCH thay toàn bộ hồ sơ, không phải merge từng trường).
- `permissions` trong các API bên dưới chỉ để ẩn/hiện giao diện; backend luôn kiểm tra lại.

## Xác thực và quyền (`/api/v1/auth`)
| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/csrf` | 204, đặt cookie `XSRF-TOKEN` |
| POST | `/login` | `{identifier, password, mfaCode?}` (email hoặc số điện thoại) → `{id, displayName, email, phone}` + cookie phiên; sai → 401 `INVALID_CREDENTIALS` (gộp mọi lý do). Tài khoản đã bật MFA: thiếu `mfaCode` → 401 `MFA_REQUIRED` (mật khẩu đúng; client hiện ô nhập mã rồi GỬI LẠI cả identifier + password + mfaCode); mã sai/đã dùng/hết hạn → 401 `INVALID_MFA_CODE` (tính vào bộ đếm khóa tạm như mật khẩu sai). `mfaCode` là mã TOTP 6 số HOẶC một mã khôi phục dạng `ABCDE-FGHIJ`. Quá `classos.security.login-rate-limit-per-minute` (mặc định 30) lần gọi/phút từ một IP → 429 `RATE_LIMITED` + header `Retry-After` (giây); client hiện thông báo chờ rồi thử lại |
| POST | `/logout` | 204 |
| GET | `/me` | `{id, displayName, email, phone}` |
| GET | `/memberships` | `[{tenantId, slug, roles[], customRoles[] (tên vai), permissions[]}]` các tổ chức ACTIVE của tôi |
| POST | `/change-password` | `{currentPassword, newPassword}` → 204. Sai mật khẩu hiện tại → 400 (tính vào bộ đếm khóa tạm như đăng nhập sai); mật khẩu mới yếu hoặc trùng mật khẩu cũ → 400; thành công thu hồi MỌI phiên khác, giữ phiên hiện tại, có audit `user.password_changed` |
| GET | `/platform-access` | `{permissions: ["platform.tenant.read", ...]}`; rỗng nếu không phải quản trị platform |
| POST | `/password-link` | **Công khai** (vẫn cần CSRF, tính vào giới hạn theo IP). `{token, newPassword}` → 204: đặt mật khẩu mới, thu hồi MỌI phiên, xóa khóa tạm. Link sai, đã dùng, hết hạn hoặc bị thay → 410 `PASSWORD_LINK_INVALID`; mật khẩu yếu → 400 và link vẫn dùng được. Không tắt MFA. Audit `user.password_reset_by_link` |

## Xác thực hai lớp TOTP (TASK-026, `/api/v1/auth/mfa`, cần đăng nhập + CSRF)
Dùng ứng dụng xác thực chuẩn (Google/Microsoft Authenticator, Authy…): SHA-1, 6 số, bước 30 giây, chấp nhận lệch ±30 giây. Mỗi mã chỉ dùng một lần.
| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/api/v1/auth/mfa` | `{enabled, recoveryCodesLeft}` |
| POST | `/api/v1/auth/mfa/enroll` | Body `{}` → `{secret, otpauthUri, qrSvg}`. `qrSvg` là chuỗi SVG của mã QR (nhúng trực tiếp, không cần thư viện QR); `secret` base32 để nhập tay. Chưa có hiệu lực cho đến khi confirm; gọi lại khi chưa confirm sẽ thay bí mật mới. Đã bật rồi → 409 `RESOURCE_CONFLICT`. Response `Cache-Control: no-store` |
| POST | `/api/v1/auth/mfa/confirm` | `{code}` (mã 6 số từ ứng dụng) → `{recoveryCodes: [8 mã]}`. CHỈ hiển thị đúng một lần — bắt người dùng lưu lại. Sai → 401 `INVALID_MFA_CODE`; đã bật → 409 |
| POST | `/api/v1/auth/mfa/disable` | `{password, code}` (code = TOTP hoặc mã khôi phục) → 204; thu hồi mọi phiên KHÁC. Sai mật khẩu → 400 `REQUEST_REJECTED`; sai mã → 401 `INVALID_MFA_CODE` (cả hai tính vào bộ đếm khóa tạm) |

Bắt buộc với quản trị platform: khi máy chủ cấu hình `classos.security.require-platform-mfa=true`, người có quyền platform mà CHƯA bật MFA gọi bất kỳ `/api/v1/platform/**` nào đều nhận 403 `MFA_ENROLLMENT_REQUIRED` (client chuyển người dùng tới trang thiết lập MFA). Người không có quyền platform vẫn nhận 403 `ACCESS_DENIED` như cũ. Mặc định tắt (dev); phải bật trước production. Cần cấu hình `classos.security.mfa-secret-key` (base64 của 32 byte, tạo bằng `openssl rand -base64 32`) — thiếu khóa thì enroll/confirm trả 500 và bật `require-platform-mfa` mà thiếu khóa sẽ làm ứng dụng không khởi động.

## Admin Portal (`/api/v1/platform/tenants`) — cần quyền platform
`GET` (lọc, tìm, sắp xếp, phân trang), `POST`, `GET /{id}`, `PATCH /{id}`, `POST /{id}/retry-provision`, `POST /{id}/suspend|reactivate|archive` (body `{reason}` mã cố định). Xem `TenantAdminController`/`TenantAdminIT`.

**Đưa khách mới vào, hồ sơ và danh sách (PA-03):**
- `POST` body `{slug, name, ownerIdentifier, ownerDisplayName?}`. Chủ chưa có tài khoản: có `ownerDisplayName` thì tạo tài khoản (không ai biết mật khẩu, cấp link ở dưới), không có thì 404 kèm hướng dẫn trong `detail`. Đã có tài khoản thì gắn vào và bỏ qua tên. Email/số thuộc tài khoản bị khóa → 409. Slug trùng (kể cả gửi hai lần) → không tạo thêm gì.
- `GET ?status&q&sort&page&size`: `q` ≤ 100 ký tự, tìm tên, slug (gõ không dấu), người và email liên hệ, tên/email/số điện thoại chủ; `sort` = `NEWEST` (mặc định), `OLDEST`, `NAME`, `RECENTLY_UPDATED`. Mục: `{id, slug, name, status, createdAt, updatedAt, ownerName, ownerCount, planName, subscriptionState (TRIAL|ACTIVE|EXPIRED|null), endsOn}`.
- Chi tiết thêm `contactName, contactPhone, contactEmail, version` và `owners[].hasSignedIn`.
- `PATCH /{id}` (`platform.tenant.manage`) body `{name, contactName?, contactPhone?, contactEmail?, version}`; thay toàn bộ (rỗng = xóa). Lệch phiên bản hoặc tổ chức đã lưu trữ → 409. `slug` không đổi được. Audit `tenant.updated` (không ghi giá trị liên hệ).

**Link đặt mật khẩu (PA-02):** `POST /api/v1/platform/users/{userId}/password-link`, quyền `platform.user.recover` → 201 `{token, expiresAt}`, `Cache-Control: no-store`. Token chỉ trả đúng lần này (DB lưu SHA-256), dùng một lần, mặc định 24 giờ (`classos.security.password-link-lifetime`); cấp link mới thu hồi link cũ; tự đổi mật khẩu cũng thu hồi link. Tài khoản không tồn tại/không hoạt động → 404; tài khoản có quyền platform → 409. Audit `user.password_link_issued`. Frontend ghép link `https://center.<miền>/activate#token=…` (token sau `#` nên không gửi lên máy chủ web).

**Tài khoản (PA-04)**, `/api/v1/platform/users`, mọi endpoint cần `platform.user.manage`:

- `GET ?status=ACTIVE|DISABLED&q&page&size` (size ≤ 100, q ≤ 100 ký tự: tên, email, số điện thoại) → mục `{id, displayName, email, phone, status, createdAt, lastSignInAt, hasMfa, hasPlatformRole, tenantCount}`.
- `GET /{userId}` → như trên (không có `tenantCount`) thêm `isCurrentUser, activeSessionCount, memberships[{tenantId, tenantName, slug, status, roles[]}]`. Không trả băm mật khẩu, token hay khóa MFA.
- `POST /{userId}/disable` · `enable` · `revoke-sessions` · `mfa/reset`, body `{reason}` (`REQUESTED_BY_OWNER|NON_PAYMENT|POLICY_VIOLATION|OTHER`) → 200 chi tiết. Khóa thu hồi mọi phiên và link đang mở; gỡ MFA xóa cả mã khôi phục và thu hồi phiên.
- Từ chối bằng 409: thao tác trên chính mình; gỡ MFA của tài khoản quản trị; khóa tài khoản đã khóa, mở tài khoản đang hoạt động, gỡ MFA khi chưa bật. Khóa, mở, đăng xuất quản trị khác được phép; hai quản trị khóa nhau đồng thời thì vẫn còn một.
- Audit: `user.disabled`, `user.enabled`, `user.sessions_revoked`, `user.mfa_reset` (kèm mã lý do).

**Đăng ký gói:** `GET /api/v1/platform/subscriptions?state&page&size`, quyền `platform.tenant.read`. `state=TRIAL|ACTIVE|EXPIRING|EXPIRED|NONE` (bỏ trống = tất cả); `EXPIRING` = còn hiệu lực và còn tối đa 14 ngày tính cả hôm nay. Mục `{tenantId, tenantName, slug, tenantStatus, planName, state, endsOn, daysLeft, contactName, contactPhone}`, hết hạn sớm nhất trước, không gồm trung tâm đã lưu trữ. Số điện thoại là liên hệ của trung tâm, không có thì của chủ.

**Dashboard:** `GET /api/v1/platform/dashboard`, quyền `platform.tenant.read` → `{tenants: {active, provisioning, failed, suspended, createdLast30Days}, subscriptions: {trial, active, expiring, expired}, upcoming: [mục như "Đăng ký gói", tối đa 5, còn hiệu lực, hết sớm nhất]}`. Số thuê bao dùng cùng điều kiện với danh sách nên khớp khi bấm vào.

**Hệ thống (PA-07)**, `/api/v1/platform/system`, quyền `platform.system.read`, chỉ đọc, không trả tên schema:

- `GET /health` → `{worker: {startedAt, lastSeenAt, isAlive} | null, jobs: {pending, running, failed}}`. `isAlive`: có nhịp trong 2 phút qua; `failed`: số trung tâm đang `FAILED`.
- `GET /jobs?page&size` → trang `{tenantId, tenantName, slug, tenantStatus, status, attempts, errorCode, createdAt, finishedAt}`: lần tạo database gần nhất của mỗi trung tâm chưa lưu trữ; lỗi, đang làm, đang chờ xếp trước.
- `GET /databases?page&size` → `{latestVersion, problemCount, tenants: trang {tenantId, tenantName, slug, tenantStatus, version, errorCode, state, checkedAt}}` cho trung tâm `ACTIVE`/`SUSPENDED`; `state=CURRENT|MISMATCH|ERROR|UNKNOWN`, có vấn đề xếp trước.
- `POST /api/v1/platform/tenants/{id}/reactivate` trả 409 khi database của trung tâm không ở `CURRENT`.

**Phân quyền:** xem mục "Hai bảng phân quyền" ở cuối tài liệu. Trong cổng tổ chức, phạm vi dữ liệu của mỗi request chỉ lấy từ các vai cấp đúng quyền của endpoint (ADR-022).

**Nhật ký (PA-05):** `GET /api/v1/platform/audit-events`, quyền `platform.audit.read`. Chỉ có GET.

- Lọc (đều không bắt buộc): `category=CHANGES|SIGN_IN`, `action` (mã hành động), `userId` (người làm hoặc người bị tác động), `tenantId`, `from`/`to` (`YYYY-MM-DD`, giờ Việt Nam, tính cả hai ngày), `page`, `size` ≤ 100. Tham số sai → 400.
- Mục: `{id, occurredAt, action, actorUserId, actorName, subjectUserId, subjectName, tenantId, tenantName, oldValue, newValue, reason, traceId}`, mới nhất trước.
- Sự kiện đăng nhập: `user.login_succeeded` (`newValue=MFA` nếu có hai lớp), `user.login_failed` (`PASSWORD|MFA`), `user.login_locked`. Chỉ ghi cho tài khoản đang hoạt động; định danh không tồn tại, tài khoản đã khóa và lần thử trong lúc khóa tạm không ghi.

## Management Portal (`/api/v1/tenants/{tenantId}/...`)
Role → quyền: OWNER mọi quyền; MANAGER vận hành (không chốt hóa đơn/thu tiền); ACCOUNTANT xem học viên/lớp + tài chính; TEACHER điểm danh, xem chi nhánh (KHÔNG xem danh bạ giáo viên; chỉ thấy học viên/người giám hộ thuộc lớp được phân công — hiện chưa có lớp nên danh sách rỗng).

| Tài nguyên | Endpoint | Quyền |
|---|---|---|
| Chi nhánh | `GET /branches` → `[{id,name,isDefault,status,version}]`; `PATCH /branches/{id}` `{name, version}` | `branch.read`; `branch.manage` |
| Giáo viên | `GET /teachers?status=&page=&size=`, `GET /teachers/{id}`, `POST /teachers` `{fullName, phone?, email?}`, `PATCH /teachers/{id}` `{fullName, phone?, email?, version}`, `POST /teachers/{id}/archive|restore` | `teacher.read`; `teacher.manage` |
| Học viên | `GET /students?status=&q=&page=&size=` (q: tìm theo tên, không phân biệt hoa thường), `GET /students/{id}`, `POST /students` `{fullName, birthDate?, phone?, email?, note?}`, `PATCH /students/{id}` (thêm `version`), `POST /students/{id}/archive` `{effectiveTo?}` (body tùy chọn; ngày học cuối, mặc định hôm nay; đóng mọi ghi danh còn mở trong cùng transaction; `restore` không mở lại ghi danh) và `/restore` | `student.read`; `student.create`; `student.update` |
| Người giám hộ | `GET /guardians?status=&q=&page=&size=`, `GET/POST/PATCH /guardians[/{id}]` `{fullName, phone?, email?}`, `POST /guardians/{id}/archive|restore` | `guardian.manage` |
| Liên kết giám hộ | `GET /students/{studentId}/guardians`; `PUT /students/{studentId}/guardians/{guardianId}` `{relationship, isPrimary}` (thêm hoặc khôi phục liên kết; đặt người chính thì người chính cũ mất cờ); `POST .../{guardianId}/revoke` | `guardian.manage` |
| Lớp | `GET /classes?status=&q=&page=&size=`, `GET /classes/{id}` → `{id, branchId, name, subject, status, startsOn, endsOn, createdAt, updatedAt, version}`; `POST /classes` `{name, subject?, branchId? (mặc định chi nhánh mặc định), startsOn?, endsOn?}` (tạo ở `DRAFT`); `PATCH /classes/{id}` `{name, subject?, startsOn?, endsOn?, version}`; `POST /classes/{id}/status` `{target, effectiveTo?}` (chuyển sang `COMPLETED`/`ARCHIVED` đóng mọi ghi danh còn mở, `effectiveTo` mặc định hôm nay; mở lại lớp không mở lại ghi danh) | `class.read`; `class.manage` |
| Giáo viên của lớp | `GET /classes/{classId}/teachers` → `[{teacherId, fullName, status, assignedAt, removedAt}]`; `PUT /classes/{classId}/teachers/{teacherId}` (phân công hoặc phân công lại; 200); `POST .../{teacherId}/remove` (gỡ, giữ lịch sử) | `class.read`; `class.manage` |
| Ghi danh | `GET /classes/{classId}/enrollments?status=`, `GET /students/{studentId}/enrollments` → `[{id, studentId, studentName, classId, effectiveFrom, effectiveTo, status, createdAt, version}]`; `POST /classes/{classId}/enrollments` `{studentId, effectiveFrom? (mặc định hôm nay theo Asia/Ho_Chi_Minh)}` → 201 (409 nếu đang ghi danh, hoặc khoảng ngày chồng lên ghi danh cũ của cùng lớp: ngày ghi danh lại phải sau `effectiveTo` cũ). Đóng ghi danh do lưu trữ học viên hoặc kết thúc lớp trả 409 nếu có ghi danh bắt đầu hoặc buổi đã điểm danh sau ngày học cuối; `POST /classes/{classId}/enrollments/{enrollmentId}/end` `{effectiveTo?}` (body tùy chọn) | `class.read` / `student.read`; `enrollment.manage` |
| Nhân sự (thành viên) | `GET /members` → `[{userId, displayName, email, phone, status, roles[], teacherId, teacherName}]`; `POST /members` `{identifier (email hoặc SĐT), roles[], teacherId?, displayName?, initialPassword?}` → 201 (tài khoản đã có thì chỉ gắn vào và BỎ QUA `initialPassword`; chưa có thì BẮT BUỘC `initialPassword` ≥ 8 ký tự để tạo tài khoản mới — OWNER trao riêng, nhân sự đổi ngay qua `/auth/change-password`; thiếu → 404; mật khẩu yếu → 400; hồ sơ giáo viên đã gắn người khác → 409 và KHÔNG tạo tài khoản); `PUT /members/{userId}/roles` `{roles[]}`; `PUT /members/{userId}/teacher` `{teacherId}` (bỏ trống/null = gỡ liên kết); `POST /members/{userId}/revoke` | `membership.manage` (chỉ OWNER) |
| Buổi học | `GET /classes/{classId}/sessions?status=&from=&to=&page=&size=` (size mặc định 50); `GET /sessions?from=&to=&classId=&status=&page=&size=` (lịch nhiều lớp: BẮT BUỘC `from`,`to`, tối đa 93 ngày); `GET /classes/{classId}/sessions/{id}` → `{id, classId, className, date, startTime, endTime, startsAt, endsAt, status, note, cancelReason, createdAt, version}`; `POST /classes/{classId}/sessions` `{date, startTime, endTime, note?}` → 201; `POST /classes/{classId}/sessions/generate` `{fromDate, toDate, weekdays[MONDAY..SUNDAY], startTime, endTime}` → `{created, skipped}`; `PATCH /classes/{classId}/sessions/{id}` `{date, startTime, endTime, note?, version}`; `POST /classes/{classId}/sessions/{id}/cancel` `{reason?}` (body tùy chọn) | đọc `class.read`; ghi `schedule.manage` |
| Điểm danh | `GET /classes/{classId}/sessions/{sessionId}/attendance` → `{classId, sessionId, sessionStatus, date, startTime, endTime, totalStudents, markedCount, items:[{enrollmentId, studentId, studentName, status|null, note, markedAt, markedBy}]}`; `PUT .../attendance` `{marks:[{enrollmentId, status, note?}]}` (hàng loạt, ghi đè, idempotent; trả lại bảng điểm danh); `POST .../sessions/{sessionId}/complete` (chốt buổi); `POST .../attendance/adjust` `{reason, marks[]}` (sửa sau khi chốt) | đọc `attendance.read`; ghi/chốt `attendance.write`; điều chỉnh `attendance.adjust` (OWNER, MANAGER) |
| Chính sách học phí | `GET /fee-policies?status=&type=&q=&page=&size=`, `GET /fee-policies/{id}` → `{id, name, type, amount, currency, note, sessionsCount|null, status, createdAt, updatedAt, version}`; `POST /fee-policies` `{name, type: PER_SESSION|MONTHLY|COURSE|PACKAGE, amount, note?, sessionsCount?}` (`sessionsCount` 1-500 BẮT BUỘC với PACKAGE, phải bỏ trống với loại khác → 400) → 201; `PATCH /fee-policies/{id}` `{name, note?, version}` (CHỈ tên và ghi chú); `POST /fee-policies/{id}/archive|restore` | đọc `tuition.read`; ghi `tuition.manage` (OWNER, ACCOUNTANT) |
| Hóa đơn (nháp) | `GET /invoices?studentId=&period=YYYY-MM&status=DRAFT|ISSUED|VOID&page=&size=` → trang `{id, studentId, studentName, period, status, currency, total, invoiceNumber|null, createdAt, version}`; `GET /invoices/{id}` → thêm `issuedAt, updatedAt, items[{id, type: SESSION_FEE|MONTHLY_FEE|COURSE_FEE|PACKAGE_FEE, enrollmentId, classId, className, feePolicyId, policyName, description, quantity, unitAmount, amount}], warnings[]`; `POST /invoices/drafts` `{studentId, period}` → 201 (nháp mới) hoặc 200 (tính lại nháp đã có), kèm `warnings[{code, enrollmentId, className, count, message}]`; `POST /invoices/drafts/batch` `{period, classId?}` → `{created, refreshed, skippedIssued, skippedEmpty}` (tối đa 500 học viên); `POST /invoices/{id}/discard` `{reason?}` (nháp → VOID) | đọc `tuition.read`; ghi `tuition.manage` |
| Phát hành & điều chỉnh hóa đơn | `POST /invoices/{id}/issue` `{version, acceptWarnings?}` → hóa đơn `ISSUED` có `invoiceNumber` `HD-YYYY-NNNNNN`; `POST /invoices/{id}/adjustments` `{amount (chuỗi số nguyên đồng CÓ DẤU), reason}` → 201; `POST /invoices/{id}/void` `{reason}` (hủy hóa đơn đã phát hành); `GET /invoices/{id}/recalculation` → `{calculatedTotal, currentTotal, difference, items[], warnings[]}` (không ghi gì) | phát hành/điều chỉnh/hủy `tuition.finalize` (OWNER, ACCOUNTANT); xem trước `tuition.read` |
| Thu theo đợt | `GET /invoices/collection?period=YYYY-MM&classId=` → `{period, periodEnded, items:[{id, studentId, studentName, status, version, invoiceNumber, payableTotal, outstandingTotal, paymentStatus, lastNotifiedAt}]}` (hóa đơn chưa hủy, tối đa 500); `POST /invoices/issue-batch` `{invoices:[{id, version}], acceptWarnings?}` → `{issued, skipped:[{invoiceId, studentName, reason, needsConfirmation}]}`: cùng điều kiện như phát hành từng cái, nháp không đạt bị bỏ qua, id không thuộc tổ chức → 404 và không phát hành gì; `POST /invoices/{id}/notices` → 201 `{notifiedAt}` (chỉ ghi là đã báo phí, không gửi tin) | xem `tuition.read`; phát hành `tuition.finalize`; ghi đã báo `tuition.manage` |
| Thu tiền | `GET /payments?studentId=&status=RECORDED|VOID&from=&to=&page=&size=` → trang `{id, studentId, studentName, amount, currency, method, receivedOn, status, recordedAt, version}`; `GET /payments/{id}` → thêm `note, recordedBy, voidedAt, voidReason, allocations[{invoiceId, invoiceNumber, period, amount}]`; `POST /payments` header **`Idempotency-Key`** (bắt buộc) body `{studentId, amount, method: CASH|BANK_TRANSFER, receivedOn?, note?, allocations?[{invoiceId, amount}]}` → 201 (ghi mới) hoặc 200 (gửi lại cùng khóa); `POST /payments/{id}/void` `{reason}` | đọc `payment.read`; ghi/hủy `payment.record` (OWNER, ACCOUNTANT) |
| Báo cáo | `GET /reports/receivables?studentId=&periodFrom=YYYY-MM&periodTo=YYYY-MM&page=&size=` → `{items:[{studentId, studentName, invoiceCount, payableTotal, paidTotal, outstandingTotal, oldestPeriod}], page, size, totalItems, totals:{studentCount, payableTotal, paidTotal, outstandingTotal}}` (chỉ học viên còn nợ, nhiều nợ nhất trước); `GET /reports/collections?from=&to=` → `{from, to, items:[{month, paymentCount, cashAmount, bankTransferAmount, totalAmount}], totals}`; `GET /reports/attendance?from=&to=&classId=&studentId=&page=&size=` → `{items:[{studentId, studentName, classId, className, present, late, absentExcused, absentUnexcused, total}], ...}`; bản CSV: thêm hậu tố `.csv` (`/reports/receivables.csv`, `/reports/collections.csv`, `/reports/attendance.csv`) cùng tham số, không phân trang | `report.read` (OWNER, MANAGER, ACCOUNTANT) |
| Chính sách của ghi danh | `GET /classes/{classId}/enrollments/{enrollmentId}/fee-policies` → `[{id, feePolicyId, policyName, policyType, amount, currency, effectiveFrom, effectiveTo|null}]` (mới nhất trước); `POST` cùng đường dẫn `{feePolicyId, effectiveFrom? (mặc định hôm nay)}` → 201 | đọc `tuition.read`; gán `tuition.manage` |

Giá trị enum: `status` hồ sơ `ACTIVE|ARCHIVED`; liên kết `ACTIVE|REVOKED`; `relationship` `FATHER|MOTHER|GRANDPARENT|SIBLING|RELATIVE|OTHER`. Ngày sinh `YYYY-MM-DD`, phải ở quá khứ. Điện thoại 8–20 ký tự. Một học viên có nhiều người giám hộ, tối đa một người chính.

Lớp: `status` `DRAFT|ACTIVE|COMPLETED|ARCHIVED`; chuyển hợp lệ: DRAFT→ACTIVE|ARCHIVED, ACTIVE→COMPLETED|ARCHIVED, COMPLETED→ACTIVE|ARCHIVED; ARCHIVED là cuối (không sửa/phân công/ghi danh được → 409; chuyển sai → 409). Ghi danh `ACTIVE|ENDED`: trùng ghi danh ACTIVE cùng học viên/lớp → 409 (BR-003); sau khi kết thúc được ghi danh lại (tạo bản ghi mới); chỉ ghi danh vào lớp DRAFT/ACTIVE và học viên chưa lưu trữ (409); `effectiveTo` trước `effectiveFrom` → 400. Phân công giáo viên: chỉ giáo viên đang hoạt động (409), lớp chưa lưu trữ. **Phạm vi dữ liệu của TEACHER** (TASK-016A): chỉ thấy lớp mình được phân công (phân công ACTIVE, hồ sơ giáo viên ACTIVE gắn với tài khoản qua `PUT /members/{userId}/teacher` hoặc `teacherId` khi thêm), học viên đang ghi danh ACTIVE trong các lớp đó, và ghi danh thuộc các lớp đó; mục ngoài phạm vi trả 404, danh sách chỉ gồm mục trong phạm vi. TEACHER chưa được gắn hồ sơ thì không thấy gì. Phạm vi cập nhật ngay khi ghi danh kết thúc/phân công bị gỡ.

Nhân sự: role cấp được ở cổng quản lý là `OWNER|MANAGER|TEACHER|ACCOUNTANT` (`GUARDIAN` → 400; người giám hộ vào qua Learning Portal). Không tìm thấy tài khoản → 404; đã là thành viên ACTIVE → 409; hồ sơ giáo viên đã gắn tài khoản khác / tài khoản đã gắn hồ sơ khác / hồ sơ lưu trữ → 409; `LAST_OWNER_REQUIRED` (409) khi hạ/thu hồi OWNER cuối cùng. `teacherId` chỉ hợp lệ với role TEACHER (400).

Buổi học: ngày/giờ gửi và nhận theo múi giờ của tổ chức (Asia/Ho_Chi_Minh), `date` `YYYY-MM-DD`, `startTime/endTime` `HH:mm`; `startsAt/endsAt` là thời điểm tuyệt đối ISO-8601. `status` `SCHEDULED|COMPLETED|CANCELLED` (COMPLETED do chốt điểm danh, TASK-018). Chồng giờ hoặc trùng giờ bắt đầu trong cùng lớp (buổi chưa hủy) → 409; buổi đã hủy không chiếm chỗ. Giờ kết thúc phải sau giờ bắt đầu trong cùng ngày, tối đa 12 giờ (400). Lớp `COMPLETED`/`ARCHIVED` không nhận buổi mới (409); lớp `ARCHIVED` không đổi/hủy buổi. Chỉ buổi `SCHEDULED` được sửa/hủy (409 nếu khác). `generate`: tối đa 366 ngày và 200 buổi mỗi lần; buổi trùng/chồng giờ buổi đã có được bỏ qua (`skipped`) nên chạy lại cùng yêu cầu là idempotent. TEACHER chỉ thấy buổi của lớp mình được phân công.

Điểm danh: `status` `PRESENT|ABSENT_EXCUSED|ABSENT_UNEXCUSED|LATE`; `status: null` nghĩa là CHƯA điểm danh (không phải vắng). Danh sách = ghi danh còn hiệu lực trong ngày học (bắt đầu ≤ ngày học ≤ kết thúc nếu có). Chỉ điểm danh được buổi `SCHEDULED`, từ ngày học trở đi (buổi tương lai → 409), lớp chưa lưu trữ; buổi hủy/đã chốt → 409. Ghi danh ngoài danh sách, trùng trong yêu cầu, trạng thái lạ → 400 và không dòng nào được ghi. Chốt buổi chỉ khi mọi học viên trong danh sách đã có trạng thái, nếu không 409 kèm số học viên còn thiếu; chốt xong buổi không sửa/hủy/điểm danh thường được nữa. Sau chốt chỉ `adjust` (cần `attendance.adjust`, bắt buộc `reason`, phải có thay đổi thật nếu không 400); mỗi thay đổi ghi audit trong tenant. Tính phí theo buổi (Q2): PRESENT, LATE, ABSENT_UNEXCUSED tính; ABSENT_EXCUSED không tính. TEACHER chỉ điểm danh/chốt lớp mình được phân công (lớp khác → 404).

Tiền: `amount` luôn là CHUỖI số nguyên đồng VND (ví dụ `"150000"`, không phải số JSON) kèm `currency: "VND"`; gửi `"150000.00"` được chấp nhận và chuẩn hóa, còn số lẻ, âm, 0, ký hiệu khoa học, dấu phân cách, quá 1.000.000.000 → 400. Frontend hiển thị bằng định dạng tiền tệ, KHÔNG chuyển sang `number` để tính. Loại và mức giá của chính sách bất biến (BR-005): muốn đổi giá hãy tạo chính sách mới rồi gán lại; PATCH chỉ đổi tên/ghi chú. Gán chính sách: đóng dòng đang áp dụng vào ngày liền trước và mở dòng mới; `effectiveFrom` phải sau ngày bắt đầu của dòng hiện tại (409) và không trước ngày ghi danh bắt đầu (400); chính sách lưu trữ không gán mới được (409); ghi danh đã kết thúc không gán được (409). `PER_SESSION` = mức mỗi buổi tính phí; `MONTHLY` = mức mỗi tháng; `COURSE` (trọn khóa) và `PACKAGE` (gói/combo `sessionsCount` buổi) = trả MỘT LẦN, thu trong kỳ chứa `effectiveFrom` của lần gán (TASK-031): hóa đơn kỳ đó có một dòng `COURSE_FEE`/`PACKAGE_FEE`, các buổi học trong thời gian hiệu lực không tính thêm; kỳ sau không có dòng học phí cho gán đó. Học vượt số buổi của gói KHÔNG tự tính tiền mà sinh cảnh báo `PACKAGE_SESSIONS_EXCEEDED` (`count` = số buổi vượt; phát hành cần `acceptWarnings`) để người dùng gán gói mới. Chưa hoàn tiền/chuyển gói giữa chừng: đổi gói chỉ tạo khoản thu mới, khoản đã thu giữ nguyên (xem OPEN_QUESTIONS). Mọi thay đổi ghi audit trong tenant. TEACHER không có quyền `tuition.*` (403).

Hóa đơn nháp (TASK-020): `period` là `YYYY-MM` (kỳ tương lai → 400); `total`, `unitAmount`, `amount` là CHUỖI số nguyên đồng. Server tự tính, client không gửi số tiền: chỉ tính buổi đã CHỐT điểm danh (PRESENT, LATE, ABSENT_UNEXCUSED; vắng có phép không tính), theo chính sách có hiệu lực vào ngày của buổi (BR-005); MONTHLY tính một dòng/ghi danh/kỳ. Mỗi học viên tối đa một hóa đơn chưa hủy mỗi kỳ: gọi lại `drafts` trả 200 và tính lại nháp (idempotent); nếu đã có hóa đơn ISSUED → 409; nếu không có khoản nào và chưa có nháp → 409 `NOTHING_TO_BILL`. `warnings[].code`: `UNCLOSED_SESSIONS` (buổi đã qua chưa chốt nên chưa tính), `ENROLLMENT_WITHOUT_FEE_POLICY`, `SESSIONS_WITHOUT_FEE_POLICY`, `PACKAGE_SESSIONS_EXCEEDED`; `GET` trả `warnings` rỗng. Chỉ hủy được nháp (409 nếu khác). Chưa có phát hành/đánh số/điều chỉnh (TASK-021).

Phát hành (TASK-021): chỉ nháp, `version` phải bằng version nháp client đã xem (409 nếu lệch), kỳ phải đã kết thúc (409), nháp không rỗng (409 `NOTHING_TO_BILL`), dữ kiện hiện tại phải trùng nháp (nếu điểm danh/chính sách đổi → 409, hãy `POST /invoices/drafts` để tính lại rồi phát hành với version mới), còn `warnings` thì cần `acceptWarnings: true`. Sau phát hành `total`/dòng bất biến; `adjustmentsTotal` là tổng điều chỉnh có dấu, `payableTotal = total + adjustmentsTotal` là số phải thu (không âm; điều chỉnh làm âm → 409). Điều chỉnh chỉ cho hóa đơn `ISSUED`, bắt buộc lý do ≤ 500 ký tự, chỉ thêm không sửa/xóa; hủy `ISSUED` → `VOID` bắt buộc lý do và giữ `invoiceNumber`, sau đó kỳ lập lại được hóa đơn mới; nháp hủy bằng `discard`. Mọi bước ghi audit (`invoice.issued|adjusted|voided`).

Thu tiền (TASK-022): phiếu thu nội bộ, KHÔNG phải hóa đơn điện tử. `amount` là chuỗi số nguyên đồng > 0; `receivedOn` mặc định hôm nay, không ở tương lai. Một phiếu thuộc một học viên và phải phân bổ ĐỦ: bỏ `allocations` thì hệ thống phân bổ vào các hóa đơn `ISSUED` còn nợ của học viên, kỳ cũ nhất trước; có `allocations` thì tổng phải bằng `amount` (400), mỗi hóa đơn chỉ một lần, thuộc đúng học viên (404), còn khoản phải thu (409) và không vượt phần còn lại (409 `PAYMENT_EXCEEDS_OUTSTANDING`). Thu vượt tổng còn phải thu → 409 `PAYMENT_EXCEEDS_OUTSTANDING`, không ghi gì. `Idempotency-Key` 8-100 ký tự `[A-Za-z0-9_.:-]`: gửi lại cùng khóa và cùng nội dung → 200 bản ghi cũ (kể cả khi phiếu đó đã bị hủy), khác nội dung → 409 `IDEMPOTENCY_KEY_REUSED`; frontend sinh khóa mới cho MỖI khoản thu người dùng nhập và dùng lại khi thử lại sau lỗi mạng. Hủy phiếu bắt buộc lý do, trả lại số còn phải thu, phiếu giữ nguyên để tra cứu (`status: VOID`). Hóa đơn: `paidTotal` (phiếu chưa hủy), `outstandingTotal = payableTotal - paidTotal`, `paymentStatus` `UNPAID|PARTIAL|PAID` (null nếu chưa phát hành); `GET /invoices?paymentStatus=`. Hóa đơn đã có tiền thu không hủy được (409; hủy phiếu trước) và điều chỉnh không được đưa `payableTotal` xuống dưới `paidTotal` (409).

Báo cáo (TASK-023): `collections` và `attendance` bắt buộc `from`,`to` (YYYY-MM-DD, tối đa 366 ngày, 400 nếu thiếu/ngược). `collections` nhóm theo THÁNG của ngày thu, chỉ phiếu chưa hủy, có `totals` (month `TOTAL`). `attendance` chỉ đếm buổi đã chốt, theo ngày học (Asia/Ho_Chi_Minh). CSV: `text/csv; charset=UTF-8` có BOM, `Content-Disposition: attachment`, `Cache-Control: no-store`, tiêu đề cột tiếng Việt, tối đa 10.000 dòng (400 nếu vượt, hãy lọc), mọi ô văn bản bắt đầu bằng `= + - @` được thêm dấu nháy đơn để Excel không chạy như công thức; mỗi lần xuất ghi audit `report.exported`. Frontend tải CSV bằng `fetch` kèm cookie rồi tạo Blob (không mở bằng thẻ `<a href>` trực tiếp nếu cần CSRF/xử lý lỗi JSON).

## Tài khoản người giám hộ (TASK-024; đọc cần `guardian.read`, ghi cần `guardian.manage`; mặc định OWNER, MANAGER)
| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/guardians/{id}/account` | `{guardianId, linked, userId, displayName, email, phone, createdAccount}`; chưa có tài khoản → `linked:false`, các trường còn lại null |
| POST | `/guardians/{id}/account` | `{identifier (email hoặc SĐT), displayName?, initialPassword?}` → 201. Có tài khoản với định danh đó thì gắn vào (`createdAccount:false`); chưa có thì BẮT BUỘC `initialPassword` (tối thiểu 8 ký tự) để tạo (`createdAccount:true`), không có → 404. Cấp membership GUARDIAN và gắn `guardians.user_id`. 409: người giám hộ đã lưu trữ hoặc đã có tài khoản, tài khoản đã gắn người giám hộ khác hoặc đã là thành viên tổ chức |
| POST | `/guardians/{id}/account/revoke` | 200 → như GET (`linked:false`). Gỡ liên kết trước (mất quyền xem ngay), rồi thu hồi membership nếu chỉ còn role GUARDIAN. Chưa có tài khoản → 409 |

Mật khẩu khởi tạo do nhân viên trao cho phụ huynh; phụ huynh đổi ngay bằng `POST /auth/change-password`. Chưa có luồng link mời/tự đặt mật khẩu (xem OPEN_QUESTIONS Q11).

## Learning Portal (TASK-024, `/api/v1/tenants/{tenantId}/learning`, quyền `parent.read` — chỉ role GUARDIAN)
Mọi dữ liệu lọc theo TÀI KHOẢN đang đăng nhập → người giám hộ ACTIVE → liên kết ACTIVE với học viên (BR-010). Học viên không thuộc về mình, ID bịa, hoặc đã gỡ liên kết/lưu trữ người giám hộ đều trả 404 (không phân biệt). Chủ tổ chức, quản lý, giáo viên, kế toán KHÔNG có `parent.read` (403); phụ huynh không có quyền nào của cổng quản lý (403). Tiền là chuỗi số nguyên đồng; thời điểm ISO-8601.
| Method | Đường dẫn | Trả về |
|---|---|---|
| GET | `/children` | `{items:[{studentId, fullName, birthDate, relationship, isPrimary, classes:[{classId, className, subject, effectiveFrom, effectiveTo, status}]}]}` (học viên ACTIVE) |
| GET | `/children/{studentId}/schedule?from=&to=` | `{from, to, items:[{sessionId, classId, className, startsAt, endsAt, status SCHEDULED|COMPLETED|CANCELLED, note, cancelReason}]}`; mặc định hôm nay → +30 ngày, tối đa 93 ngày (400); chỉ buổi trong thời gian ghi danh |
| GET | `/children/{studentId}/attendance?from=&to=` | `{from, to, totals:{present, late, absentExcused, absentUnexcused}, items:[{sessionId, classId, className, startsAt, status}]}`; chỉ buổi đã chốt, mới nhất trước; mặc định 30 ngày gần nhất, tối đa 366 ngày; không có ghi chú của giáo viên |
| GET | `/children/{studentId}/invoices` | `{items:[{id, invoiceNumber, periodStart, issuedAt, total, adjustmentsTotal, payableTotal, paidTotal, outstandingTotal, paymentStatus UNPAID|PARTIAL|PAID}]}`; chỉ hóa đơn ISSUED (không nháp, không đã hủy), tối đa 200 |
| GET | `/children/{studentId}/invoices/{invoiceId}` | `{invoice, items:[{className, description, quantity, unitAmount, amount}], adjustments:[{amount, reason, createdAt}]}`; hóa đơn của học viên khác → 404 |
| GET | `/children/{studentId}/payments` | `{items:[{id, amount, method CASH|BANK_TRANSFER, receivedOn, recordedAt, allocations:[{invoiceId, invoiceNumber, amount}]}]}`; chỉ phiếu chưa hủy, tối đa 200; không có ghi chú nội bộ |

## Nhập học viên từ CSV (TASK-028, `/api/v1/tenants/{tenantId}/imports/students`, quyền `student.create`: OWNER, MANAGER)
Thân yêu cầu là NỘI DUNG TỆP CSV (không phải multipart): `Content-Type: text/csv` (UTF-8, BOM tùy chọn), frontend gửi `await file.text()`. Tối đa 1 MB và 2.000 dòng dữ liệu (400 nếu vượt). Excel: Save As > CSV UTF-8; tự nhận dấu `,` hoặc `;`. Chưa đọc trực tiếp .xlsx (cần thêm thư viện, chờ duyệt).
| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/template.csv` | Tệp mẫu (tiêu đề + 2 dòng ví dụ giả) |
| POST | `/preview` | Xem trước, KHÔNG ghi gì. → `{committed:false, totalRows, okRows, duplicateRows, errorRows, counts:{students, guardians, guardianLinks, enrollments}, ignoredColumns[], rows:[{row, status OK|DUPLICATE|ERROR, fullName, messages[], guardian NEW|EXISTING|null, className}]}`; `row` là số dòng trong tệp gốc (dòng tiêu đề là 1) |
| POST | `?skipInvalid=false` | Nhập thật, một transaction (tạo hết hoặc không tạo gì). Có dòng ERROR mà không `skipInvalid=true` → 400 và chưa nhập gì. Trả cùng dạng với preview, `committed:true`, `counts` là số đã tạo |

Cột (tên cột không phân biệt hoa thường/dấu, nhận cả tên tiếng Anh): **Họ và tên** (bắt buộc), Ngày sinh, Số điện thoại, Email, Ghi chú, Tên người giám hộ, SĐT người giám hộ, Email người giám hộ, Quan hệ (Bố/Cha, Mẹ/Má, Ông/Bà, Anh/Chị/Em, Họ hàng, Khác hoặc mã FATHER…), Lớp (tên lớp, lớp DRAFT/ACTIVE), Ngày bắt đầu (ngày ghi danh, mặc định hôm nay). Ngày `dd/MM/yyyy` hoặc `yyyy-MM-dd`, phải ở quá khứ; ngày không có thật (31/02) là lỗi. SĐT bỏ khoảng trắng/chấm/gạch, `+84` đổi về `0`, dãy 9 chữ số mất số 0 đầu (Excel) được thêm lại.
Quy tắc: trùng học viên = cùng họ tên (không phân biệt hoa thường) và cùng ngày sinh (không có ngày sinh thì cùng họ tên và SĐT) → DUPLICATE, bỏ qua, nên chạy lại cùng tệp không tạo thêm. Người giám hộ ACTIVE sẵn có được dùng lại khi trùng SĐT hoặc email (không so tên); anh chị em cùng SĐT phụ huynh trong tệp dùng chung một người giám hộ; liên kết là người giám hộ chính. Dùng cột người giám hộ cần `guardian.manage`, cột lớp cần `enrollment.manage` (thiếu → 403). Mỗi lần nhập thật ghi audit `student.imported` (chỉ số lượng, không chép dữ liệu cá nhân). Hai lần nhập đồng thời vào cùng tổ chức xếp hàng nhau (khóa tư vấn).

## Điểm danh bằng QR (TASK-029)
Mỗi học viên có một mã thẻ ngẫu nhiên 32 ký tự hex (`students.check_in_code`, duy nhất trong tổ chức). Chuỗi in trong mã QR là `payload = "classos:checkin:" + code`. Mã chỉ là chìa khóa để ghi **một dòng điểm danh** (có mặt/đi muộn) vào buổi mà người quét đang có quyền — không mở được hồ sơ hay dữ liệu nào khác. Thẻ bị mất/lộ thì đổi mã, mã cũ vô hiệu ngay.
| Method | Đường dẫn (`/api/v1/tenants/{tenantId}`) | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/students/{id}/check-in-code` | `student.update` (OWNER, MANAGER) | `{studentId, studentName, code, payload}` |
| POST | `/students/{id}/check-in-code/rotate` | `student.update` | Đổi mã, trả mã mới; audit `student.check_in_code_rotated` (không ghi mã) |
| GET | `/students/{id}/data-export` | `data.export` (chỉ OWNER) | Tải JSON (`Content-Disposition: attachment`, `Cache-Control: no-store`): `{exportedAt, student, guardians, enrollments, attendance, invoices[{…, items}], payments[{…, allocations}]}`; tiền là chuỗi đồng; không có mã điểm danh; audit `student.data_exported`; học viên không tồn tại/ngoài phạm vi → 404 |
| GET | `/students/{id}/check-in-qr.svg` | `student.update` | Ảnh QR (SVG, `Cache-Control: no-store`), nhúng bằng `<img src>` cùng origin để in thẻ |
| POST | `/classes/{classId}/sessions/{sessionId}/check-in` | `attendance.write` + phạm vi lớp (giáo viên chỉ lớp mình dạy) | Body `{code, status?}`: `code` là mã hoặc cả chuỗi `payload`; `status` mặc định `PRESENT`, chỉ nhận `PRESENT`/`LATE` (vắng thì dùng màn điểm danh thường). → `{studentId, studentName, enrollmentId, status, alreadyMarked, markedCount, totalStudents}` |
Quy tắc `check-in`: buổi phải đang mở điểm danh (không tương lai, không hủy, chưa chốt, lớp chưa lưu trữ — 409 như điểm danh thường). Mã sai/đã đổi/học viên đã lưu trữ → 404; học viên không thuộc danh sách của buổi (chưa ghi danh hoặc hết hiệu lực trong ngày học) → 409. Quét lại học viên đã có điểm danh KHÔNG ghi đè (`alreadyMarked:true`, trả trạng thái hiện có) để quét nhầm không biến "vắng có phép" thành "có mặt"; muốn đổi thì sửa ở màn điểm danh. Frontend: dùng `BarcodeDetector` (Chrome Android) hoặc thư viện đọc QR (cần duyệt thêm dependency) rồi gọi endpoint này; hiện `markedCount/totalStudents` làm tiến độ.

## Tài khoản nhận tiền và mã VietQR cho hóa đơn (TASK-030)
Mã QR theo chuẩn VietQR (EMVCo/NAPAS 247): app ngân hàng nào quét cũng điền sẵn người nhận, **số tiền = số còn phải thu** và **nội dung = số hóa đơn bỏ dấu gạch** (ví dụ `HD2026000012`). Server tự dựng chuỗi, không gọi dịch vụ ngoài và không lưu khóa/mật khẩu ngân hàng. Chưa tự đối soát: ghi nhận thu vẫn do kế toán bấm (`POST /payments`); khi chọn nhà cung cấp webhook (SePay/Casso…) sẽ dùng nội dung chuyển khoản này để khớp.
| Method | Đường dẫn (`/api/v1/tenants/{tenantId}`) | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/settings/bank-account` | `payment.read` (OWNER, MANAGER, ACCOUNTANT) | `{bankBin, bankName, accountNumber, accountName, updatedAt}`; 404 nếu chưa cấu hình |
| PUT | `/settings/bank-account` | `settings.manage` (chỉ OWNER) | Body `{bankBin (6 số), bankName?, accountNumber (4-19 chữ-số), accountName}`; lưu đè; audit `settings.bank_account_changed` (số tài khoản che chỉ còn 4 số cuối) |
| GET | `/invoices/{id}/payment-qr` | `payment.read` | `{invoiceId, invoiceNumber, amount, bankBin, bankName, accountNumber, accountName, transferNote, payload}`; chỉ hóa đơn ISSUED còn nợ; chưa cấu hình tài khoản / hóa đơn nháp, hủy / đã thu đủ → 409 |
| GET | `/invoices/{id}/payment-qr.svg` | `payment.read` | Ảnh QR (SVG, `no-store`) nhúng bằng `<img>` |
| GET | `/learning/children/{studentId}/invoices/{invoiceId}/payment-qr` | `parent.read` + liên kết giám hộ | Phụ huynh: `{invoiceId, invoiceNumber, amount, bankName, accountNumber, accountName, transferNote, payload}` (không có BIN); bé/hóa đơn không thuộc mình → 404; chưa cấu hình / đã thu đủ → 409 |
| GET | `/learning/children/{studentId}/invoices/{invoiceId}/payment-qr.svg` | `parent.read` | Ảnh QR |
Số tiền trong QR là số còn phải thu **tại lúc gọi** (đã trừ phiếu thu và tính cả điều chỉnh) nên không dùng ảnh QR cũ sau khi có thu thêm — luôn tải lại. Mã BIN thường gặp: 970415 VietinBank, 970436 Vietcombank, 970422 MB, 970407 Techcombank, 970418 BIDV, 970405 Agribank (frontend nên có danh sách chọn ngân hàng; cần đối chiếu danh sách BIN chính thức của NAPAS trước khi phát hành).

## Gói dịch vụ và thuê bao (TASK-025, backend)
Mỗi tổ chức có tối đa MỘT thuê bao "sống" (`TRIAL` hoặc `ACTIVE`). Đăng ký tổ chức mới tự tạo `TRIAL`; số ngày và gói dùng thử sửa ở màn Cài đặt (mặc định 30 ngày, `CENTER`). Hết hạn là trạng thái SUY RA từ `endsOn` (ngày cuối còn hiệu lực, bao gồm): quá hạn hoặc bị ngừng thì tổ chức về hạn mức gói `FREE`; dữ liệu giữ nguyên, không khóa đăng nhập (BR-011). Tiền thuê bao thu ngoài hệ thống, không có cổng thanh toán (BR-012); quản trị ghi khoản đã nhận ở màn Thanh toán hoặc kích hoạt tay. Giá/hạn mức trong `platform.plans` là SỐ THAM KHẢO chưa xác nhận (FREE 20 học viên, TEACHER 60, CENTER 300, ENTERPRISE không giới hạn).
| Method | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/api/v1/platform/plans` | `platform.tenant.read` | `[{code, name, studentLimit|null, monthlyPrice (chuỗi đồng), version, isActive}]` theo thứ tự gói. Gói `isActive=false` không chọn mới được (400), trung tâm đang giữ vẫn gia hạn |
| GET | `/api/v1/platform/tenants/{id}/subscription` | `platform.tenant.read` | `{tenantId, subscription:{id, planCode, planName, status, startedOn, endsOn|null, note}|null, effective:{planCode, planName, state TRIAL|ACTIVE|EXPIRED|NONE, endsOn, studentLimit|null}, history[…]}` (không có dữ liệu học viên) |
| PUT | `/api/v1/platform/tenants/{id}/subscription` | `platform.tenant.manage` | Body `{planCode, status: TRIAL|ACTIVE, endsOn?, note?}`. TRIAL bắt buộc `endsOn` trong 0-90 ngày tới; ACTIVE bỏ `endsOn` = không hết hạn. Thay thuê bao sống hiện có (cái cũ thành ENDED). 400 gói lạ/ngày sai, 404 tổ chức lạ, 409 tổ chức đã lưu trữ. Audit `subscription.changed` (cũ → mới) |
| POST | `/api/v1/platform/tenants/{id}/subscription/cancel` | `platform.tenant.manage` | Ngừng thuê bao sống (→ CANCELLED, về gói miễn phí); 409 nếu không có. Audit `subscription.cancelled` |
| GET | `/api/v1/tenants/{tenantId}/subscription` | `student.create` (OWNER, MANAGER) | Gói của chính tổ chức: `{planCode, planName, state, endsOn, daysLeft|null, studentLimit|null, activeStudents}` để hiện banner "còn N ngày dùng thử"/"X/Y học viên" |
Hạn mức học viên: thêm học viên (`POST /students`), khôi phục học viên lưu trữ, và nhập CSV (kiểm một lần cho cả lô trước khi ghi) trả **409 `PLAN_LIMIT_REACHED`** khi số học viên ACTIVE sau thao tác vượt `studentLimit` (nhập CSV bị chặn cả lô, không ghi gì; xem trước vẫn dùng được). Đây là hạn mức MỀM (hai yêu cầu đồng thời sát ngưỡng có thể vượt vài học viên), không phải ranh giới bảo mật. Frontend: hiện nút nâng cấp/liên hệ khi gặp mã này.

## Thanh toán thuê bao, cài đặt gói, sao lưu, hỗ trợ (chỉ PLATFORM_ADMIN, tiền tố `/api/v1/platform`)

| Method | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/payments?tenantId=&month=yyyy-MM&page=&size=` | `platform.billing.read` | `{items[], page, size, totalItems, totalAmount}`; `totalAmount` chỉ tính khoản còn hiệu lực. Số tiền là chuỗi số nguyên đồng |
| GET | `/tenants/{id}/payments/preview?planCode=&months=` | `platform.billing.record` | Ngày hết hạn mới, giá niêm yết, có giữ được ngày còn lại không |
| POST | `/tenants/{id}/payments` | `platform.billing.record` | Header `Idempotency-Key`. `{planCode, months 1-36, amount, method CASH|BANK_TRANSFER, receivedOn?, note?}`. Ghi khoản thu và gia hạn trong một transaction. 201 mới, 200 gửi lại, 409 khóa dùng cho nội dung khác hoặc trung tâm đã lưu trữ |
| POST | `/payments/{id}/void` | `platform.billing.void` | `{reason: WRONG_AMOUNT|WRONG_CENTER|DUPLICATE|REFUNDED|OTHER}` → `{payment, subscriptionRestored}`. Không xóa. 409 nếu đã hủy hoặc có khoản mới hơn nối tiếp lên nó |
| GET | `/settings` | `platform.tenant.read` | `{trialDays, trialPlanCode, expiringDays, version}` |
| PUT | `/settings` | `platform.settings.manage` | Dùng thử 1-90 ngày, gói có thu phí; mốc sắp hết hạn 1-60. 409 khi `version` cũ |
| PUT | `/plans/{code}` | `platform.settings.manage` | `{studentLimit|null, monthlyPrice, version, name?, isActive?}`. Hạn mức áp dụng ngay; gói FREE giá phải bằng 0. Không ngừng bán được gói FREE và gói đang dùng thử |
| POST | `/plans` | `platform.settings.manage` | `{code, name, studentLimit|null, monthlyPrice > 0}` → 201; 409 trùng mã. Không xóa gói |
| GET | `/backups?page=&size=` | `platform.backup.read` | Lịch sử, `lastSuccessAt`, `stale` (quá 24 giờ), `workerAlive`. Chỉ có tên tệp |
| POST | `/backups` | `platform.backup.manage` | Ghi yêu cầu cho worker; 409 nếu đang có yêu cầu chờ/chạy. Không có endpoint tải hay khôi phục |
| GET | `/support-cases?status=&tenantId=` và `/support-cases/{id}` | `platform.support.read` | Việc chưa xong lên trước |
| POST | `/support-cases`, `/support-cases/{id}/notes` | `platform.support.manage` | Ghi chú chỉ thêm |
| PATCH | `/support-cases/{id}` | `platform.support.manage` | `{status: OPEN|IN_PROGRESS|DONE, version}` |

## Chăm hạn, doanh thu, người dùng và theo dõi lỗi (2026-12-08, tiền tố `/api/v1/platform`)

`confirmation` = `{password, mfaCode?}` của người đang thao tác; sai → 400 `REQUEST_REJECTED`.

| Method | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/tenants/{id}/fee-reminder?planCode=&months=` | `platform.billing.read` | Tin nhắc phí và `qrSvg` (VietQR; null khi chưa khai tài khoản nhận). Không gửi tin tự động |
| GET | `/revenue?months=1..36` | `platform.billing.read` | `{totalAmount, payments, months[], plans[]}`; tháng không thu vẫn có dòng 0 |
| PUT | `/settings/bank-account` | `platform.settings.manage` | `{bankBin, bankName, accountNumber, accountName, version}`; `version` dùng chung với `/settings` |
| POST | `/users` | `platform.user.manage` | `{identifier, displayName}` → 201 `{account, passwordLink}`, `no-store` |
| POST | `/admins` | `platform.access.manage` | `{identifier, displayName?, confirmation}`; chỉ tài khoản mới hoặc không thuộc trung tâm nào |
| POST | `/admins/{userId}/remove` | `platform.access.manage` | `{confirmation}`; không gỡ chính mình; thu hồi phiên |
| POST | `/tenants/{id}/owners` | `platform.owner.manage` | `{identifier, displayName?, confirmation}` → `{tenant, passwordLink}`; trung tâm lưu trữ bị từ chối |
| POST | `/tenants/{id}/owners/{userId}/remove` | `platform.owner.manage` | `{confirmation}`; giữ ít nhất một chủ |
| GET | `/errors?status=&source=&q=&page=&size=` | `platform.diagnostics.read` | `q` 32 ký tự hex được hiểu là traceId |
| GET | `/errors/{id}` | `platform.diagnostics.read` | Nhóm lỗi và các lần xảy ra gần nhất |
| POST | `/errors/{id}/status` | `platform.diagnostics.manage` | `{status: OPEN|RESOLVED|IGNORED}`; lỗi đã xử lý mà tái diễn sẽ mở lại |

`POST /api/v1/client-errors` (mọi tài khoản đã đăng nhập, cần CSRF): `{type?, message, stack?, path?, traceId?}` → 204; quá 10 lần/phút bị bỏ qua.

Danh sách thuê bao nay trả thêm `planCode`; `/settings` trả thêm bốn trường ngân hàng; `/system/health` trả thêm `server`, `requests`, `pools`, `openErrors`, `lastBackupAt`.

## Hồ sơ trung tâm và chăm sóc khách (2026-12-08, tiền tố `/api/v1/platform`)

| Method | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/tenants/{id}/usage` | `platform.tenant.read` | `{activeStudents|null, studentLimit|null, planName, activeMembers, lastSignInAt|null}`; chỉ con số. `activeStudents` null khi trung tâm không hoạt động hoặc không đọc được |
| GET | `/tenants/{id}/care-notes` | `platform.support.read` | 100 ghi chú mới nhất |
| POST | `/tenants/{id}/care-notes` | `platform.support.manage` | `{body, followUpOn?}` → 201. Ngày hẹn từ hôm nay, trong 2 năm |
| GET | `/care-notes/due` | `platform.support.read` | `{items[≤20], total}`: lịch hẹn đã đến ngày, chưa làm, trừ trung tâm đã lưu trữ |
| POST | `/care-notes/{noteId}/done` | `platform.support.manage` | 409 nếu không có lịch hẹn đang chờ. Nội dung ghi chú không sửa, không xóa được |

## Phiếu thu, xuất CSV, thông báo (2026-12-08)

| Method | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/api/v1/platform/payments/{id}` | `platform.billing.read` | Một khoản thu để in; có `code` (PT-xxxxxxxx) và `listAmount` (null với khoản cũ) |
| GET | `/api/v1/platform/tenants/{id}/payments/preview?...&discountPercent=0..99` | `platform.billing.record` | Thêm `listAmount`; `suggestedAmount` là giá sau giảm, làm tròn đến đồng |
| GET | `/api/v1/platform/payments.csv?tenantId=&month=` | `platform.billing.read` | UTF-8 có BOM, `no-store`, chống công thức; 400 khi quá 5000 dòng; audit `saas_payment.exported` |
| GET | `/api/v1/platform/subscriptions.csv?state=` | `platform.tenant.read` | Như trên, kèm người và số điện thoại liên hệ; audit `subscription.exported` |
| GET | `/api/v1/platform/announcements?page=&size=` | `platform.support.read` | `state`: SCHEDULED, ACTIVE, ENDED, STOPPED |
| POST | `/api/v1/platform/announcements` | `platform.announcement.manage` | `{tenantId|null, audience STAFF|MANAGERS, level INFO|WARNING, title ≤150, body ≤1000, startsOn?, endsOn}` → 201 |
| POST | `/api/v1/platform/announcements/{id}/stop` | `platform.announcement.manage` | 409 nếu đã gỡ. Không sửa, không xóa |
| GET | `/api/v1/tenants/{tenantId}/announcements` | `branch.read` (mọi nhân sự, không gồm phụ huynh) | Tối đa 5 thông báo đang hiện `[{id, level, title, body, endsOn}]`; MANAGERS chỉ trả cho OWNER, MANAGER |

## Danh sách gộp cho Management Portal (2026-12-08, `/api/v1/tenants/{tenantId}`)

Chỉ đọc. Trường người gọi không được xem trả `null`. Giáo viên chỉ thấy lớp được phân công và học viên của các lớp đó.

| Phương thức | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/classes/overview?status=&q=&page=&size=` | `class.read` | Mỗi lớp: `studentCount`, `teacherNames` (cần `teacher.read`), `nextSession`, `pendingSessionCount` và `oldestPendingSession` (buổi của ngày trước còn chưa chốt) |
| GET | `/students/overview?status=&q=&classId=&hasDebt=&page=&size=` | `student.read` | `classes`, `guardian` (cần `guardian.read`), `outstandingAmount` (cần `tuition.read`; `hasDebt=true` thiếu quyền → 403). `q` tìm tên, số học viên và số phụ huynh (khi có quyền) |

## Hai bảng phân quyền (2026-12-08, ADR-028)

Nhân viên ClassOS, tiền tố `/api/v1/platform/access`, quyền `platform.access.manage` (chỉ Toàn quyền). `confirmation` = `{password, mfaCode?}`.

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `` | `{items[{code, requires[]}], basePermission, roles[{id, name, permissions[], version, memberCount}], staff[{userId, displayName, email, phone, status, isFullAdmin, roleIds[]}]}` |
| POST | `/roles` | `{name, confirmation}`; tối đa 20 vai; 409 trùng tên |
| PUT | `/roles` | `{roles[{id, name, permissions[], version}], confirmation}`; lưu cả lô; 409 khi `version` cũ |
| POST | `/roles/{id}/delete` | `{confirmation}`; 409 khi còn người giữ |
| POST | `/staff` | `{identifier, displayName?, roleIds[], confirmation}` → 201 `{overview, passwordLink|null}`; 409 nếu đã là nhân viên hoặc đang thuộc một trung tâm |
| PUT | `/staff/{userId}` | `{roleIds[], confirmation}`; rỗng = gỡ và đăng xuất |

Trung tâm, tiền tố `/api/v1/tenants/{tenantId}/roles`, quyền `membership.manage` (chỉ Chủ). Mọi lời gọi trả cả bảng `{roles[{key, name|null, isSystem, isLocked, dataScope, permissions[], defaultPermissions[], version, memberCount}], organizationItems[], assignedClassItems[]}`.

| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `` | Thứ tự: OWNER, MANAGER, TEACHER, ACCOUNTANT, vai tự thêm |
| PUT | `/system/{MANAGER\|TEACHER\|ACCOUNTANT}` | `{permissions[], version}`; gửi đúng bộ mặc định = khôi phục |
| POST | `` | `{name, dataScope: ORGANIZATION|ASSIGNED_CLASSES}`; tối đa 20 |
| PUT | `/{roleId}` | `{name, permissions[], version}`; phạm vi không đổi được |
| POST | `/{roleId}/delete` | 409 khi còn người giữ |

Nhân sự: `POST /members` và `PUT /members/{userId}/roles` nhận thêm `customRoleIds[]`; mục thành viên trả thêm `customRoles[{id, name, dataScope}]`. `teacherId` hợp lệ với TEACHER hoặc vai tự thêm phạm vi lớp được giao.

Quyền platform đổi so với các mục ở trên: thuê bao `platform.subscription.manage`; xem tài khoản `platform.user.read`; cấp link và gỡ MFA `platform.user.recover`; thêm gỡ quản trị `platform.access.manage`.

## Vận hành khách hàng (2026-12-08, tiền tố `/api/v1`)

**Số điện thoại, email đã có tài khoản:** tạo tổ chức, duyệt đăng ký, thêm chủ và thêm nhân sự trả 409 `ACCOUNT_EXISTS` (detail nêu tên người đó) và không ghi gì, trừ khi body có `useExistingAccount: true`. Đăng ký chờ duyệt trả thêm `existingAccountName`. Trang đăng ký công khai không cho biết số đã có tài khoản hay chưa.

| Method | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/platform/tenants/{id}/members?guardians=&q=&page=&size=` | `platform.user.read` | `guardians=false`: nhân sự; `true`: phụ huynh. Mỗi người: `userId, displayName, email, phone, accountStatus, roles, customRoles, lastSignInAt, hasMfa, otherTenants` |
| POST | `/platform/tenants/{id}/members` | `platform.owner.manage` | `{identifier, displayName?, roles[], confirmation}`, vai `MANAGER|TEACHER|ACCOUNTANT` → 201 `{passwordLink|null}`, `no-store`. 409 với tài khoản nhân viên ClassOS |
| POST | `/platform/tenants/{id}/members/{userId}/remove` | `platform.owner.manage` | `{confirmation}` → 204. Còn là phụ huynh thì giữ vai đó. 409 với chủ trung tâm |
| GET | `/platform/customer-health` | `platform.tenant.read` | `{items[], isTruncated}`; chỉ con số, trung tâm cần chú ý xếp trước |
| GET | `/platform/renewals?months=1..36` | `platform.billing.read` | `{months, expiringDays, totalAmount, isTruncated, items[]}`; tiền là chuỗi số nguyên đồng |
| POST | `/platform/tenants/{id}/fee-reminder/sent` | `platform.billing.record` | 204; 409 khi gói không sắp hoặc đã hết hạn. Audit `renewal.reminded` |
| POST | `/auth/registration-requests` | **Công khai** (CSRF, giới hạn theo IP) | `{centerName, contactName, phone, email?, note?}` → 204. 429 khi đã có 200 đăng ký đang chờ |
| GET | `/platform/registration-requests?status=PENDING|APPROVED|REJECTED` | `platform.tenant.read` | Phân trang |
| POST | `/platform/registration-requests/{id}/approve` | `platform.tenant.manage` | Body như tạo tổ chức → 201 chi tiết tổ chức. 409 khi đã xử lý hoặc slug trùng (đăng ký vẫn chờ) |
| POST | `/platform/registration-requests/{id}/reject` | `platform.tenant.manage` | `{reason: DUPLICATE|UNREACHABLE|SPAM|NOT_SUITABLE|OTHER}` → 204 |

## Cấp lại mật khẩu từ trung tâm (2026-12-09, ADR-029, tiền tố `/api/v1/tenants/{tenantId}`)

| Endpoint | Quyền | Ghi chú |
|---|---|---|
| `POST /members/{userId}/password-link` `{password, mfaCode?}` | `membership.manage` | 201 `{token, expiresAt}`, `no-store`. Mật khẩu người cấp sai → 400. Tài khoản không được phép → 409 |
| `POST /guardians/{id}/account/password-link` `{password, mfaCode?}` | `guardian.manage` | Như trên; người giám hộ chưa có tài khoản → 409 |
