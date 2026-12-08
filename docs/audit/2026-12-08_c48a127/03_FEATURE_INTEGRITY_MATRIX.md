# 03 — Feature Integrity Matrix

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

Ký hiệu: ✓ có bằng chứng đạt · ½ đạt một phần · ✗ thiếu/lỗi · ? chưa xác minh (tính 0 trong Completion Score) · – không áp dụng.

Quy tắc trạng thái: chỉ ghi VERIFIED_COMPLETE khi có cả test backend **và** quan sát qua UI với backend thật trong đợt này. Luồng ghi dữ liệu (tạo, sửa, phát hành…) **không** được chạy trên backend thật qua UI (audit read-only), nên phần lớn là NOT_VERIFIED dù test backend xanh.

Tổng 28 chức năng: VERIFIED_COMPLETE 2 · NOT_VERIFIED 9 · PARTIAL 10 · MISSING 3 · BROKEN 1 · BACKEND_ONLY 3 · UI_ONLY 0 · MOCK_ONLY 0.

| Feature ID | Module | Feature | Business Logic | UX/UI | Frontend | Backend | API Integration | Database | Authentication | Authorization | Validation | Error Handling | Security | Testing | Monitoring | Documentation | Overall Status | Completion Score | Release Blocker | Related Issue IDs |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| F01 | Identity | Đăng nhập, đăng xuất, chọn tổ chức | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ✗ | ✓ | VERIFIED_COMPLETE | 89% | Không | AUD-015, 030 |
| F02 | Identity | Xác thực hai lớp TOTP | ✓ | ? | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ½ | ✗ | ✓ | NOT_VERIFIED | 68% | Không | AUD-007 |
| F03 | Identity | Đổi mật khẩu | ½ | ½ | ½ | ✓ | ? | ✓ | ✓ | ✓ | ½ | ? | ½ | ✓ | ✗ | ✓ | PARTIAL | 61% | Có | AUD-007, 031 |
| F04 | Identity | Quên/đặt lại mật khẩu, vô hiệu hóa tài khoản | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | – | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | ½ | MISSING | 4% | Có | AUD-007 |
| F05 | Platform | Tạo/tạm ngưng tổ chức, provisioning | ½ | ? | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ½ | ✗ | ✓ | NOT_VERIFIED | 64% | Không | AUD-011, 025 |
| F06 | Platform | Xem danh sách/chi tiết tổ chức | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✗ | ✓ | VERIFIED_COMPLETE | 93% | Không | AUD-033 |
| F07 | Platform | Gói dịch vụ và thuê bao | ✓ | ? | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ½ | ✗ | ✓ | NOT_VERIFIED | 68% | Không | AUD-035 |
| F08 | Platform | Xem audit, trạng thái migration | ✗ | ✗ | ✗ | ✗ | ✗ | ½ | ✓ | ✗ | – | ✗ | ✗ | ✗ | ✗ | ✗ | MISSING | 12% | Không | AUD-022, 023 |
| F09 | Management | Nhân sự, role, hồ sơ giáo viên | ½ | ? | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ? | ½ | ½ | ✗ | ✓ | NOT_VERIFIED | 61% | Không | AUD-016, 024 |
| F10 | Management | Hồ sơ học viên | ½ | ½ | ½ | ✓ | ½ | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ✗ | ✗ | ✓ | PARTIAL | 68% | Có | AUD-003, 005 |
| F11 | Management | Người giám hộ và tài khoản phụ huynh | ½ | ½ | ½ | ✓ | ½ | ✓ | ✓ | ✓ | ✓ | ? | ½ | ✗ | ✗ | ✓ | PARTIAL | 61% | Có | AUD-006, 016, 024 |
| F12 | Management | Nhập học viên từ CSV | ✓ | ? | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ✓ | ✗ | ✓ | NOT_VERIFIED | 71% | Không | — |
| F13 | Management | Lớp và phân công giáo viên | ½ | ½ | ½ | ✓ | ½ | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ✗ | ✗ | ✓ | PARTIAL | 68% | Có | AUD-003, 005, 019 |
| F14 | Management | Ghi danh | ✗ | ½ | ✓ | ½ | ? | ½ | ✓ | ✓ | ½ | ½ | ✓ | ½ | ✗ | ✓ | PARTIAL | 57% | Có | AUD-002, 023 |
| F15 | Management | Buổi học (tạo, hủy) | ✓ | ½ | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ✗ | ✓ | ½ | ✗ | ✓ | PARTIAL | 71% | Không | AUD-014, 018 |
| F16 | Management | Điểm danh và chốt buổi | ✓ | ✗ | ✗ | ✓ | ½ | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ½ | ✗ | ✓ | BROKEN | 68% | Có | AUD-001, 013 |
| F17 | Management | Điểm danh quét thẻ QR | ✓ | ½ | ½ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ½ | ✗ | ✓ | PARTIAL | 71% | Có | AUD-001, 033 |
| F18 | Finance | Chính sách học phí và gán cho ghi danh | ½ | ½ | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ½ | ✗ | ✓ | PARTIAL | 71% | Không | AUD-019, 021 |
| F19 | Finance | Hóa đơn: nháp, phát hành, điều chỉnh, hủy | ½ | ½ | ½ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ½ | ✗ | ✓ | PARTIAL | 68% | Có | AUD-002, 003, 018, 020 |
| F20 | Finance | Phiếu thu và phân bổ | ✓ | ½ | ½ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ½ | ✓ | ½ | ✗ | ✓ | PARTIAL | 71% | Có | AUD-008, 018, 029 |
| F21 | Finance | VietQR hóa đơn và tài khoản nhận tiền | ✓ | ? | ✓ | ✓ | ? | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ½ | ✗ | ✓ | NOT_VERIFIED | 68% | Không | — |
| F22 | Report | Công nợ, thu tiền, chuyên cần, CSV | ✓ | ? | ✓ | ✓ | ½ | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ½ | ✗ | ✓ | NOT_VERIFIED | 71% | Không | — |
| F23 | Communication | Gửi thông báo cho phụ huynh | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | – | – | – | – | – | ✗ | ✗ | ✗ | MISSING | 0% | Cần PO | AUD-017 |
| F24 | Learning | Phụ huynh xem lịch, chuyên cần, hóa đơn | ✓ | ? | ✓ | ✓ | ½ | ✓ | ✓ | ✓ | ✓ | ? | ✓ | ½ | ✗ | ✓ | NOT_VERIFIED | 71% | Không | AUD-024 |
| F25 | Privacy | Xuất dữ liệu một học viên | ✓ | ✗ | ✗ | ✓ | ✗ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✗ | ✓ | BACKEND_ONLY | 71% | Không | AUD-012, 019 |
| F26 | Management | Cài đặt chi nhánh | ✓ | ✗ | ✗ | ✓ | ✗ | ✓ | ✓ | ✓ | ✓ | – | ✓ | ✓ | ✗ | ✓ | BACKEND_ONLY | 69% | Không | AUD-019 |
| F27 | Management | Sửa buổi học, sinh lịch lặp tuần | ✓ | ✗ | ✗ | ✓ | ✗ | ✓ | ✓ | ✓ | ✓ | – | ✓ | ✓ | ✗ | ✓ | BACKEND_ONLY | 69% | Không | AUD-019 |
| F28 | Management | Bảng điều khiển | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | – | ½ | ✓ | ✗ | ✗ | ✓ | NOT_VERIFIED | 81% | Không | — |

Cột Monitoring ✗ ở mọi chức năng vì hệ thống chưa có metrics/cảnh báo (AUD-011).
