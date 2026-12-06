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
| POST | `/login` | `{identifier, password}` (email hoặc số điện thoại) → `{id, displayName, email, phone}` + cookie phiên; sai → 401 `INVALID_CREDENTIALS` (gộp mọi lý do) |
| POST | `/logout` | 204 |
| GET | `/me` | `{id, displayName, email, phone}` |
| GET | `/memberships` | `[{tenantId, slug, roles[], permissions[]}]` các tổ chức ACTIVE của tôi |
| GET | `/platform-access` | `{permissions: ["platform.tenant.read", ...]}`; rỗng nếu không phải quản trị platform |

## Admin Portal (`/api/v1/platform/tenants`) — cần quyền platform
`GET` (lọc `status`, phân trang), `POST`, `GET /{id}`, `POST /{id}/retry-provision`, `POST /{id}/suspend|reactivate|archive` (body `{reason}` mã cố định). Xem `TenantAdminController`/`TenantAdminIT`.

## Management Portal (`/api/v1/tenants/{tenantId}/...`)
Role → quyền: OWNER mọi quyền; MANAGER vận hành (không chốt hóa đơn/thu tiền); ACCOUNTANT xem học viên/lớp + tài chính; TEACHER điểm danh, xem chi nhánh (KHÔNG xem danh bạ giáo viên; chỉ thấy học viên/người giám hộ thuộc lớp được phân công — hiện chưa có lớp nên danh sách rỗng).

| Tài nguyên | Endpoint | Quyền |
|---|---|---|
| Chi nhánh | `GET /branches` → `[{id,name,isDefault,status,version}]`; `PATCH /branches/{id}` `{name, version}` | `branch.read`; `branch.manage` |
| Giáo viên | `GET /teachers?status=&page=&size=`, `GET /teachers/{id}`, `POST /teachers` `{fullName, phone?, email?}`, `PATCH /teachers/{id}` `{fullName, phone?, email?, version}`, `POST /teachers/{id}/archive|restore` | `teacher.read`; `teacher.manage` |
| Học viên | `GET /students?status=&q=&page=&size=` (q: tìm theo tên, không phân biệt hoa thường), `GET /students/{id}`, `POST /students` `{fullName, birthDate?, phone?, email?, note?}`, `PATCH /students/{id}` (thêm `version`), `POST /students/{id}/archive|restore` | `student.read`; `student.create`; `student.update` |
| Người giám hộ | `GET /guardians?status=&q=&page=&size=`, `GET/POST/PATCH /guardians[/{id}]` `{fullName, phone?, email?}`, `POST /guardians/{id}/archive|restore` | `guardian.manage` |
| Liên kết giám hộ | `GET /students/{studentId}/guardians`; `PUT /students/{studentId}/guardians/{guardianId}` `{relationship, isPrimary}` (thêm hoặc khôi phục liên kết; đặt người chính thì người chính cũ mất cờ); `POST .../{guardianId}/revoke` | `guardian.manage` |
| Lớp | `GET /classes?status=&q=&page=&size=`, `GET /classes/{id}` → `{id, branchId, name, subject, status, startsOn, endsOn, createdAt, updatedAt, version}`; `POST /classes` `{name, subject?, branchId? (mặc định chi nhánh mặc định), startsOn?, endsOn?}` (tạo ở `DRAFT`); `PATCH /classes/{id}` `{name, subject?, startsOn?, endsOn?, version}`; `POST /classes/{id}/status` `{target}` | `class.read`; `class.manage` |
| Giáo viên của lớp | `GET /classes/{classId}/teachers` → `[{teacherId, fullName, status, assignedAt, removedAt}]`; `PUT /classes/{classId}/teachers/{teacherId}` (phân công hoặc phân công lại; 200); `POST .../{teacherId}/remove` (gỡ, giữ lịch sử) | `class.read`; `class.manage` |
| Ghi danh | `GET /classes/{classId}/enrollments?status=`, `GET /students/{studentId}/enrollments` → `[{id, studentId, studentName, classId, effectiveFrom, effectiveTo, status, createdAt, version}]`; `POST /classes/{classId}/enrollments` `{studentId, effectiveFrom? (mặc định hôm nay theo Asia/Ho_Chi_Minh)}` → 201; `POST /classes/{classId}/enrollments/{enrollmentId}/end` `{effectiveTo?}` (body tùy chọn) | `class.read` / `student.read`; `enrollment.manage` |
| Nhân sự (thành viên) | `GET /members` → `[{userId, displayName, email, phone, status, roles[], teacherId, teacherName}]`; `POST /members` `{identifier (email hoặc SĐT của tài khoản đã đăng ký), roles[], teacherId?}` → 201; `PUT /members/{userId}/roles` `{roles[]}`; `PUT /members/{userId}/teacher` `{teacherId}` (bỏ trống/null = gỡ liên kết); `POST /members/{userId}/revoke` | `membership.manage` (chỉ OWNER) |
| Buổi học | `GET /classes/{classId}/sessions?status=&from=&to=&page=&size=` (size mặc định 50); `GET /sessions?from=&to=&classId=&status=&page=&size=` (lịch nhiều lớp: BẮT BUỘC `from`,`to`, tối đa 93 ngày); `GET /classes/{classId}/sessions/{id}` → `{id, classId, className, date, startTime, endTime, startsAt, endsAt, status, note, cancelReason, createdAt, version}`; `POST /classes/{classId}/sessions` `{date, startTime, endTime, note?}` → 201; `POST /classes/{classId}/sessions/generate` `{fromDate, toDate, weekdays[MONDAY..SUNDAY], startTime, endTime}` → `{created, skipped}`; `PATCH /classes/{classId}/sessions/{id}` `{date, startTime, endTime, note?, version}`; `POST /classes/{classId}/sessions/{id}/cancel` `{reason?}` (body tùy chọn) | đọc `class.read`; ghi `schedule.manage` |
| Điểm danh | `GET /classes/{classId}/sessions/{sessionId}/attendance` → `{classId, sessionId, sessionStatus, date, startTime, endTime, totalStudents, markedCount, items:[{enrollmentId, studentId, studentName, status|null, note, markedAt, markedBy}]}`; `PUT .../attendance` `{marks:[{enrollmentId, status, note?}]}` (hàng loạt, ghi đè, idempotent; trả lại bảng điểm danh); `POST .../sessions/{sessionId}/complete` (chốt buổi); `POST .../attendance/adjust` `{reason, marks[]}` (sửa sau khi chốt) | đọc `attendance.read`; ghi/chốt `attendance.write`; điều chỉnh `attendance.adjust` (OWNER, MANAGER) |

Giá trị enum: `status` hồ sơ `ACTIVE|ARCHIVED`; liên kết `ACTIVE|REVOKED`; `relationship` `FATHER|MOTHER|GRANDPARENT|SIBLING|RELATIVE|OTHER`. Ngày sinh `YYYY-MM-DD`, phải ở quá khứ. Điện thoại 8–20 ký tự. Một học viên có nhiều người giám hộ, tối đa một người chính.

Lớp: `status` `DRAFT|ACTIVE|COMPLETED|ARCHIVED`; chuyển hợp lệ: DRAFT→ACTIVE|ARCHIVED, ACTIVE→COMPLETED|ARCHIVED, COMPLETED→ACTIVE|ARCHIVED; ARCHIVED là cuối (không sửa/phân công/ghi danh được → 409; chuyển sai → 409). Ghi danh `ACTIVE|ENDED`: trùng ghi danh ACTIVE cùng học viên/lớp → 409 (BR-003); sau khi kết thúc được ghi danh lại (tạo bản ghi mới); chỉ ghi danh vào lớp DRAFT/ACTIVE và học viên chưa lưu trữ (409); `effectiveTo` trước `effectiveFrom` → 400. Phân công giáo viên: chỉ giáo viên đang hoạt động (409), lớp chưa lưu trữ. **Phạm vi dữ liệu của TEACHER** (TASK-016A): chỉ thấy lớp mình được phân công (phân công ACTIVE, hồ sơ giáo viên ACTIVE gắn với tài khoản qua `PUT /members/{userId}/teacher` hoặc `teacherId` khi thêm), học viên đang ghi danh ACTIVE trong các lớp đó, và ghi danh thuộc các lớp đó; mục ngoài phạm vi trả 404, danh sách chỉ gồm mục trong phạm vi. TEACHER chưa được gắn hồ sơ thì không thấy gì. Phạm vi cập nhật ngay khi ghi danh kết thúc/phân công bị gỡ.

Nhân sự: role cấp được ở cổng quản lý là `OWNER|MANAGER|TEACHER|ACCOUNTANT` (`GUARDIAN` → 400; người giám hộ vào qua Learning Portal). Không tìm thấy tài khoản → 404; đã là thành viên ACTIVE → 409; hồ sơ giáo viên đã gắn tài khoản khác / tài khoản đã gắn hồ sơ khác / hồ sơ lưu trữ → 409; `LAST_OWNER_REQUIRED` (409) khi hạ/thu hồi OWNER cuối cùng. `teacherId` chỉ hợp lệ với role TEACHER (400).

Buổi học: ngày/giờ gửi và nhận theo múi giờ của tổ chức (Asia/Ho_Chi_Minh), `date` `YYYY-MM-DD`, `startTime/endTime` `HH:mm`; `startsAt/endsAt` là thời điểm tuyệt đối ISO-8601. `status` `SCHEDULED|COMPLETED|CANCELLED` (COMPLETED do chốt điểm danh, TASK-018). Chồng giờ hoặc trùng giờ bắt đầu trong cùng lớp (buổi chưa hủy) → 409; buổi đã hủy không chiếm chỗ. Giờ kết thúc phải sau giờ bắt đầu trong cùng ngày, tối đa 12 giờ (400). Lớp `COMPLETED`/`ARCHIVED` không nhận buổi mới (409); lớp `ARCHIVED` không đổi/hủy buổi. Chỉ buổi `SCHEDULED` được sửa/hủy (409 nếu khác). `generate`: tối đa 366 ngày và 200 buổi mỗi lần; buổi trùng/chồng giờ buổi đã có được bỏ qua (`skipped`) nên chạy lại cùng yêu cầu là idempotent. TEACHER chỉ thấy buổi của lớp mình được phân công.

Điểm danh: `status` `PRESENT|ABSENT_EXCUSED|ABSENT_UNEXCUSED|LATE`; `status: null` nghĩa là CHƯA điểm danh (không phải vắng). Danh sách = ghi danh còn hiệu lực trong ngày học (bắt đầu ≤ ngày học ≤ kết thúc nếu có). Chỉ điểm danh được buổi `SCHEDULED`, từ ngày học trở đi (buổi tương lai → 409), lớp chưa lưu trữ; buổi hủy/đã chốt → 409. Ghi danh ngoài danh sách, trùng trong yêu cầu, trạng thái lạ → 400 và không dòng nào được ghi. Chốt buổi chỉ khi mọi học viên trong danh sách đã có trạng thái, nếu không 409 kèm số học viên còn thiếu; chốt xong buổi không sửa/hủy/điểm danh thường được nữa. Sau chốt chỉ `adjust` (cần `attendance.adjust`, bắt buộc `reason`, phải có thay đổi thật nếu không 400); mỗi thay đổi ghi audit trong tenant. Tính phí theo buổi (Q2): PRESENT, LATE, ABSENT_UNEXCUSED tính; ABSENT_EXCUSED không tính. TEACHER chỉ điểm danh/chốt lớp mình được phân công (lớp khác → 404).
