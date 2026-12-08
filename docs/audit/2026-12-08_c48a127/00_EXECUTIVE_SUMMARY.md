# 00 — Executive Summary

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Kết luận

**NO-GO** cho production và cho pilot dùng dữ liệu thật. Dùng thử nội bộ với dữ liệu giả thì được.

Backend và mô hình dữ liệu tài chính làm khá chắc (575 test xanh, cách ly tenant được test, ràng buộc ở tầng DB). Điểm yếu nằm ở ba chỗ: (1) vài lỗi nghiệp vụ làm **sai tiền hoặc sai điểm danh**; (2) giao diện **chưa theo kịp backend** và hỏng với vai trò giáo viên/kế toán; (3) **chưa có gì để vận hành** (remote mã nguồn, CI, triển khai, sao lưu ngoài máy, giám sát).

## Trả lời nhanh

| Câu hỏi | Trả lời |
|---|---|
| Mức sẵn sàng | MVP (Conservative 40/100; Verified 48/100; coverage 88%) |
| Kiến trúc | Modular monolith Spring Boot + Next.js + PostgreSQL schema-per-tenant. Phù hợp quy mô hiện tại, **không cần viết lại** |
| Số chức năng đánh giá | 28 |
| Verified complete | 2 |
| Chưa hoàn chỉnh | PARTIAL 10 · MISSING 3 · BACKEND_ONLY 3 |
| UI-only / mock | 0 / 0 (không thấy dữ liệu giả trong mã chạy) |
| Broken | 1 (điểm danh/chốt buổi) |
| Chưa xác minh | 9 (chủ yếu vì không chạy thao tác ghi qua UI trên backend thật) |
| Vấn đề | CRITICAL 0 · HIGH 12 · MEDIUM 15 · LOW 7 · INFO 2 (tổng 36) |
| Rủi ro bảo mật | Không phát hiện lỗ hổng vượt tenant hay bỏ qua xác thực. Đáng lo: thiếu vòng đời tài khoản (AUD-007), gắn tài khoản chéo tổ chức (AUD-016), rate limit sau proxy (AUD-015). Chưa pentest, chưa quét dependency |
| Rủi ro mất dữ liệu | Mã nguồn chỉ trên một máy (AUD-004); sao lưu thủ công cùng máy (AUD-009); điểm danh bị bỏ lặng lẽ (AUD-001) |
| Thiếu sót UX | Lỗi cụ thể bị che (AUD-014), UI không theo quyền (AUD-005, 029), danh sách bị cắt (AUD-018), không tạo được phụ huynh (AUD-006) |
| Nợ kỹ thuật lớn nhất | Frontend: không test luồng lõi, mã một-dòng; vận hành: chưa có |
| Giữ | Backend, schema và migration, cơ chế tenant, test tích hợp, ADR |
| Cải thiện | Vòng đời ghi danh, xử lý lỗi FE, audit, tài liệu |
| Refactor | Component FE dài, mẫu tải dữ liệu lặp |
| Xóa | Route /manage/[section] (AUD-034) |
| Release blocker | AUD-001 đến 012 |
| Việc làm đầu tiên | AUD-004: commit và đưa mã lên remote private (cần bạn duyệt). Ngay sau đó AUD-001 |
| Chưa audit | Xem 26_AUDIT_COVERAGE_REPORT |
| Cần thêm | Quyền chạy quét dependency; quyết định hạ tầng đích; môi trường staging; tài khoản thử cho TEACHER/ACCOUNTANT/MANAGER; PO xác nhận các câu hỏi ở 05 |

## Top 10 và hướng xử lý

| # | Issue | Vấn đề | Giải pháp |
|---|---|---|---|
| 1 | AUD-001 | Chốt buổi bỏ thay đổi chưa lưu | Lưu trước khi chốt; không ghi đè state khi quét |
| 2 | AUD-002 | Ghi danh chồng kỳ, tính phí gấp đôi | Chặn giao khoảng + exclusion constraint |
| 3 | AUD-004 | Mã nguồn không có remote | Remote private, commit, merge main |
| 4 | AUD-003 | Học viên đã lưu trữ vẫn bị tính phí | Đóng ghi danh khi lưu trữ/kết thúc lớp |
| 5 | AUD-005 | Giáo viên/kế toán không mở được trang | Tải theo quyền |
| 6 | AUD-008 | Không thu tiền được ngoài 100 học viên đầu | Tìm kiếm server-side |
| 7 | AUD-006 | Không tạo được người giám hộ | Thêm form |
| 8 | AUD-007 | Không đổi/đặt lại được mật khẩu | Trang đổi mật khẩu chung + đặt lại/khóa |
| 9 | AUD-009 | Sao lưu chưa đáng tin | Tự động, mã hóa, off-host, diễn tập |
| 10 | AUD-010 | Không triển khai/rollback được | CI + staging HTTPS |

## Backlog hành động

1. **Ngay (nhỏ, rủi ro thấp):** AUD-004, 001, 014, 005, 008, 006.
2. **Cần bạn chốt quy tắc trước:** AUD-002, 003 (vòng đời ghi danh), 017 (thông báo), 021 (trọn khóa/gói), 032 (scope nhiều vai).
3. **Trước pilot thật:** AUD-007, 009, 010, 011, 012, 013, 015, 016.
4. **Sau đó:** phần còn lại theo 24_REMEDIATION_ROADMAP.
