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

Giá trị enum: `status` hồ sơ `ACTIVE|ARCHIVED`; liên kết `ACTIVE|REVOKED`; `relationship` `FATHER|MOTHER|GRANDPARENT|SIBLING|RELATIVE|OTHER`. Ngày sinh `YYYY-MM-DD`, phải ở quá khứ. Điện thoại 8–20 ký tự. Một học viên có nhiều người giám hộ, tối đa một người chính.

Lớp: `status` `DRAFT|ACTIVE|COMPLETED|ARCHIVED`; chuyển hợp lệ: DRAFT→ACTIVE|ARCHIVED, ACTIVE→COMPLETED|ARCHIVED, COMPLETED→ACTIVE|ARCHIVED; ARCHIVED là cuối (không sửa/phân công/ghi danh được → 409; chuyển sai → 409). Ghi danh `ACTIVE|ENDED`: trùng ghi danh ACTIVE cùng học viên/lớp → 409 (BR-003); sau khi kết thúc được ghi danh lại (tạo bản ghi mới); chỉ ghi danh vào lớp DRAFT/ACTIVE và học viên chưa lưu trữ (409); `effectiveTo` trước `effectiveFrom` → 400. Phân công giáo viên: chỉ giáo viên đang hoạt động (409), lớp chưa lưu trữ. **Phạm vi dữ liệu**: TEACHER chưa thấy lớp nào (danh sách rỗng, chi tiết 404) cho tới khi có lọc theo phân công (TASK-016A).
