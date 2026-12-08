# OPS_RUNBOOK — Vận hành ClassOS

> Trạng thái: bản nháp theo ủy quyền PO (TASK-026), 2026-12-07. Mô tả những gì **đã kiểm chứng trên máy phát triển** và ghi rõ phần **chưa kiểm chứng**. Chưa có môi trường staging/production nên các bước trên máy khác chưa từng chạy thật. Không phải tư vấn pháp lý.

## 1. Phạm vi và nguyên tắc

- Mọi thứ dưới đây áp dụng cho PostgreSQL chạy trong container `classos-postgres` (`compose.yml`) và backend Spring Boot. Môi trường production chưa tồn tại.
- Dữ liệu sao lưu chứa dữ liệu cá nhân của học viên/phụ huynh → lưu **ngoài repo**, giới hạn quyền, mã hóa khi đưa ra khỏi máy. Script không tự mã hóa hay tự tải đi đâu.
- Không chạy Flyway `clean` trên môi trường có dữ liệu thật. Không sửa migration đã apply; tạo migration mới.
- **RPO/RTO chưa được chốt** (chờ PO). Hiện tại: RPO = tần suất bạn chạy `backup.ps1`; RTO chưa đo.

## 2. Bí mật và cấu hình

| Mục | Quy tắc |
|---|---|
| `.env` | Không commit (đã `.gitignore`). `.env.example` chỉ chứa placeholder. |
| Role DB | `classos_migration` (DDL, chỉ worker/migration), `classos_platform` (runtime metadata), `classos_tenant` (runtime tenant, không DDL). Không dùng superuser làm runtime. |
| Cookie phiên | `Secure` mặc định bật; chỉ tắt ở local HTTP (`classos.security.cookie-secure=false`). |
| Môi trường thật | Đặt `SPRING_PROFILES_ACTIVE=prod` và `CLASSOS_SECURITY_MFA_SECRET_KEY` (base64 32 byte). Profile này ép cookie Secure và bắt buộc MFA cho quản trị; thiếu khóa thì ứng dụng không khởi động. Quản trị đăng nhập lần đầu được đưa tới trang bật MFA. Không dùng profile này ở local HTTP. Biến môi trường cùng tên vẫn ghi đè được file profile: đừng đặt `CLASSOS_SECURITY_COOKIE_SECURE=false` trên máy thật. |
| Xoay vòng | Đổi mật khẩu role bằng `ALTER ROLE ... PASSWORD`, cập nhật `.env`/secret store, khởi động lại API. Chưa có secret manager; cân nhắc khi lên server thật. |
| Kho Maven | Maven in cảnh báo 401 khi tra hai kho Flyway (GitHub Packages, red-gate); build lấy mọi thứ từ Maven Central. Việc chặn các kho này (supply chain) chưa làm. |

## 3. Sao lưu

```powershell
.\infra\ops\backup.ps1 -OutDir D:\classos-backups
```

Tạo ba tệp: `classos-<thời gian>.dump` (pg_dump `-Fc` toàn database: schema `platform` + mọi schema `tn…`), `.globals.sql` (role, **không** mật khẩu), `.dump.sha256`. Khuyến nghị tối thiểu: chạy hằng ngày, giữ bản sao ở máy/ổ khác, mã hóa khi rời máy (ví dụ 7-Zip AES-256 hoặc BitLocker ổ lưu), xoay vòng bản cũ theo chính sách retention (chưa chốt).

Script ghi mỗi lần chạy vào `platform.backup_runs` để màn Backup thấy (từ migration V019).

### Sao lưu theo nút bấm trên Admin Portal

API chỉ ghi yêu cầu; **worker** chạy `pg_dump` bằng role `classos_migration` rồi ghi tệp `classos-<thời gian>-web.dump` + `.sha256`. Cấu hình cho tiến trình worker:

| Biến | Ý nghĩa |
|---|---|
| `CLASSOS_BACKUP_DIR` | Thư mục lưu, ngoài repo. Để trống: yêu cầu bị báo chưa cấu hình |
| `CLASSOS_BACKUP_COMMAND` | Mặc định `pg_dump` (phải đúng phiên bản 18). Máy dev không cài: `docker,exec,-e,PGPASSWORD,classos-postgres,pg_dump` |
| `CLASSOS_BACKUP_DB_HOST`, `_PORT` | Chỉ khi nơi chạy lệnh thấy database ở địa chỉ khác; với lệnh docker ở trên đặt `localhost`, `5432` |

Khác `backup.ps1`: không kèm `.globals.sql` (role), không có khôi phục thử tự động, không xóa bản cũ, không mã hóa. Tệp chứa dữ liệu cá nhân: giới hạn quyền đọc thư mục. Worker chạy sao lưu xong mới nhận job tạo trung tâm tiếp theo.

Chưa làm: lên lịch tự động (Task Scheduler/cron), mã hóa tự động, sao lưu liên tục (WAL/PITR), sao lưu tệp đính kèm (hiện hệ thống chưa lưu tệp).

## 4. Diễn tập khôi phục (OPS-001)

```powershell
.\infra\ops\restore-check.ps1 -Dump D:\classos-backups\classos-<thời gian>.dump
```

Script: kiểm SHA-256 → khôi phục vào database tạm `classos_restore_check` trong cùng container → so số dòng từng bảng của `platform` và mọi schema `tn[a-z0-9]{6}` với database gốc → in số tenant/schema/phiên bản Flyway → luôn xóa database tạm. Database gốc chỉ bị ghi ngày khôi phục thử đạt vào `platform.backup_runs` (bảng này không đem so số dòng).

**Bằng chứng đã có (máy phát triển, 2026-12-07):**
- Lần chạy đúng: 78 bảng khớp số dòng, Flyway platform V009, database tạm đã bị xóa.
- Kiểm thử âm: (a) cố tình lệch số dòng → script báo KHÔNG KHỚP; (b) sửa tệp dump → báo SHA-256 không khớp; cả hai đều dọn database tạm.

**Giới hạn:** diễn tập cùng container/cùng máy; chưa thử khôi phục sang **máy khác** (phần của TASK-027/staging). "Khớp số dòng" không chứng minh nội dung từng dòng giống nhau. Khôi phục **một tenant** riêng lẻ (schema dump + liên kết `platform.memberships`) chưa được thiết kế — cần kế hoạch riêng trước pilot.

### Khôi phục thật (sự cố mất dữ liệu)

1. Dừng API (tránh ghi trong lúc khôi phục).
2. Chọn bản sao lưu cuối cùng còn tốt; chạy `restore-check.ps1` trên nó trước.
3. Tạo database mới, `psql -f <globals.sql>` để dựng role (đặt lại mật khẩu role từ secret), `pg_restore --no-owner --role=… -d <db> <dump>`.
4. Trỏ `.env` sang database mới, khởi động API, kiểm `/actuator/health`, đăng nhập thử, mở một tenant bất kỳ.
5. Ghi sự cố (mục 8).

*(Các bước 3–4 chưa chạy thật trên máy thứ hai; xem giới hạn ở trên.)*

## 5. Migration

- **Platform:** chạy có kiểm soát bằng profile `migrate-platform` (role `classos_migration`).
- **Tenant:** profile `migrate-tenants` chạy Flyway cho từng schema tenant ACTIVE và SUSPENDED, ghi kết quả vào trang Database. Trên môi trường dev, lệnh trả mã 1 vì có một tenant giả (`lop-co-hoa`) không có schema thật — đây là hành vi biết trước, không phải lỗi hồi quy.
- **Trước khi chạy trên dữ liệu thật:** (1) `backup.ps1` + `restore-check.ps1`; (2) chạy thử trên bản khôi phục; (3) chạy một tenant canary; (4) giới hạn đồng thời; (5) ghi version/lỗi; (6) kiểm tra app tương thích schema cũ/mới. Nếu migration lỗi: tenant đó ở trạng thái lỗi, tenant khác không bị ảnh hưởng; sửa bằng migration mới, không sửa file đã apply.
- Mỗi lần `clean verify` xóa `target/classes` → API đang chạy phải khởi động lại.

- **PA-07:** cần `migrate-platform` (V016) trước khi chạy API và worker mới. Worker ghi phiên bản database của các trung tâm khi khởi động; trung tâm đang tạm khóa chỉ mở lại được khi trang Database báo đúng phiên bản.
- **Thứ tự khi bản mới có migration tenant:** sao lưu → `migrate-platform` → `migrate-tenants` → chạy API và worker → xem trang Database. Dòng "Cập nhật lỗi" chỉ mất khi `migrate-tenants` chạy thành công cho trung tâm đó.
- **PA-02:** cần `migrate-platform` (V012) trước khi chạy bản backend mới.
- **PA-05:** cần `migrate-platform` (V015); thiếu thì màn Nhật ký báo không có quyền.
- **PA-04:** cần `migrate-platform` (V014, cấp quyền đổi trạng thái tài khoản); thiếu thì khóa/mở tài khoản trả lỗi 500.
- **PA-03:** cần `migrate-platform` (V013). Để đưa khách mới vào không cần lệnh, worker `provision-worker` phải chạy thường trực như một dịch vụ; nếu không, tổ chức mới đứng ở `PROVISIONING` và chủ chưa đăng nhập được.

## 6. Provisioning tenant thất bại

- Tenant ở trạng thái `FAILED` → dùng `POST /api/v1/platform/tenants/{id}/retry-provision` (cần `platform.tenant.manage`). Retry kiểm tra trạng thái thực; không xóa schema để làm lại.
- Chỉ `ACTIVE` khi tạo schema + migration + dữ liệu mặc định thành công.
- Trang System Health liệt kê việc đang chờ, lỗi, số lần thử và có nút thử lại. Trung tâm đứng mãi ở "Đang chờ" thường là do worker không chạy.

## 7. Giám sát (hiện có / chưa có)

- Có: trang System Health (worker còn sống không, việc tạo database) và trang Database (phiên bản từng trung tâm) trong Admin Portal; `/actuator/health` (public, dùng cho kiểm tra sống), log kèm `traceId` trong lỗi Problem Details, bảng `platform.audit_events` / `audit_events` từng tenant.
- Developer Console (`/platform/errors`): lỗi ERROR của API, worker và lỗi giao diện, gom nhóm, tìm theo traceId, nút Copy Error Report (ADR-024). Giữ 50 lần gần nhất mỗi nhóm.
- Mỗi request `/api/` có một dòng log truy cập kèm `traceId`, `userId`, `tenantId`; 5xx và chậm trên 1 giây ghi WARN. Profile `prod` ghi log JSON (ECS).
- Phiên bản ứng dụng trong báo cáo lỗi lấy từ `classos.app-version`, nếu không có thì phiên bản và giờ build.
- System Health có thêm bộ nhớ, đĩa, số request/lỗi/p95 (từ lúc khởi động, một tiến trình) và pool kết nối.
- Chưa có: lưu metric theo thời gian, cảnh báo tự động (phải mở trang mới thấy), gom log tập trung, cảnh báo dung lượng đĩa/DB. Đề xuất tối thiểu khi lên server: uptime check ngoài + cảnh báo đầy đĩa + cảnh báo `backup.ps1` thất bại.

### Quay lại bản trước

1. Sao lưu và khôi phục thử (mục 3, 4) **trước** khi migrate.
2. Migration chỉ tiến, không có script lùi. Các migration V021–V024 chỉ thêm bảng, cột và quyền nên jar cũ vẫn chạy được với schema mới: dừng API/worker, chạy lại jar của commit trước. Riêng sau V024, jar cũ không biết gói đã ngừng bán nên vẫn cho chọn lại.
3. Chỉ khôi phục database khi dữ liệu đã hỏng; khôi phục làm mất mọi ghi nhận sau thời điểm sao lưu.

## 8. Xử lý sự cố (khung tối thiểu)

1. **Xác định:** triệu chứng, thời điểm, tenant bị ảnh hưởng, `traceId` (tra trong Developer Console).
2. **Khoanh vùng:** nếu nghi lộ dữ liệu giữa tenant → tạm đặt tenant liên quan `SUSPENDED`, giữ log/audit, **không** xóa dữ liệu.
3. **Khắc phục:** theo mục 4–6.
4. **Thông báo:** chủ tổ chức bị ảnh hưởng; nếu liên quan dữ liệu cá nhân cần rà nghĩa vụ thông báo theo pháp luật hiện hành (cần tư vấn pháp lý, chưa có quy trình được duyệt).
5. **Ghi lại:** nguyên nhân gốc, thời gian khôi phục, việc phòng ngừa — thêm vào `docs/PROGRESS.md` hoặc tài liệu sự cố riêng.

## 9. Việc còn mở (cần PO hoặc môi trường thật)

- Chốt RPO/RTO, retention bản sao lưu, nơi lưu ngoài máy.
- Lên lịch + mã hóa sao lưu; thử khôi phục sang máy khác; khôi phục một tenant.
- Secret manager, HTTPS reverse proxy, PostgreSQL không mở public port, giới hạn request/upload.
- Giám sát/cảnh báo; quét dependency (CI).
- Quy trình export/xóa dữ liệu theo yêu cầu chủ thể dữ liệu (xem `docs/OPEN_QUESTIONS.md`, BR-011/BR-013).
