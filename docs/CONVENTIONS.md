# ClassOS — Quy tắc đặt tên

Trạng thái: Approved (2026-12-03). Nguồn quyết định: ADR-002 trong [DECISIONS.md](DECISIONS.md). Gặp trường hợp chưa bao phủ thì hỏi Product Owner, không tự đặt kiểu mới.

## Nguyên tắc nền
- Tên tự giải thích; tránh `data`, `list`, `temp`, `x`, `info`.
- Một khái niệm chỉ một từ (dùng `student`, không lẫn `pupil`/`learner`).
- Hàm là động từ; biến và class là danh từ.

## Quy tắc N1–N11

| # | Hạng mục | Quy tắc | Ví dụ |
|---|---|---|---|
| N1 | Ngôn ngữ định danh | Tiếng Anh cho code, DB, API; giao diện tiếng Việt | `student`, `invoice` |
| N2 | Thuật ngữ | Dùng bảng thuật ngữ bên dưới | |
| N3 | Kiểu chữ | Java: `camelCase` biến/hàm, `PascalCase` kiểu, `UPPER_SNAKE_CASE` hằng. DB: `snake_case`. File/thư mục FE: `kebab-case` | `invoiceTotal`, `InvoiceService`, `MAX_RETRY`, `invoice_total`, `student-list.tsx` |
| N4 | JSON API | `camelCase` | `{ "fullName": "..." }` |
| N5 | Tên bảng | `snake_case`, số nhiều | `students`, `invoices` |
| N6 | Boolean | Tiền tố `is`/`has`/`can` | `isActive`, `hasDebt`, `canEdit` |
| N7 | Hậu tố kiểu dữ liệu | `…At` = thời điểm (TIMESTAMPTZ), `…Date` = ngày nghiệp vụ (DATE), `…Amount` = tiền (decimal chính xác), `…Id` = UUID | `createdAt`, `birthDate`, `totalAmount`, `studentId` |
| N8 | Hậu tố lớp | `…Controller`, `…Service`, `…Request`/`…Response` (DTO), `…Mapper` (MyBatis), `…Converter` (MapStruct); entity không hậu tố | `StudentController`, `CreateStudentRequest`, `StudentMapper`, `StudentConverter` |
| N9 | Enum/trạng thái | `UPPER_SNAKE_CASE` tiếng Anh; lưu text + CHECK constraint | `ABSENT_EXCUSED`, `ISSUED` |
| N10 | Test | Test class: `…Test` (unit), `…IT` (integration, PostgreSQL thật). Test method: `shouldXxxWhenYyy`, kèm `@DisplayName` tiếng Việt | `EnrollmentServiceTest`, `StudentMapperIT`, `shouldRejectEnrollmentWhenStudentAlreadyActiveInClass()` |
| N11 | Git | Nhánh `feature/TASK-xxx-ten-ngan`; commit theo Conventional Commits. AI vẫn không tự commit khi chưa được duyệt | `feature/TASK-018-attendance`, `feat: add attendance form` |

## Tên hàm (động từ)

| Việc làm | Động từ | Ví dụ |
|---|---|---|
| Lấy 1 đối tượng, không có thì lỗi | `get` | `getStudent(id)` |
| Tìm, có thể không có (`Optional`) | `find` | `findStudentByPhone(phone)` |
| Lấy danh sách | `list` | `listClassesByBranch(branchId)` |
| Tạo / sửa / xóa | `create` / `update` / `delete` | `createInvoiceDraft(...)` |
| Tính toán | `calculate` | `calculateTuition(...)` |
| Kiểm tra, ném lỗi nếu sai | `validate` / `ensure` | `ensureEnrollmentActive(...)` |
| Hỏi đúng/sai | `is` / `has` / `can` | `isSessionClosed()` |
| Nghiệp vụ đặc thù | động từ nghiệp vụ | `finalizeInvoice()`, `markAttendance()`, `recordPayment()` |

## Bảng thuật ngữ Việt–Anh

| Tiếng Việt | Định danh | Lưu ý |
|---|---|---|
| Học viên | `student` | |
| Phụ huynh / người giám hộ | `guardian` | Liên kết qua `student_guardians` |
| Lớp | `classroom` (kiểu/biến Java), bảng `classes` | `class` là từ khóa Java/TS, không dùng làm tên biến/kiểu |
| Ghi danh | `enrollment` | |
| Buổi học | `class_session` (bảng `class_sessions`, cột `class_session_id`, API `/class-sessions`) | Không dùng `session` trần; `platform.sessions` là phiên đăng nhập, giữ nguyên |
| Điểm danh | `attendance` | |
| Chính sách học phí | `fee_policy` | |
| Hóa đơn / phiếu thu | `invoice` / `payment` | Phiếu thu nội bộ không mặc định là hóa đơn điện tử |
| Công nợ (còn phải thu) | `outstanding_amount` / `receivable` | Suy ra từ giao dịch, không lưu tay |
| Chi nhánh / giáo viên | `branch` / `teacher` | |

## Định danh bổ sung (ADR-006, Approved 2026-12-03)

| Hạng mục | Quy tắc |
|---|---|
| UUID | v7 cho `id` của dữ liệu nghiệp vụ trong tenant; v4 cho `tenant_id`, `user_id` và token bảo mật. Kiểm tra phiên bản PostgreSQL/thư viện Java hỗ trợ v7 tại TASK-004/005 |
| Khóa DB | Khóa chính luôn là `id`; khóa ngoại là `<thực_thể>_id` |
| Tên ràng buộc | Tiền tố `pk_`, `fk_`, `uq_`, `ck_`, `idx_` (ví dụ `uq_attendance_session_enrollment`) |
| Cột chuẩn | `created_at`, `updated_at` (TIMESTAMPTZ), `version` cho khóa lạc quan ở bảng cần thiết; không áp dụng máy móc cho mọi bảng |
| Flyway | `V001__mo_ta_ngan.sql`, hai bộ `platform/` và `tenant/`, không sửa migration đã chạy |
| URL API | `kebab-case`, số nhiều (`/class-sessions`, `/fee-policies`); tham số path và JSON dùng `camelCase` |
| Mã lỗi | `UPPER_SNAKE_CASE` ổn định (`ENROLLMENT_DUPLICATE`); FE dựa vào mã lỗi, không dựa vào câu chữ |
| Biến môi trường | Tiền tố `CLASSOS_`, `UPPER_SNAKE_CASE` (`CLASSOS_DB_URL`) |
| Package Java | Gốc `com.classos`; ba vùng `platform`, `management`, `learning` và module nền `common`, `tenancy`, `audit`, `identity`, `security` (ADR-018); gói theo tính năng, ví dụ `com.classos.management.student` |
| Thuật ngữ vùng | Tenant = ranh giới cô lập dữ liệu; Organization = tổ chức giáo dục; Account = tài khoản đăng nhập; Membership = quan hệ tài khoản và tổ chức; không dùng `family`, `parent`, `member`, `center`, `workspace` làm tên vùng |
| Tên schema tenant | `tn` + 6 ký tự ngẫu nhiên `[a-z0-9]` (ví dụ `tnk7m2qx`), server sinh, không chứa tên người/tổ chức, bất biến, UNIQUE trong `platform.tenants.schema_name`. Thay `tenant_<32 hex>` ở blueprint ban đầu |

Biến trong code dùng `camelCase` (`studentName`); dấu gạch ngang `-` không hợp lệ trong tên biến Java/TypeScript nên chỉ dùng cho tên file FE, URL và CSS.
