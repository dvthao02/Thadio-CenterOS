# ClassOS — Project Blueprint & Engineering Instructions

> Phiên bản 0.3 | Trạng thái: đề xuất thiết kế, dự án Greenfield | Ngôn ngữ trao đổi: tiếng Việt
>
> File này là điểm bắt đầu chung cho người phát triển, Codex và Claude Code. Đặt tại thư mục gốc repository. Không coi nội dung là mã nguồn đã triển khai, yêu cầu khách hàng đã xác nhận hoặc kết quả kiểm thử.

## 0. Cách làm việc với dự án

- Product Owner (người dùng) quyết định nghiệp vụ, kiến trúc, phạm vi và duyệt thay đổi.
- AI đóng vai trò trợ lý phân tích, lập trình, kiểm thử hoặc reviewer; giải thích để người dùng hiểu và có thể tự làm.
- Mỗi phiên chỉ xử lý một task được chọn. Không tự động triển khai toàn bộ SaaS.
- Đầu phiên: đọc file này, `docs/PROGRESS.md`, `docs/TASKS.md` nếu đã tồn tại; kiểm tra thư mục hiện tại và Git nếu đã khởi tạo.
- Đề xuất kế hoạch ngắn, file dự kiến thay đổi, tiêu chí hoàn thành và rủi ro. Chờ người dùng duyệt trước khi sửa mã nguồn. Khi người dùng đã duyệt một phạm vi cụ thể, không yêu cầu duyệt lại các bước nhỏ nằm trong phạm vi đó.
- Cuối phiên: giải thích luồng xử lý, các file thay đổi, lệnh kiểm tra thực sự chạy, kết quả, vấn đề chưa giải quyết và task tiếp theo. Cập nhật tài liệu tiến độ sau khi được phép sửa file.
- Không tự quyết nghiệp vụ chưa rõ. Ghi câu hỏi vào `docs/OPEN_QUESTIONS.md`; phân biệt yêu cầu đã duyệt với giả định.
- **Decision Gate bắt buộc**: trước khi viết bất kỳ dòng code, khởi tạo project hay thêm dependency nào, kiểm tra `docs/DECISIONS.md` đã có quyết định được duyệt cho (1) lựa chọn công nghệ — §3.1 và (2) quy tắc đặt tên — §3.2 chưa. Nếu chưa, **dừng lại và hỏi người dùng** theo đúng quy trình trong các mục đó, chờ câu trả lời rồi mới làm tiếp. Không tự chọn "mặc định đề xuất" thay người dùng.
- Ưu tiên giải thích nguyên lý trước khi đưa code nếu người dùng đang học. Có thể đưa bài tập nhỏ để người dùng tự viết, rồi review.
- Không tự commit, push, deploy, đổi stack, thêm dependency lớn hoặc chạy thao tác phá hủy dữ liệu nếu chưa được duyệt.
- Không để hai agent sửa cùng một working tree đồng thời. Có thể dùng nhánh/worktree riêng nếu cần.

### Prompt mở đầu dành cho Claude Code hoặc Codex

```text
Đọc AGENTS.md trong thư mục gốc của ClassOS.
Đây là dự án Greenfield. Tôi muốn vừa học vừa xây dựng từng phần.
Kiểm tra trạng thái thư mục và những tài liệu hiện có, không giả định đã có code.
Hãy bắt đầu TASK-001, chỉ phân tích và lập kế hoạch, chưa sửa file.
Giải thích cho tôi các quyết định bằng tiếng Việt, không tự ý mở rộng phạm vi.
Trước khi làm, kiểm tra Decision Gate (§3.1 công nghệ, §3.2 quy tắc đặt tên); nếu chưa được chốt, hãy hỏi tôi chọn rồi mới tiếp tục.
Chỉ thực hiện sau khi tôi duyệt. Cuối mỗi task hãy báo kết quả kiểm tra thực tế.
```

### Dùng chung với Claude Code

Codex đọc `AGENTS.md` ở thư mục gốc theo cơ chế hướng dẫn repository. Với Claude Code, tạo thêm `CLAUDE.md` ở thư mục gốc với nội dung sau để import file này:

```markdown
@AGENTS.md
```

Nếu agent không tự nạp file, yêu cầu nó đọc trực tiếp `AGENTS.md` trong prompt. Hướng dẫn bằng Markdown không thay thế quyền truy cập, kiểm thử hay review của con người.

## 1. Product vision (PRD rút gọn)

ClassOS là nền tảng SaaS quản lý hoạt động giáo dục ngoài nhà trường: gia sư cá nhân, lớp dạy thêm, trung tâm ngoại ngữ, năng khiếu và chuỗi trung tâm nhiều chi nhánh.

Vấn đề: giáo viên và chủ trung tâm dùng sổ giấy, Excel, tin nhắn rời rạc để quản lý học viên, lịch học, điểm danh, học phí và công nợ. ClassOS tập trung các quy trình này vào một hệ thống, giúp giảm nhập liệu lặp lại và giúp phụ huynh tra cứu thông tin của con.

Giá trị cốt lõi của MVP: **Điểm danh → Tính học phí → Gửi thông báo → Ghi nhận thanh toán.**

Khách hàng đầu tiên: giáo viên cá nhân hoặc trung tâm nhỏ, sau đó mở rộng. Chưa xây marketplace, LMS đầy đủ, AI, chấm công/lương phức tạp hoặc hệ thống kế toán tổng hợp trong MVP.

Thành công của pilot: có 3–5 giáo viên dùng thử; hoàn tất một chu kỳ điểm danh và thu học phí thực tế; ghi lại thời gian thao tác, lỗi và phản hồi; xác minh sự sẵn sàng trả tiền. Đây là mục tiêu đề xuất, chưa có khách hàng xác nhận.

## 2. Ba cổng ứng dụng

| Portal | Người dùng | Chức năng |
|---|---|---|
| Admin Portal (vùng `platform`) | Nhân sự vận hành ClassOS | Tenant, gói dịch vụ, thuê bao, provisioning, migration, audit, trạng thái hệ thống |
| Management Portal (vùng `management`) | Chủ tổ chức, quản lý, giáo viên, kế toán | Học viên, người giám hộ, lớp, lịch học, điểm danh, học phí, thu tiền, báo cáo |
| Learning Portal (vùng `learning`) | Học sinh, người học, phụ huynh/người giám hộ được cấp quyền | Lịch học, chuyên cần, khoản phải thu, lịch sử thanh toán, thông báo |

Ba cổng độc lập về phạm vi quyền. MVP dùng **một** ứng dụng Next.js với ba route group (ADR-018); tách thành nhiều ứng dụng/deployment chỉ khi có nhu cầu thực tế. Không dựa vào route group hay ẩn nút frontend để bảo mật API. Tên vùng dùng thống nhất ở backend (`platform`, `management`, `learning`), frontend (route group) và tài liệu; không dùng `family`, `parent`, `member`, `center`, `workspace` làm tên vùng. Vai trò nghiệp vụ `GUARDIAN` giữ nguyên; người dùng Learning Portal không mặc định là phụ huynh (học sinh, người học trưởng thành có thể được thêm sau, chưa thuộc MVP).

Tên miền minh họa: `admin.classos.vn`, `app.classos.vn`, `parent.classos.vn` (nháp cũ; hướng mới là mỗi tenant một subdomain, xem `docs/OPEN_QUESTIONS.md`). Chưa xác minh hoặc đăng ký tên miền.

## 3. Technology stack (ADR-001, đề xuất thay thế Rust v0.2 — chờ người dùng chốt qua Decision Gate §3.1)

| Thành phần | Lựa chọn |
|---|---|
| FE | Next.js App Router, TypeScript, Tailwind CSS, shadcn/ui |
| BE | Java 21 LTS làm baseline đề xuất, Spring Boot phiên bản tương thích |
| Build | Maven Wrapper |
| SQL | MyBatis Spring Boot Starter, Mapper Interface + XML |
| Mapping DTO | MapStruct |
| DB | PostgreSQL, Schema-per-Tenant |
| Connection pool | HikariCP |
| Migration | Flyway, bộ migration platform và tenant riêng |
| Security | Spring Security, RBAC + data scope |
| Validation | Jakarta Bean Validation |
| API | REST, OpenAPI, SpringDoc tương thích |
| Test | JUnit Jupiter, Mockito, Testcontainers PostgreSQL |
| Kiến trúc | Modular Monolith, Package by Feature, Layered Architecture, DDD Lite khi cần |
| DevOps | Git, Docker Compose, GitHub Actions, reverse proxy HTTPS khi triển khai |

Không dùng Python, Rust backend, microservices, Kafka, Redis, Kubernetes trong MVP nếu chưa có quyết định mới. Không áp dụng mọi design pattern cho mọi module. Chốt và khóa phiên bản dependency sau khi kiểm tra compatibility matrix chính thức tại TASK-004; không tự động lấy bản mới nhất.

Next.js phụ trách giao diện và có thể làm proxy/BFF mỏng khi cần; Spring Boot là nơi duy nhất quyết định nghiệp vụ, quyền truy cập và truy vấn DB. Không đặt logic tính học phí hoặc SQL nghiệp vụ trong Next.js.

### 3.1 Decision Gate A — Lựa chọn công nghệ (hỏi người dùng trước khi làm)

Bảng ở §3 là **Phương án A (baseline đề xuất)**, chưa phải quyết định cuối. Hành trình "nghiệp vụ → hệ thống" chỉ bắt đầu sau khi người dùng chọn một trong ba phương án dưới đây. Đánh giá là nhận định đề xuất của người soạn tài liệu, chưa kiểm chứng bằng pilot; phiên bản thư viện/dịch vụ phải đối chiếu tài liệu chính thức tại thời điểm chốt.

| | **A. Java Modular Monolith** (baseline) | **B. Full-stack TypeScript** | **C. Next.js + Supabase (BaaS)** |
|---|---|---|---|
| Stack | Next.js + Spring Boot 21 + MyBatis + Flyway + PostgreSQL | Next.js + NestJS + PostgreSQL (Kysely hoặc Drizzle) + migration tool tương đương | Next.js + Supabase (PostgreSQL, Auth, Row Level Security) + Edge/DB function cho nghiệp vụ cần thiết |
| Tenancy | Schema-per-Tenant, `search_path` transaction-local (§6) | Giữ Schema-per-Tenant; ORM cần hỗ trợ đổi schema theo transaction (tránh ORM khó làm việc này) | Shared schema + cột `tenant_id` + RLS; tách tenant bằng chính sách DB, không bằng schema |
| Hợp với nghiệp vụ | Mạnh nhất cho học phí/công nợ: transaction, BigDecimal, kiểm thử Testcontainers | Tốt; cần kỷ luật kiểu dữ liệu tiền (decimal, không `number`) | Tốt cho CRUD, điểm danh; nghiệp vụ tài chính phức tạp phải viết bằng SQL function/Edge, khó test hơn |
| Tốc độ tới pilot | Chậm nhất (nhiều boilerplate, nhiều khái niệm) | Trung bình–nhanh (một ngôn ngữ, chia sẻ type FE/BE) | Nhanh nhất (auth, DB, API có sẵn) |
| Độ khó học | Cao: Java, Spring, MyBatis, Maven | Trung bình: TypeScript, NestJS | Thấp–trung bình, nhưng cần hiểu kỹ RLS để không lộ dữ liệu |
| Cách ly tenant | Mạnh nếu làm đúng, nhưng không phải ranh giới cứng (§6.3) | Tương tự A | Phụ thuộc hoàn toàn vào đúng RLS; lỗi policy = lộ dữ liệu giữa tenant |
| Vận hành / chi phí | Tự vận hành JVM + Postgres | Tự vận hành Node + Postgres | Ít vận hành hơn; phụ thuộc nhà cung cấp, cần kiểm tra giá/giới hạn/vị trí dữ liệu |
| Rủi ro chính | Học lâu, dễ sa vào hạ tầng trước khi có người dùng | ORM/tenant switching và quy tắc tiền dễ sai nếu thiếu kỷ luật | Khóa nhà cung cấp, logic phân tán trong DB, khó chuyển sang A/B sau này |
| Nên chọn khi | Mục tiêu dài hạn, muốn học Java/Spring, cần độ chắc chắn tài chính và cách ly cao | Muốn một ngôn ngữ, tự làm một mình, vẫn giữ kiến trúc §4/§6 | Ưu tiên có sản phẩm thử cho 3–5 giáo viên nhanh nhất, chấp nhận đổi kiến trúc khi mở rộng |

**Đề xuất mặc định (chỉ để tham khảo):** A, vì nhất quán với toàn bộ tài liệu hiện tại và với mục tiêu "học để làm chủ". Chọn B nếu muốn giảm số ngôn ngữ; chọn C nếu mục tiêu số một là thử thị trường trong thời gian ngắn.

**Quy trình AI phải làm:**
1. Trình bày lại ba phương án (có thể rút gọn theo ngữ cảnh) và nêu tác động của mỗi phương án lên các mục §3, §4, §6, §7, §10 và roadmap §12.
2. Hỏi người dùng chọn A, B, C hoặc kết hợp khác (ưu tiên công cụ hỏi lựa chọn có sẵn; nếu không có, hỏi bằng văn bản). Có thể hỏi thêm: kinh nghiệm hiện tại của người dùng, ngân sách hạ tầng, hạn chót pilot.
3. **Dừng và chờ trả lời.** Không bắt đầu TASK-003 trở đi, không tạo project, không thêm dependency khi chưa có lựa chọn.
4. Ghi quyết định vào `docs/DECISIONS.md` (ADR-001: bối cảnh, phương án đã xét, lựa chọn, lý do, đánh đổi, ngày, trạng thái Approved).
5. Nếu chọn B hoặc C: đề xuất danh sách chỗ trong AGENTS.md cần sửa (stack §3, kiến trúc §4, tenancy §6, cấu trúc §7, test §10, task §12) và chỉ sửa sau khi người dùng duyệt. Cho đến lúc đó, các mục mâu thuẫn không có hiệu lực với phương án đã chọn.
6. Chỉ khi ADR-001 được duyệt mới chuyển sang Decision Gate B (§3.2).

### 3.2 Decision Gate B — Quy tắc đặt tên biến và định danh (hỏi người dùng trước khi viết code)

Quy tắc đặt tên phải được chốt một lần, ghi vào `docs/CONVENTIONS.md`, rồi áp dụng nhất quán cho code, DB, API và test. Người dùng đang học nên mỗi hạng mục nêu lựa chọn kèm lý do; cột "gợi ý" chỉ để tham khảo, không phải quyết định.

| # | Hạng mục | Lựa chọn | Gợi ý |
|---|---|---|---|
| N1 | Ngôn ngữ định danh (biến, class, bảng, API) | (a) Tiếng Anh toàn bộ, giao diện tiếng Việt · (b) Tiếng Việt không dấu cho thuật ngữ nghiệp vụ (`hocVien`) · (c) Tiếng Anh + bảng thuật ngữ Việt–Anh cố định | (a) hoặc (c): dễ tra tài liệu, tránh trộn ngôn ngữ |
| N2 | Từ vựng nghiệp vụ (glossary) | Duyệt bảng bên dưới hoặc chỉnh sửa | Dùng bảng bên dưới |
| N3 | Kiểu chữ theo tầng | (a) Chuẩn ngôn ngữ: Java/TS `camelCase` biến-hàm, `PascalCase` kiểu, `UPPER_SNAKE_CASE` hằng; DB `snake_case`; file FE `kebab-case` · (b) Thống nhất `snake_case` mọi nơi trừ class | (a): theo thông lệ từng hệ sinh thái |
| N4 | Tên trường JSON của API | (a) `camelCase` · (b) `snake_case` | (a) nếu FE là TypeScript; MapStruct/DTO chuyển đổi từ DB `snake_case` |
| N5 | Tên bảng DB | (a) Số nhiều (`students`, `invoices`) · (b) Số ít (`student`) | (a): khớp §6 hiện tại |
| N6 | Biến boolean | (a) Tiền tố `is`/`has`/`can` (`isActive`, `hasDebt`) · (b) Tính từ/trạng thái thuần (`active`) | (a): đọc điều kiện rõ nghĩa |
| N7 | Hậu tố kiểu dữ liệu thời gian và tiền | (a) `…At` = thời điểm (TIMESTAMPTZ, `createdAt`), `…Date` = ngày nghiệp vụ (DATE), `…Amount` = tiền (decimal), `…Id` = UUID · (b) Không dùng hậu tố bắt buộc | (a): tránh nhầm DATE/TIMESTAMPTZ và tiền |
| N8 | Hậu tố lớp | Bảng hậu tố: `…Controller`, `…Service`, `…Request`/`…Response` (DTO), `…Mapper` (MyBatis), `…Converter` (MapStruct, tránh trùng tên `Mapper`), entity không hậu tố | Dùng bảng này nếu chọn phương án A; B/C sẽ điều chỉnh tương ứng |
| N9 | Giá trị enum/trạng thái | (a) `UPPER_SNAKE_CASE` tiếng Anh (`ABSENT_EXCUSED`), lưu text + CHECK · (b) Mã số | (a): khớp §5.3/§5.5 |
| N10 | Tên test | (a) `shouldXxxWhenYyy` · (b) `given_when_then` · (c) Mô tả câu đầy đủ (`@DisplayName`) | (a) kèm `@DisplayName` tiếng Việt nếu muốn |
| N11 | Git: nhánh và commit | (a) `feature/TASK-018-attendance` + Conventional Commits · (b) Tự do | (a); AI vẫn không tự commit khi chưa được duyệt |

**Bảng thuật ngữ đề xuất (N2):**

| Tiếng Việt | Định danh đề xuất | Lưu ý |
|---|---|---|
| Học viên | `student` | |
| Phụ huynh / người giám hộ | `guardian` | Liên kết qua `student_guardians` |
| Lớp | `classroom` (Java/TS), bảng `classes` | `class` là từ khóa trong Java/TS, tránh dùng làm tên biến/kiểu |
| Ghi danh | `enrollment` | |
| Buổi học | `class_session` (đã duyệt) | Tránh nhầm với HTTP session và `platform.sessions` (phiên đăng nhập, giữ nguyên); §6 đã đổi `sessions` → `class_sessions` |
| Điểm danh | `attendance` | |
| Chính sách học phí | `fee_policy` | |
| Hóa đơn / phiếu thu | `invoice` / `payment` | Phiếu thu nội bộ không mặc định là hóa đơn điện tử (§14) |
| Công nợ (còn phải thu) | `outstanding_amount` / `receivable` | Suy ra từ giao dịch, không lưu tay |
| Chi nhánh / giáo viên | `branch` / `teacher` | |

**Quy trình AI phải làm:**
1. Sau khi Decision Gate A đã chốt, trình bày bảng N1–N11 (điều chỉnh theo công nghệ đã chọn, ví dụ N3/N8 cho TypeScript) kèm ví dụ ngắn cho từng lựa chọn.
2. Hỏi người dùng chọn cho từng hạng mục (có thể trả lời gọn, ví dụ "N1=a, N4=a…", hoặc "đồng ý toàn bộ gợi ý"); hỏi thêm nếu có xung đột như `session` hoặc `class`.
3. **Dừng và chờ trả lời.** Không viết code, migration hay tên bảng/API khi chưa có quyết định.
4. Ghi kết quả vào `docs/CONVENTIONS.md` và tham chiếu trong `docs/DECISIONS.md`; sửa các tên đang dùng trong AGENTS.md nếu quyết định khác blueprint (hỏi trước khi sửa).
5. Khi code, tuân thủ quy tắc đã chốt; nếu phát hiện trường hợp quy tắc chưa bao phủ, hỏi người dùng thay vì tự đặt kiểu mới. Review phải kiểm tra tuân thủ quy tắc đặt tên.
6. Chỉ khi cả hai Decision Gate được duyệt mới đi tiếp theo roadmap §12.

## 4. Kiến trúc tổng thể (ADR-002)

```mermaid
flowchart TD
    A[Platform Admin] --> W[Next.js]
    B[Management Portal] --> W
    C[Learning Portal] --> W
    W --> API[Spring Boot REST API]
    API --> SEC[Spring Security and Tenant Resolver]
    SEC --> P[Platform Services]
    SEC --> E[Education and Finance Services]
    P --> PM[Platform MyBatis Mappers]
    E --> TM[Tenant Transaction and MyBatis Mappers]
    PM --> PS[(platform schema)]
    TM --> TS[(tenant schemas)]
    P --> J[Provisioning and Migration Jobs]
    J --> TS
```

Modular Monolith: một backend triển khai cùng nhau, phân module nghiệp vụ rõ ràng. Worker provisioning/migration có thể chạy bằng process riêng của cùng codebase khi cần, với credential riêng; không đưa quyền DDL vào runtime API.

Luồng thông thường: Controller → Service → MyBatis Mapper → PostgreSQL. MapStruct chuyển Entity ↔ DTO. Với nghiệp vụ phức tạp, Service gọi Domain Model/Domain Service và repository adapter khi cần. Transaction nằm ở application/service boundary.

## 5. Nghiệp vụ và phạm vi

| ID | Module | MVP | Mở rộng |
|---|---|---|---|
| M01 | Identity & Access | Đăng nhập, membership, role, permission | MFA cho mọi tài khoản, SSO |
| M02 | Platform & Tenancy | Tenant, tạo schema, trạng thái, migration | Quota, vận hành hàng loạt |
| M03 | Branch | Một chi nhánh mặc định, data scope | Nhiều chi nhánh, phân quyền nâng cao |
| M04 | Student & Guardian | Hồ sơ, liên kết người giám hộ, nhập danh sách | Lịch sử nâng cao |
| M05 | Classroom & Enrollment | Lớp, ghi danh, ngày hiệu lực, trạng thái | Chuyển lớp nâng cao, danh sách chờ |
| M06 | Schedule & Attendance | Buổi học, điểm danh, hủy buổi | Lịch lặp phức tạp, học bù nâng cao |
| M07 | Tuition & Payment | Chính sách theo buổi/tháng, hóa đơn, phiếu thu, công nợ | Theo khóa/gói, tích hợp thanh toán |
| M08 | Learning Portal | Tra cứu có xác thực, chia sẻ thông báo | Bài tập, điểm, nhận xét, thông báo tự động |
| M09 | Report | Báo cáo cơ bản, CSV | Excel nâng cao, dashboard BI |
| M10 | Subscription | Gói dùng thử, gói dịch vụ, kích hoạt thủ công | Thanh toán SaaS tự động |
| M11 | Staff & Payroll | Hồ sơ giáo viên và phân công tối thiểu | Chấm công, lương, thưởng |
| M12 | CRM & Website | Ngoài MVP | Tuyển sinh, landing page, thương hiệu riêng |

### 5.1 Actor và quyền

| Role | Phạm vi |
|---|---|
| PLATFORM_ADMIN | Quản trị SaaS metadata; không mặc định đọc hồ sơ học viên |
| OWNER | Quản trị tổ chức của mình, phân quyền nội bộ |
| MANAGER | Quản lý chi nhánh/lớp trong phạm vi được cấp |
| TEACHER | Lớp được phân công, lịch, điểm danh; không mặc định xem tài chính |
| ACCOUNTANT | Học phí, phiếu thu, công nợ trong phạm vi được cấp |
| GUARDIAN | Chỉ học viên có liên kết giám hộ hợp lệ |

Permission ví dụ: `student.read`, `student.create`, `class.manage`, `attendance.write`, `tuition.finalize`, `payment.record`, `platform.tenant.manage`. Role tập hợp permission; backend kiểm tra cả tenant membership, permission và data scope. Phủ định mặc định. Role platform và tenant không lẫn nhau.

### 5.2 Quy trình A — Đăng ký tổ chức

1. Tạo/xác thực tài khoản chủ tổ chức.
2. Tạo tenant trong `platform.tenants`, membership OWNER và provision job.
3. Worker tạo schema với tên ngẫu nhiên do server sinh (§6), chạy Flyway, tạo chi nhánh mặc định.
4. Kiểm tra schema, version, quyền, dữ liệu khởi tạo.
5. Chuyển trạng thái ACTIVE khi thành công; nếu lỗi ghi FAILED, cho retry an toàn.
6. Owner tạo lớp, nhập học viên và thiết lập học phí.

### 5.3 Quy trình B — Lớp học và điểm danh

1. Tạo lớp, phân công giáo viên, cấu hình lịch và học phí.
2. Ghi danh học viên; quản lý hiệu lực ghi danh.
3. Tạo buổi học; khi diễn ra, giáo viên mở điểm danh.
4. Ghi nhận từng học viên: PRESENT, ABSENT_EXCUSED, ABSENT_UNEXCUSED, LATE; chưa điểm danh khác vắng.
5. Lưu và chốt buổi; buổi bị hủy không tự động thu phí.
6. Điều chỉnh sau chốt cần permission, lý do, audit và xử lý ảnh hưởng hóa đơn.

### 5.4 Quy trình C — Học phí và thanh toán

1. Gán chính sách học phí cho ghi danh, có ngày hiệu lực.
2. Tạo hóa đơn nháp theo kỳ, lấy dữ liệu buổi học hợp lệ hoặc mức phí tháng.
3. Kiểm tra line item, giảm giá/điều chỉnh được phép, công nợ.
4. Chốt hóa đơn với snapshot mức giá và dòng tính phí.
5. Gửi thông báo cho phụ huynh; thanh toán MVP bằng tiền mặt/chuyển khoản và ghi nhận thủ công.
6. Hỗ trợ thu một phần; tính số còn phải thu từ giao dịch đã ghi nhận hợp lệ.
7. Không sửa/xóa lịch sử tài chính âm thầm; điều chỉnh bằng giao dịch có liên kết và audit.

Ví dụ minh họa: 8 buổi × 150.000đ = 1.200.000đ. Đã thu 500.000đ thì còn 700.000đ. Đây chỉ là ví dụ chính sách tính theo buổi có mặt; phải chốt quy tắc nghỉ, học bù và đi muộn với người dùng trước khi code.

### 5.5 Quy tắc nghiệp vụ (BRD/SRS rút gọn)

| ID | Quy tắc đề xuất |
|---|---|
| BR-001 | Một tổ chức là một tenant; nhiều chi nhánh cùng tenant/schema. |
| BR-002 | Một tài khoản có thể thuộc nhiều tổ chức; quyền theo membership của tenant hiện tại. |
| BR-003 | Không tạo trùng ghi danh đang hoạt động cho cùng học viên/lớp. Quy tắc tái ghi danh cần xác nhận. |
| BR-004 | Mỗi buổi và ghi danh có tối đa một bản điểm danh; kiểm tra ghi danh còn hiệu lực. |
| BR-005 | Phí lịch sử dùng snapshot chính sách tại thời điểm phù hợp, không tính lại theo giá mới một cách âm thầm. |
| BR-006 | Không tạo trùng hóa đơn cùng phạm vi và kỳ tính; tạo lại nháp phải idempotent. |
| BR-007 | Tiền dùng BigDecimal/NUMERIC chính xác, không float/double; quy tắc làm tròn VND cần chốt. |
| BR-008 | Hóa đơn đã chốt không sửa line item trực tiếp; điều chỉnh, hủy, hoàn tiền có lý do và audit. |
| BR-009 | Ghi nhận thanh toán và phân bổ công nợ trong cùng transaction; chống ghi trùng và thu vượt ngoài quy tắc. |
| BR-010 | Phụ huynh không được truy cập hồ sơ học viên chỉ bằng việc đoán ID hoặc sở hữu link công khai. |
| BR-011 | Hủy/ngừng thuê bao không tự xóa schema; chính sách thời gian đọc/xuất dữ liệu cần xác nhận. |
| BR-012 | Tiền thuê bao ClassOS và tiền học phí của trung tâm là hai luồng tài chính độc lập. |
| BR-013 | Không xóa cứng dữ liệu nghiệp vụ liên quan lịch sử khi chưa đánh giá retention và nghĩa vụ bảo vệ dữ liệu. |

Trạng thái gợi ý: Tenant `PROVISIONING/ACTIVE/FAILED/SUSPENDED/ARCHIVED`; lớp `DRAFT/ACTIVE/COMPLETED/ARCHIVED`; buổi học `SCHEDULED/COMPLETED/CANCELLED`; hóa đơn `DRAFT/ISSUED/VOID`. Trạng thái thanh toán `UNPAID/PARTIAL/PAID` được suy ra từ số tiền hợp lệ. Cần chốt transition và ngoại lệ trong BRD trước implementation.

## 6. PostgreSQL Schema-per-Tenant (ADR-003)

```text
classos_db
  platform
    users, credentials, sessions
    tenants, memberships, roles, permissions, role_permissions
    membership_roles, membership_scopes
    plans, subscriptions, saas_payments
    provision_jobs, migration_jobs, audit_events
    flyway_schema_history
  tn<6 ký tự ngẫu nhiên>   (ví dụ tnk7m2qx)
    branches, teachers, students, guardians, student_guardians
    classes, class_teachers, enrollments, class_sessions, attendance
    fee_policies, enrollment_fee_policies
    invoices, invoice_items, payments, payment_allocations
    audit_events, flyway_schema_history
  tn<6 ký tự ngẫu nhiên khác>
    ... cùng cấu trúc ...
```

Tên schema nội bộ (đã duyệt 2026-12-03): `tn` + 6 ký tự ngẫu nhiên `[a-z0-9]`, tổng 8 ký tự, do server sinh (ví dụ `tnk7m2qx`). Không lấy từ tên tổ chức, tên chủ, slug, header hoặc query của client; không đổi sau khi tạo. Cột `platform.tenants.schema_name` có ràng buộc UNIQUE; nếu trùng thì sinh lại. Tra schema thuộc về ai chỉ qua registry, không đọc từ tên. Platform có một registry tenant/schema duy nhất. Tổ chức nhỏ vẫn có một branch mặc định.

### 6.1 ERD logic ban đầu

```mermaid
erDiagram
    USERS ||--o{ MEMBERSHIPS : joins
    TENANTS ||--o{ MEMBERSHIPS : has
    TENANTS ||--o{ SUBSCRIPTIONS : subscribes
    PLANS ||--o{ SUBSCRIPTIONS : defines
    BRANCHES ||--o{ CLASSES : hosts
    CLASSES ||--o{ CLASS_TEACHERS : assigns
    TEACHERS ||--o{ CLASS_TEACHERS : teaches
    STUDENTS ||--o{ ENROLLMENTS : joins
    CLASSES ||--o{ ENROLLMENTS : contains
    CLASSES ||--o{ CLASS_SESSIONS : schedules
    CLASS_SESSIONS ||--o{ ATTENDANCE : records
    ENROLLMENTS ||--o{ ATTENDANCE : tracks
    STUDENTS ||--o{ STUDENT_GUARDIANS : links
    GUARDIANS ||--o{ STUDENT_GUARDIANS : represents
    ENROLLMENTS ||--o{ ENROLLMENT_FEE_POLICIES : uses
    FEE_POLICIES ||--o{ ENROLLMENT_FEE_POLICIES : applies
    STUDENTS ||--o{ INVOICES : owes
    INVOICES ||--o{ INVOICE_ITEMS : contains
    INVOICES ||--o{ PAYMENT_ALLOCATIONS : receives
    PAYMENTS ||--o{ PAYMENT_ALLOCATIONS : allocates
```

Nhóm USERS/TENANTS/PLANS là platform; phần còn lại là tenant-local. Sơ đồ chưa phải ERD vật lý. Khi thiết kế FK/constraint, cần đảm bảo attendance thuộc đúng lớp của enrollment và session; allocation không tham chiếu hóa đơn của học viên khác ngoài chính sách được duyệt. Liên kết user_id giữa platform và tenant cần quyết định rõ về FK, vòng đời tài khoản, export/restore; tránh phụ thuộc chéo schema không cần thiết.

### 6.2 Data dictionary tối thiểu

| Bảng | Cột/trách nhiệm chính |
|---|---|
| platform.tenants | id, slug, schema_name, status, created_at |
| platform.memberships | id, tenant_id, user_id, status; unique tenant/user |
| platform.provision_jobs | id, tenant_id, status, attempts, error_code, timestamps |
| students | id, full_name, status, created_at, updated_at, version |
| classes | id, branch_id, name, status |
| enrollments | id, student_id, class_id, effective_from/to, status |
| class_sessions | id, class_id, starts_at, ends_at, status |
| attendance | id, class_session_id, enrollment_id, status, marked_by, marked_at |
| fee_policies | id, type, amount, currency, version/effective dates |
| invoices | id, student_id, billing_period, status, currency, total, issued_at |
| invoice_items | id, invoice_id, source reference, description, quantity, unit_amount, amount, policy snapshot |
| payments | id, amount, currency, method, recorded_by, recorded_at, idempotency reference |
| payment_allocations | payment_id, invoice_id, allocated_amount |

UUID, snake_case, DATE cho ngày nghiệp vụ, TIMESTAMPTZ cho thời điểm, múi giờ mặc định Asia/Ho_Chi_Minh có cấu hình theo tổ chức. NUMERIC với precision/scale được chốt trong thiết kế vật lý. Constraint UNIQUE/FK/CHECK, version cho optimistic locking nơi cần. Không soft-delete mọi bảng một cách máy móc. Index theo truy vấn và constraint thực tế.

### 6.3 Tenant isolation — bắt buộc trước nghiệp vụ thật

- Xác thực user; lấy tenant ID từ route hoặc context đã chọn, kiểm tra membership và trạng thái từ platform. Không tin client cung cấp schema_name, role, branch scope.
- Platform mapper sử dụng tên bảng được qualify `platform.*`; tenant mapper chỉ chạy trong tenant transaction hợp lệ.
- Thiết lập `search_path` transaction-local trên đúng JDBC connection mà MyBatis sử dụng, trước truy vấn tenant đầu tiên. Có thể dùng `set_config('search_path', ?, true)` với giá trị do server tạo và kiểm soát; không ghép input client vào SQL. Không đặt writable/untrusted schemas vào search_path. Xem xét explicit qualification cho đối tượng hệ thống và loại bỏ fallback nguy hiểm (kể cả temporary schema; thu hồi TEMP nếu không cần).
- Thiết lập qua một transaction boundary/helper thống nhất, được kiểm thử cùng Spring transaction manager và MyBatis SqlSessionFactory trên đúng DataSource. Không dựa vào ThreadLocal đơn lẻ để đảm bảo DB isolation. Không chuyển tenant giữa transaction đang chạy; xử lý propagation, async jobs, exception và rollback rõ ràng.
- Không đặt schema session-wide rồi trả connection về pool. Không dùng một pool cho mỗi tenant ở MVP. Tắt MyBatis second-level cache; bảo đảm local cache không tái sử dụng giữa tenant context khác nhau.
- Tách database role: migration/provisioning có DDL; platform runtime chỉ metadata cần thiết; tenant runtime không có DDL, không mặc định quyền platform. Có thể dùng các pool giới hạn theo role, không theo số tenant. Thu hồi quyền CREATE không cần thiết, không dùng superuser làm app runtime.
- Nếu tenant runtime role được cấp đọc/ghi mọi schema tenant, schema-per-tenant và search_path **không phải security boundary cứng**. Một lỗi SQL có thể vượt schema. Phải kiểm thử isolation và ghi nhận rủi ro; nếu yêu cầu cách ly mạnh hơn, đánh giá role-per-tenant hoặc database-per-tenant với ADR riêng.
- Mọi ID đối tượng, branch scope, teacher assignment, guardian relationship phải kiểm tra phía backend. Không chỉ kiểm tra role chung.
- Test PostgreSQL thật: tenant A/B cùng ID dữ liệu, pool size 1, truy vấn xen kẽ, rollback, concurrent requests, missing tenant, tenant giả, sai membership, background job, thao tác ngoài transaction. Không tiếp tục nghiệp vụ thật nếu test này chưa đạt.

### 6.4 Provisioning và Migration

```text
backend/src/main/resources/db/migration/
  platform/V001__identity_and_tenants.sql
  platform/V002__plans_and_subscriptions.sql
  tenant/V001__branches.sql
  tenant/V002__students_and_guardians.sql
  tenant/V003__classes_and_enrollments.sql
  ...
```

Hai bộ migration và lịch sử Flyway riêng. Platform migration chạy có kiểm soát; tenant migration chạy theo schema với `defaultSchema` và locations riêng, qua worker credential. Dùng lock/idempotency để không tạo tenant đồng thời hai lần. Retry phải kiểm tra trạng thái thực, không xóa schema để làm lại tùy tiện. Chỉ ACTIVE khi khởi tạo và migration thành công. Không sửa migration đã apply; tạo migration mới. Trước rollout nhiều tenant: backup, canary, giới hạn concurrency, ghi version/lỗi, đánh giá app tương thích schema cũ/mới; khi không tương thích, chặn tenant bị ảnh hưởng cho đến khi khôi phục. Không tự động chạy Flyway clean trên môi trường có dữ liệu thật.

## 7. Source code mục tiêu (không tạo toàn bộ ngay; ADR-018)

Chỉ tạo package/module khi có nghiệp vụ thật. Tên vùng thống nhất: `platform` (Admin Portal), `management` (Management Portal), `learning` (Learning Portal).

```text
classos/
  AGENTS.md  CLAUDE.md  README.md  .gitignore  .env.example  compose.yml
  classOS.code-workspace
  docs/
  infra/
  frontend/                     # một ứng dụng Next.js (TASK-013), chưa tạo
    src/
      app/                      # route group không tạo URL segment: thiết kế URL rõ ràng
        (public)/               # /
        (auth)/                 # /login
        (platform)/             # Admin Portal
        (management)/           # /manage/...
        (learning)/             # /learning/...
      features/{platform,management,learning}/
      components/  hooks/  lib/  services/  types/  styles/
    public/  package.json
  backend/
    pom.xml  mvnw  mvnw.cmd
    src/main/java/com/classos/
      ClassOsApplication.java
      # --- bốn module nền (không phụ thuộc cổng) ---
      common/                   # lỗi chuẩn, web (traceId, phân trang), auth (AuthenticatedUser), persistence (pool platform)
      tenancy/                  # tenant context, TenantRegistry, TenantTransactionManager, search_path
        registry/               #   Tenant, TenantStatus, TenantMapper (dữ liệu đăng ký tenant, schema platform)
      audit/                    # platform.audit_events, ghi cùng transaction
      identity/
        account/                #   người dùng, mật khẩu, phiên đăng nhập, AuthProperties
        membership/             #   membership, role, AccessService
        access/                 #   Permission, DataScope, AccessContext
      security/                 # bộ lọc, @Require...Permission, kiểm quyền
      # --- ba vùng ---
      platform/                 # Admin Portal
        tenant/ provisioning/ migration/    # (sau này: subscription, billing, setting)
      management/               # Management Portal: nghiệp vụ trong schema tenant (từ TASK-014)
        branch/ student/ guardian/ teacher/ classroom/ enrollment/ schedule/ attendance/ invoice/ payment/ report/
      learning/                 # Learning Portal: lớp API mỏng, gọi lại service của management
    src/main/resources/
      mapper/platform/  mapper/tenant/
      db/migration/platform/  db/migration/tenant/
      application.yml
    src/test/java/com/classos/
  .github/                      # CI (sau này)
```

**Hướng phụ thuộc (được ArchUnit bảo vệ trong `ArchitectureTest`):** `common ← tenancy`, `common ← audit`, `tenancy, audit ← identity ← security ← platform`; `management` dùng nền (không dùng `platform`); `learning` dùng nền và service công khai của `management` (không chạm Mapper của `management`). Không có vòng phụ thuộc. `audit` nằm cấp cao (không trong `platform`) vì `identity` ghi audit trong cùng transaction.

**Hai nhóm mapper:** pool platform quét `platform`, `audit`, `tenancy.registry`, `identity` (XML ở `mapper/platform`); pool tenant quét `management`, `learning` (XML ở `mapper/tenant`). Hai nhóm không giao nhau.

**Cấu trúc bên trong một module:** module hiện có giữ phẳng theo tính năng. Module mới từ TASK-014 có thể dùng `controller/ service/ mapper/ entity/ dto/{request,response}/ converter/ validator/` khi đủ lớn; không bắt buộc, không tạo interface/abstraction nếu không có giá trị.

Ví dụ module `student`: controller, service, mapper, converter, entity, dto/request, dto/response. Không cần interface Service + ServiceImpl mặc định. MyBatis `@Mapper` là `org.apache.ibatis.annotations.Mapper`, MapStruct là `org.mapstruct.Mapper`. Converter không tự gán quyền/tenant hoặc copy trường nhạy cảm từ request; service quản lý field phía server. Mapper dùng `#{...}` bind parameter; sort column và identifier động chỉ từ whitelist server. Không dùng `${...}` với input người dùng.

Design patterns: MVC, Service Layer, Data Mapper, DTO, DI; Strategy cho học phí (theo buổi/tháng/khóa), state transition cho hóa đơn; Adapter/Outbox khi tích hợp bên ngoài thật sự cần. Không mặc định dùng CQRS, Event Sourcing hay Generic Repository.

## 8. API contract rút gọn (OpenAPI sẽ bổ sung)

| Method | Endpoint mẫu | Quyền/phạm vi |
|---|---|---|
| POST | /api/v1/auth/login | Công khai có rate limit |
| POST | /api/v1/auth/logout | Đã xác thực |
| GET | /api/v1/auth/me | Tài khoản hiện tại |
| POST | /api/v1/platform/tenants | Platform admin hoặc luồng onboarding riêng |
| GET | /api/v1/platform/tenants | platform.tenant.read |
| POST | /api/v1/platform/tenants/{id}/retry-provision | platform.tenant.manage |
| GET/POST | /api/v1/tenants/{tenantId}/students | student.read/create + scope |
| PATCH | /api/v1/tenants/{tenantId}/students/{id} | student.update + scope |
| GET/POST | /api/v1/tenants/{tenantId}/classes | class.read/manage + scope |
| POST | /api/v1/tenants/{tenantId}/classes/{id}/enrollments | enrollment.manage |
| PUT | /api/v1/tenants/{tenantId}/class-sessions/{id}/attendance | attendance.write + assignment |
| POST | /api/v1/tenants/{tenantId}/invoices/drafts | tuition.manage |
| POST | /api/v1/tenants/{tenantId}/invoices/{id}/finalize | tuition.finalize |
| POST | /api/v1/tenants/{tenantId}/payments | payment.record + idempotency |
| GET | /api/v1/tenants/{tenantId}/learning/children | guardian relationship |

API naming ở đây là đề xuất; hợp đồng chính thức đặt tại `docs/openapi.yaml`. Dùng HTTP status phù hợp, validation server-side, pagination và filter có giới hạn. Lỗi dùng Problem Details (RFC 9457), code ổn định, traceId, không lộ stacktrace hay SQL. Dữ liệu tiền truyền theo quy ước nhất quán (ví dụ decimal string + currency), không làm tròn bằng JavaScript float.

Authentication MVP đề xuất session cookie HttpOnly, Secure khi HTTPS, SameSite phù hợp và CSRF protection. Cùng origin qua reverse proxy để đơn giản CORS/session; nếu tách host phải thiết kế lại chính sách cookie và auth flow. Không lưu token dài hạn trong localStorage. Hash password bằng encoder phù hợp, rate limit login, rotation/invalidation session, MFA cho platform admin trước khi mở production. Chốt cơ chế mời/xác thực phụ huynh riêng; link thông báo không tự cấp quyền toàn bộ hồ sơ.

## 9. UI/UX scope

| Portal | Màn hình MVP |
|---|---|
| Platform (Admin Portal) | Login, tenant list/detail, provisioning status/retry, plan/subscription, migration status, audit |
| Management | Dashboard, danh sách học viên, lớp, lịch học, điểm danh mobile-first, học phí, công nợ, thu tiền, settings |
| Learning | Xác thực, chọn học sinh (khi là người giám hộ), lịch học, chuyên cần, hóa đơn và lịch sử thu tiền |

Ưu tiên luồng điểm danh ít thao tác, lỗi hiển thị rõ, loading/empty state, bàn phím, responsive và khả năng truy cập. Import CSV/Excel ở giai đoạn sau khi CRUD ổn định; preview lỗi từng dòng và không ghi dữ liệu âm thầm. Không hiển thị PII thật trong mockup, demo hoặc test fixture.

## 10. Kiểm thử và Definition of Done

| Test ID | Kịch bản bắt buộc |
|---|---|
| SEC-001 | Không đăng nhập không truy cập API riêng tư. |
| SEC-002 | User tenant A không đọc/sửa dữ liệu B dù biết UUID. |
| SEC-003 | Hikari pool size 1: A → B → A, rollback và exception không leak context. |
| SEC-004 | Không tenant context hoặc tenant bị khóa: fail closed; async job phải resolve context riêng. |
| SEC-005 | Giáo viên không điểm danh lớp chưa được phân công; phụ huynh không xem con người khác. |
| SEC-006 | Platform admin thông thường không đọc dữ liệu học viên; runtime role không có DDL. |
| DB-001 | Provision hai lần/concurrent không tạo trùng schema hay dữ liệu mặc định. |
| DB-002 | Migration lỗi ghi trạng thái; retry an toàn; dữ liệu tenant khác không bị đổi. |
| EDU-001 | Ghi danh trùng và điểm danh trùng bị chặn; buổi hủy không tự tính tiền. |
| FIN-001 | Tính học phí đúng theo policy đã duyệt, snapshot giữ nguyên khi đổi mức giá. |
| FIN-002 | Hai lần tạo hóa đơn cùng kỳ hoặc retry không sinh trùng. |
| FIN-003 | Thanh toán một phần, trả đủ, lỗi giữa transaction và ghi nhận đồng thời. |
| FIN-004 | Hóa đơn đã chốt không bị sửa trái phép, adjustment có audit. |
| OPS-001 | Restore backup thử trong môi trường cô lập; xác minh tenant, dữ liệu và version. |

Unit test cho domain rules; integration test với PostgreSQL thật qua Testcontainers; API security test; E2E cho luồng nghiệp vụ. Không dùng H2 thay thế test isolation/schema PostgreSQL. Test có dữ liệu giả lập. Không skip/disable test để báo xanh.

Lệnh dự kiến sau khi đã khởi tạo và cấu hình project:

```bash
# Backend, chạy trong backend/
./mvnw verify
# Windows PowerShell: .\mvnw.cmd verify

# Frontend, chạy trong frontend/ sau khi khai báo script
pnpm lint
pnpm typecheck
pnpm test
pnpm build

git status --short
git diff --stat
```

DoD: acceptance criteria đạt; test liên quan thực sự chạy và ghi kết quả; không có lỗi nghiêm trọng còn mở; review tenant isolation/authorization nếu ảnh hưởng; migration và tài liệu cập nhật; người dùng hiểu thay đổi. Nếu thiếu Docker, runtime hoặc công cụ thì báo blocker và không đánh dấu pass.

## 11. Bảo mật, vận hành và dữ liệu cá nhân

- Không commit `.env`, credential, token, file chứa PII; `.env.example` chỉ placeholder.
- HTTPS production, DB private network, database user ít quyền, giới hạn request/upload, dependency scanning, log có traceId và redact PII.
- Audit hành động tài chính, thay quyền, provision/migration, thao tác hỗ trợ đặc biệt; không ghi mật khẩu hoặc token.
- Backup định kỳ, mã hóa, bản sao ngoài máy chính, diễn tập restore. Restore một tenant cần kế hoạch riêng vì liên kết platform và dữ liệu file; không khẳng định schema dump là đầy đủ trước khi kiểm chứng. Chốt RPO/RTO sau khảo sát.
- Có export dữ liệu, retention, xóa dữ liệu và xử lý yêu cầu của chủ thể dữ liệu. Dữ liệu trẻ em/phụ huynh cần hạn chế thu thập và quyền truy cập, có cơ chế pháp lý phù hợp. Rà soát pháp luật Việt Nam hiện hành và nghĩa vụ của bên kiểm soát/xử lý dữ liệu trước pilot thật; tài liệu này không phải tư vấn pháp lý.
- Tách môi trường local/staging/production; không dùng dữ liệu thật ở local. Không mở public port PostgreSQL production.

## 12. Roadmap từng task (Backlog ban đầu)

Mỗi task dưới đây là một đơn vị phạm vi; có thể tách nhỏ hơn khi học. Tất cả trạng thái ban đầu TODO, chưa có code/test. Thứ tự là đề xuất và có dependency. Không nhảy qua tenant isolation gate.

| ID | Task | Acceptance criteria tối thiểu |
|---|---|---|
| TASK-001 | Phân tích yêu cầu và pilot persona | Xác định actor, luồng A/B/C, câu hỏi nghiệp vụ; người dùng duyệt phạm vi MVP. |
| TASK-002 | Chốt ADR và mô hình DB logic | Người dùng chọn công nghệ qua Decision Gate A (§3.1) và quy tắc đặt tên qua Decision Gate B (§3.2), ghi vào DECISIONS.md/CONVENTIONS.md; quyết định tenant boundary, auth, permissions; ERD logic và rủi ro được review. |
| TASK-003 | Khởi tạo repository và tài liệu | Git, README, AGENTS, CLAUDE, docs/TASKS, PROGRESS, DECISIONS; không có secret. |
| TASK-004 | Bootstrap Java Spring Boot | Maven Wrapper, version tương thích, health endpoint, test smoke chạy. |
| TASK-005 | PostgreSQL local và Flyway platform | Compose khởi động DB; migration platform chạy bằng role thích hợp; test schema. |
| TASK-006 | MyBatis + MapStruct + error handling | Mapper XML truy vấn thử platform, DTO mapping, validation/lỗi chuẩn, test. |
| TASK-007 | Authentication | Login/logout/me, password hashing, session và CSRF, security test. |
| TASK-008 | Membership và RBAC | Role/permission, tenant membership, deny mặc định; test quyền. |
| TASK-009 | Tenant registry và Admin API | Tạo/list/detail tenant, trạng thái, schema_name nội bộ unique, audit. |
| TASK-010 | Tenant provisioning | Worker tạo schema, migration, seed, retry và lock; không ACTIVE trước khi hoàn tất. |
| TASK-011 | Tenant context và transaction | Context server-side trên đúng connection, fail closed, migration/runtime role tách. |
| TASK-012 | Tenant isolation gate | SEC-002/003/004/006 và DB-001/002 qua test thật; review độc lập. |
| TASK-013 | Next.js shell | Login UI, layout ba portal, API client, error/loading, route guard UX. |
| TASK-014 | Branch & Teacher | Branch mặc định, hồ sơ và assignment cơ bản, scope test. |
| TASK-015 | Student & Guardian | CRUD, liên kết giám hộ, validation và phân quyền, UI cơ bản. |
| TASK-016 | Classroom & Enrollment | Lớp, ghi danh theo hiệu lực, chống trùng; test. |
| TASK-017 | Schedule | Tạo/sửa/hủy buổi theo quy tắc, timezone, test. |
| TASK-018 | Attendance | Điểm danh theo buổi, chống trùng, teacher scope, audit và UI mobile. |
| TASK-019 | Fee policy | Policy theo buổi/tháng, hiệu lực, BigDecimal, test domain. |
| TASK-020 | Invoice calculation | Draft, line item snapshot, kỳ tính, chống trùng; FIN-001/002. |
| TASK-021 | Invoice finalization | State transition, permission, adjustment audit; FIN-004. |
| TASK-022 | Payment & Allocation | Thu một phần/đủ, transaction, idempotency, FIN-003. |
| TASK-023 | Reports & Export | Báo cáo cơ bản, CSV có phân quyền; không lộ tenant khác. |
| TASK-024 | Learning Portal | Luồng xác thực, liên kết giám hộ, lịch/điểm danh/hóa đơn; SEC-005. |
| TASK-025 | Platform Admin UI & Subscription | Danh sách tenant, retry, migration status, gói dùng thử/quota thủ công. |
| TASK-026 | Operational hardening | Audit, backup/restore, monitoring, MFA admin, secret management, privacy review. |
| TASK-027 | End-to-end & Pilot | Luồng A/B/C hoàn chỉnh staging, test kết quả, phản hồi pilot và quyết định go/no-go. |

Không lấy số task làm cam kết thời gian. Người mới có thể thực hiện từng bước trong nhiều tháng, dừng lại để học Java, Spring, SQL và HTTP khi cần.

## 13. Bộ tài liệu cần xây dần

| File trong docs/ | Nội dung |
|---|---|
| PRODUCT.md | PRD, persona, phạm vi, success metrics |
| BRD.md | Nghiệp vụ, use case, flow, quy tắc, ngoại lệ |
| SRS.md | Functional/non-functional requirements, acceptance criteria |
| ARCHITECTURE.md | Sơ đồ component, module, deployment, data flow |
| DATABASE.md | ERD vật lý, dictionary, FK/constraint/index, migration |
| SECURITY.md | Threat model, auth, RBAC, tenant isolation, privacy |
| openapi.yaml | API contract có schema và error responses |
| UI_UX.md | Screen list, wireframe, UX flow, responsive |
| TEST_PLAN.md | Test matrix, fixtures, evidence |
| TASKS.md | Backlog, dependency, trạng thái và AC |
| PROGRESS.md | Handover: task hiện tại, file, test, blockers |
| DECISIONS.md | ADR: bối cảnh, lựa chọn, lý do, đánh đổi, trạng thái |
| CONVENTIONS.md | Quy tắc đặt tên biến/bảng/API/test, bảng thuật ngữ Việt–Anh (kết quả Decision Gate B) |
| OPEN_QUESTIONS.md | Câu hỏi nghiệp vụ chưa duyệt |
| OPS_RUNBOOK.md | Deploy, migration, rollback/recovery, backup, incident |
| USER_GUIDE.md | Hướng dẫn giáo viên, chủ trung tâm, phụ huynh |
| PRIVACY.md | Quy trình bảo vệ dữ liệu, cần rà soát pháp lý |

Chưa cần tạo 16 file rỗng. Tạo tài liệu theo task và chuyển chi tiết từ blueprint này sang file tương ứng khi đã duyệt; cập nhật tham chiếu để tránh hai nguồn chân lý mâu thuẫn. ADR đã duyệt và BRD/SRS được duyệt là nguồn yêu cầu chi tiết; nếu khác file này, báo xung đột và hỏi trước khi sửa.

## 14. Câu hỏi cần chốt trước khi code nghiệp vụ liên quan

1. Khách hàng pilot là gia sư cá nhân hay trung tâm nhỏ? Giáo viên đang dùng sổ/Excel như thế nào?
2. Thu học phí theo buổi có mặt, buổi đã lên lịch, tháng hay gói? Nghỉ có phép, đi muộn, học bù, nghỉ lễ tính ra sao?
3. Thu trước hay thu sau? Học viên vào giữa tháng tính prorate không? Giảm giá, hoàn tiền, chuyển lớp, nợ cũ xử lý thế nào?
4. Hóa đơn theo từng ghi danh hay gộp nhiều lớp một học viên? Đánh số và điều chỉnh thế nào? Phiếu thu nội bộ không mặc định là hóa đơn điện tử theo quy định thuế.
5. Phụ huynh xác thực bằng cách nào, có nhiều người giám hộ không, khi mất quyền thì thu hồi ra sao?
6. Chủ trung tâm tự đăng ký hay platform admin duyệt? Gói miễn phí/dùng thử, hết hạn và giới hạn ra sao?
7. Quyền quản lý chi nhánh, giáo viên dạy nhiều lớp và kế toán có xem học viên toàn tổ chức không?
8. Chính sách lưu trữ, export, xóa dữ liệu, backup, khôi phục và điều kiện hỗ trợ kỹ thuật là gì?
9. (Decision Gate A, §3.1) Chọn phương án công nghệ nào: A Java, B Full-stack TypeScript hay C Next.js + Supabase? Kinh nghiệm hiện tại, ngân sách hạ tầng và hạn chót pilot là gì?
10. (Decision Gate B, §3.2) Chọn quy tắc đặt tên N1–N11 nào, và `session` có đổi thành `class_session` không?

## 15. Mô hình kinh doanh (giả thuyết, không phải dự báo)

- Bắt đầu bán cho giáo viên cá nhân với phí thuê bao nhỏ hoặc phí thiết lập theo yêu cầu; thử nghiệm trước khi đầu tư thanh toán tự động.
- Gói tham khảo từ thảo luận: Free 20 học viên; Teacher 99.000đ/tháng; Center 399.000đ/tháng; Enterprise 1.490.000đ/tháng. Chưa xác nhận willingness-to-pay, chi phí hoặc quota cụ thể; không hardcode giá vào nghiệp vụ.
- Có thể nhận freelance tùy biến báo cáo, website tuyển sinh, import dữ liệu và triển khai theo hợp đồng. Không fork riêng toàn bộ codebase cho mỗi khách hàng nếu có thể dùng cấu hình/module; tuân thủ thỏa thuận sở hữu trí tuệ.

## 16. Handover mẫu cho phiên tiếp theo

```markdown
# ClassOS Progress

- Current phase: Discovery
- Current task: TASK-001
- Status: TODO
- Approved decisions: chưa ghi nhận ADR được duyệt riêng
- Decision Gate A (công nghệ, §3.1): đã chốt phương án A (Java Spring Boot) — ADR-001 trong docs/DECISIONS.md
- Decision Gate B (quy tắc đặt tên, §3.2): đã chốt N1–N11 theo gợi ý, `sessions` → `class_sessions` — docs/CONVENTIONS.md
- Implemented source: chưa có bằng chứng triển khai
- Changed files: ghi theo thực tế
- Verification: chưa chạy test ứng dụng
- Blockers: cần xác nhận nghiệp vụ pilot và môi trường phát triển
- Next task: TASK-002 sau khi TASK-001 được duyệt
```

Prompt cho phiên sau:

```text
Đọc AGENTS.md và các tài liệu tiến độ hiện có. Kiểm tra Git và file thực tế.
Cho tôi biết task hiện tại, điều đã làm, điều chưa làm và đề xuất bước nhỏ tiếp theo.
Giải thích để tôi hiểu; chưa sửa code nếu tôi chưa duyệt phạm vi.
```

## 17. Tài liệu tham khảo chính thức để đối chiếu khi triển khai

- Java: https://dev.java/learn/
- Spring Boot: https://docs.spring.io/spring-boot/
- Spring Security: https://docs.spring.io/spring-security/reference/
- MyBatis: https://mybatis.org/mybatis-3/
- MyBatis-Spring: https://mybatis.org/spring/
- MapStruct: https://mapstruct.org/documentation/stable/reference/html/
- PostgreSQL schemas: https://www.postgresql.org/docs/current/ddl-schemas.html
- PostgreSQL SET: https://www.postgresql.org/docs/current/sql-set.html
- Flyway: https://documentation.red-gate.com/flyway
- Testcontainers: https://java.testcontainers.org/
- Next.js: https://nextjs.org/docs

Các đường dẫn là điểm tham khảo; khi chọn phiên bản hoặc viết cấu hình cụ thể, đối chiếu tài liệu tương ứng với phiên bản đã khóa. Không coi blueprint là cấu hình đã kiểm thử.

---

**Nguyên tắc cuối:** Làm nhỏ, hiểu rõ, kiểm thử thật, bán thử sớm. Dùng AI để hỗ trợ tư duy chứ không thay thế tư duy. ClassOS là dự án học tập và sản phẩm kinh doanh dài hạn; không cần hoàn thành toàn bộ trong một phiên.
