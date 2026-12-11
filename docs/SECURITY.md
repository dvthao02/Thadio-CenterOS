# SECURITY — Hiện trạng bảo mật ClassOS

> Bản nháp theo ủy quyền PO (TASK-026, 2026-12-07). Mô tả **những gì đã triển khai và được test** và **những gì còn thiếu**; không phải threat model đầy đủ, không phải chứng nhận bảo mật, không phải tư vấn pháp lý. Chưa có pentest hay review bảo mật độc lập ngoài review của Codex ở TASK-012 (ADR-019).

## 1. Đã triển khai (kèm bằng chứng test)

| Lĩnh vực | Biện pháp | Test/ADR |
|---|---|---|
| Xác thực | Phiên cookie HttpOnly, Secure (mặc định), SameSite=Lax; token chỉ lưu SHA-256; hết hạn trượt 30 ngày/tuyệt đối 90 ngày | `AuthIT`, ADR-009/013 |
| CSRF | Cookie XSRF + header cho mọi request ghi, kể cả login | `AuthIT` |
| Mật khẩu | bcrypt, chính sách độ dài/độ mạnh, khóa tạm 15 phút sau 5 lần sai, mọi lý do sai trả cùng một lỗi (không dò được tài khoản) | `AuthIT`, `PasswordPolicyTest` |
| MFA | TOTP, bắt buộc với quản trị platform khi bật cấu hình; profile `prod` bật sẵn cùng cookie Secure | `MfaIT`, `TotpTest`, `ProdProfileTest`, ADR-021 |
| Đặt lại mật khẩu | Link một lần (token 256 bit, DB lưu SHA-256, mặc định 24 giờ); dùng xong thu hồi mọi phiên; không cấp cho tài khoản quản trị platform | `PasswordLinkApiIT`, `LoginRateLimitIT` |
| Phân quyền | RBAC + data scope kiểm ở backend; phủ định mặc định; mọi endpoint nghiệp vụ phải có annotation quyền; hai bảng tích quyền có giới hạn cứng ở service và DB (không tự nâng quyền, không gán vai chéo trung tâm) | `RbacMatrixIT`, `AuthorizationCoverageIT`, `PermissionTablesIT`, ADR-028 |
| Cách ly tenant | schema-per-tenant, `search_path` theo transaction, fail closed, pool size 1 xen kẽ | `TenantTransactionIT`, `TenantConcurrencyIT`, `TenantContextFailClosedIT`, `TenantAccessIT` (TASK-012), ADR-017/019 |
| Giới hạn quyền DB | Role migration (DDL) / platform / tenant tách biệt; runtime không có DDL; role tenant bị thu UPDATE/DELETE trên audit | `TenantRoleAdversarialIT` |
| SQL injection | Chỉ `#{}`; test chặn `${}`; test chặn SQL tenant tự chọn schema | `MapperXmlGuardTest`, `TenantMapperSqlGuardTest` |
| Audit | Platform: hành động quản trị/thuê bao/quyền/MFA; tenant: tài chính, điều chỉnh điểm danh | `audit_events`, ADR liên quan |
| Lỗi | Problem Details với mã ổn định + traceId, không lộ stacktrace/SQL | `GlobalExceptionHandlerTest` |
| Tiền | NUMERIC/BigDecimal, không float; idempotency cho thu tiền | test hóa đơn/phiếu thu (FIN-001…004) |
| Bí mật | `.env` không commit; role DB riêng; bí mật TOTP mã hóa AES-GCM | `.gitignore`, ADR-021 |

## 2. Rủi ro đã biết và chấp nhận có điều kiện

- **Schema-per-tenant không phải ranh giới cứng:** role `classos_tenant` đọc/ghi được mọi schema tenant nếu SQL tự ghi tên schema. Bù bằng test chặn SQL trong mapper (ADR-019). Nếu yêu cầu cách ly mạnh hơn → ADR riêng (role/database-per-tenant).
- **Rate limit đăng nhập theo IP** có trong ứng dụng (`LoginRateLimitFilter`, mặc định 30 lần/phút/IP, 429 `RATE_LIMITED`) nhưng bộ đếm nằm trong bộ nhớ một tiến trình: chạy nhiều bản API thì mỗi bản đếm riêng, và phía sau reverse proxy phải bật `trust-forwarded-for` đúng cách (client tự khai được header này). Vẫn nên đặt thêm giới hạn ở reverse proxy; chưa giới hạn các endpoint khác (`/auth/mfa/*`, đổi mật khẩu).
- **Quản trị platform cấp được link đặt mật khẩu cho mọi tài khoản không phải quản trị**, kể cả chủ trung tâm và nhân sự: quản trị xấu hoặc bị chiếm tài khoản có thể chiếm tài khoản đó và đọc dữ liệu học viên. Bù: audit lúc cấp và lúc dùng, phiên cũ bị thu hồi (chủ tài khoản sẽ bị đăng xuất), MFA bắt buộc với quản trị ở `prod`. Chủ tài khoản chưa được thông báo tự động (chưa có email/SMS). Phải xác minh đúng người trước khi gửi link.
- **Quản trị platform gỡ được MFA rồi cấp link đặt mật khẩu** (PA-04) cho tài khoản không phải quản trị, tức chiếm được cả tài khoản đã bật MFA. Bù: mỗi bước có audit (gỡ MFA kèm lý do), phiên bị thu hồi, MFA bắt buộc với quản trị ở `prod`. Không có thông báo cho chủ tài khoản và không có duyệt hai người. Phải xác minh đúng người trước khi gỡ.
- **Trung tâm cấp lại mật khẩu cho thành viên** (2026-12-09, ADR-029): chủ trung tâm cho nhân sự, người có `guardian.manage` cho phụ huynh. Cầm link là vào được tài khoản, nên người cấp xấu có thể đăng nhập thay người đó. Bù: người cấp phải nhập lại mật khẩu; chỉ cấp cho tài khoản không mở được gì ngoài trung tâm đó, không cấp cho chủ sở hữu, kiểm lại lúc dùng link; phiên cũ bị thu hồi khi đổi; audit ghi người cấp và trung tâm; MFA của tài khoản đích vẫn còn. Chủ tài khoản chưa được thông báo tự động.
- **Quản trị platform thấy tên, email, số điện thoại của mọi tài khoản**, gồm phụ huynh (PA-04), nhưng không thấy hồ sơ học viên. Cần Product Owner xác nhận khi rà soát quyền riêng tư.
- **Quản trị duy nhất mất thiết bị MFA và mã khôi phục** thì chưa có cách khôi phục trong ứng dụng hay bằng lệnh. Nên có ít nhất hai quản trị.
- **Nhật ký đăng nhập không có IP, thiết bị hay định danh đã gõ** (PA-05): không lưu thêm dữ liệu cá nhân, đổi lại không biết đăng nhập sai đến từ đâu và không thấy dò tài khoản không tồn tại. Chưa có thời hạn lưu, bảng chỉ tăng; cần chốt khi rà soát lưu giữ dữ liệu. Nhật ký trong schema tổ chức (điểm danh, học phí) không hiện ở màn quản trị.
- **Số điện thoại/email của chủ do quản trị gõ và không được xác minh** (PA-03): gõ nhầm sang một tài khoản có sẵn thì hệ thống dừng lại, nêu tên người đó và đòi xác nhận (`ACCOUNT_EXISTS`); xác nhận nhầm thì người đó vẫn thành chủ. Gõ nhầm sang một số chưa ai dùng thì không phát hiện được.
- **Tài khoản quản trị platform không khôi phục được bằng link**; quên mật khẩu thì chưa có đường khôi phục trong ứng dụng.
- **Chưa xác minh số điện thoại/email** (không có OTP/email): chưa mở đăng ký công khai; tài khoản do nhân viên tạo.
- **Phụ huynh:** mật khẩu khởi tạo do nhân viên trao tay (Q11 chưa quyết định luồng mời/OTP).
- **Phiên cũ không bị thu hồi khi bật MFA** (xem ADR-021).
- **Chuỗi cung ứng:** Maven còn tra hai kho Flyway trả 401 (chưa chặn); chưa quét dependency tự động (chưa có CI); `zxing` mới thêm cần PO xác nhận.
- **Mã QR/VietQR chưa quét thử bằng app ngân hàng thật.**
- **Quản trị platform tự thêm được chủ cho một trung tâm** (ADR-025) và qua đó đọc dữ liệu học viên. Bù: xác nhận lại mật khẩu, audit; chưa có thông báo cho chủ cũ.
- **Ghi chú chăm sóc là văn bản tự do**: có thể bị ghi thông tin cá nhân dù giao diện đã nhắc; chưa có thời hạn lưu và không xóa được từ ứng dụng.
- **Tệp CSV xuất từ Admin Portal rời khỏi hệ thống** cùng tên và số điện thoại liên hệ. Bù: chỉ quản trị, `no-store`, giới hạn 5000 dòng, mỗi lần xuất có audit; hệ thống không kiểm soát được bản đã tải.
- **Thông báo là văn bản tự do** gửi tới nhiều trung tâm: gửi nhầm phạm vi thì chỉ gỡ được, người đã đọc vẫn đã đọc. Hiển thị dạng chữ thuần, không nhận HTML.
- **Dữ liệu lỗi kỹ thuật có thể lọt thông tin cá nhân** dù đã che theo mẫu (ADR-024). Chỉ quyền `platform.diagnostics.manage` xem được; đọc lại trước khi dán Error Report ra ngoài.

- **Trang đăng ký công khai** (`/auth/registration-requests`) là endpoint ghi không cần đăng nhập. Bù: CSRF, giới hạn theo IP chung với đăng nhập, tối đa 200 đăng ký đang chờ, không tạo tài khoản khi chưa duyệt, trả lời không phân biệt số đã đăng ký. Chưa có CAPTCHA hay OTP: kẻ phá đổi IP có thể làm đầy 200 chỗ và chặn người đăng ký thật; số điện thoại chưa được xác minh nên phải gọi trước khi duyệt.
- **Quản trị platform thêm được nhân sự cho một trung tâm** (cùng quyền `platform.owner.manage`): tự thêm mình vào là đọc được dữ liệu học viên. Bù: nhập lại mật khẩu, audit; trung tâm chưa được thông báo.
- **Hai quyền platform mạnh khi tích cho nhân viên** (ADR-028): `platform.owner.manage` thêm được một chủ trung tâm rồi qua đó đọc dữ liệu học viên; `platform.user.recover` chiếm được tài khoản không phải nhân viên ClassOS. Bảng quyền ghi rõ hậu quả cạnh hai ô này; chỉ tích cho người thật sự cần.
- **Chủ trung tâm tích được quyền rộng cho vai khác** (ví dụ Kế toán xem phụ huynh): trách nhiệm thuộc trung tâm, thay đổi có audit.

## 3. Cần làm trước pilot/production (xem OPS_RUNBOOK §9)

HTTPS + reverse proxy (HSTS, rate limit tầng proxy, giới hạn kích thước request/upload, đặt `CLASSOS_SECURITY_TRUST_FORWARDED_FOR=true` chỉ khi API không mở trực tiếp ra Internet); chạy với `SPRING_PROFILES_ACTIVE=prod` (bắt buộc MFA quản trị, cookie Secure) + khóa mã hóa MFA từ secret manager; DB không mở public port; CI có quét dependency; pentest/review độc lập các luồng đăng nhập, phân quyền, thu tiền; quy trình khôi phục tài khoản khi mất MFA; log tập trung đã che PII; sao lưu mã hóa + diễn tập khôi phục máy khác.
