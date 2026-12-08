# 26 — Audit Coverage

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Đã đọc mã

- Migration platform và tenant (đọc đợt đầu), security, tenancy, identity (auth, session, MFA service, user, membership, access).
- Service: invoice, calculator, payment, attendance, learning, student, enrollment, classroom, schedule (phần lớn), fee, staff, guardian account, import, export, report, subscription, tenant, provisioning, settings.
- Frontend: api client, errors, proxy, guard, shell, dashboard, điểm danh, chi tiết lớp, chi tiết học viên, danh sách học viên, hóa đơn, phiếu thu, một phần chính sách phí và learning portal, danh sách hàm service.
- Script ops, init DB, cấu hình, docs chính.

## Chỉ quét bằng grep/liệt kê hoặc chưa đọc

DTO/converter/phần lớn mapper XML; GuardianService, GuardianLinkService, TeacherService, BranchService (chỉ grep); Totp, MfaSecretCipher, VietQr; nội dung phần lớn test; màn platform, nhân sự, nhập CSV, báo cáo, tài khoản ngân hàng, panel phụ huynh, form đổi mật khẩu, bảo mật tài khoản, CSS.

## Đã thực thi

Xem 13_QA_TESTING_REPORT. Thêm: curl header trên dev server; Playwright API giả lập và smoke chỉ đọc backend thật.

## Không truy cập được / NOT_VERIFIED

Hạ tầng ngoài máy này; production/staging (không biết có); quét CVE; pentest; load test; backup/restore (không chạy lại); thiết bị thật; screen reader; nghĩa vụ pháp lý; người dùng pilot.

## Tác động của chính đợt audit

- Chỉ tạo mới docs/audit/2026-12-08_c48a127/. Không sửa mã nguồn, cấu hình, schema; không cài dependency.
- Build/test chạy trên bản sao trong thư mục tạm với database Testcontainers riêng.
- Smoke thật đã đăng nhập 3 tài khoản demo local (tạo rồi thu hồi phiên); không gửi form ghi dữ liệu nghiệp vụ.
- **Còn sót lại:** thư mục d:\classOS\.playwright-mcp (một script tạm, đã che mật khẩu). Lệnh xóa bị cơ chế an toàn chặn nên cần xóa tay; đừng commit nó.
