# 10 — Security & DevSecOps

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Kiểm soát đã có (bằng chứng: mã + test)

| Lĩnh vực | Trạng thái |
|---|---|
| Phiên | token ngẫu nhiên 32 byte, lưu SHA-256, HttpOnly, SameSite=Lax, Secure mặc định |
| CSRF | cookie + header cho mọi request ghi |
| Mật khẩu | bcrypt, hash giả chống dò thời gian, khóa tạm |
| MFA | TOTP chống replay, recovery code băm, secret mã hóa; **tắt** nếu không cấu hình khóa; require-platform-mfa mặc định false |
| Phân quyền | deny mặc định, 404 cho người ngoài tenant |
| Injection | chỉ bind parameter, có test chặn dollar-brace |
| Secret | không thấy khóa/.env trong Git history (quét tên tệp và một số mẫu khóa, không phải công cụ quét chuyên dụng) |
| Header API | nosniff, X-Frame-Options DENY (đã curl) |
| Actuator | chỉ health; /actuator/env trả 401 |

## Phát hiện

AUD-007, 015, 016, 023, 026, 030, 031, 032, 036; triển khai: AUD-009 (dump không mã hóa), AUD-010 (chưa HTTPS).

Ghi chú thêm: backup.ps1 truyền mật khẩu superuser qua tham số docker exec (hiện trong danh sách tiến trình của máy chủ).

## Ánh xạ OWASP (tham khảo, không phải chứng nhận)

A01: AUD-016, 032 · A04: AUD-007 · A05: AUD-026, 010 · A06: AUD-036 · A07: AUD-015, 030, 031 · A09: AUD-011, 023.

## NOT_VERIFIED

Pentest, kiểm thử động, quét CVE, cấu hình TLS/hạ tầng thật, review mật mã sâu (MfaSecretCipher, Totp chỉ dựa vào test).

Không thực hiện thử nghiệm tấn công nào.
