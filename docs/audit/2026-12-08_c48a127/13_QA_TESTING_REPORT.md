# 13 — QA & Testing

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Lệnh đã chạy ngày 2026-12-08

| Lệnh | Nơi chạy | Exit | Kết quả |
|---|---|---|---|
| ./mvnw -B verify | bản sao backend trong thư mục tạm, PostgreSQL Testcontainers | 0 | unit 207/207, integration 368/368, 0 fail/error/skip, 9 phút 45 giây |
| node node_modules/eslint/bin/eslint.js . --max-warnings=0 | frontend | 0 | sạch |
| node node_modules/typescript/bin/tsc --noEmit | frontend | 0 | sạch |
| node node_modules/vitest/vitest.mjs run | frontend | 0 | 25 tệp, 62/62 test; có cảnh báo cấu hình Vite |
| next build | frontend (chạy sau đợt sửa UI, trước khi viết báo cáo) | 0 | thành công; build tự sửa next-env.d.ts, đã khôi phục |
| ./mvnw -B -o verify -Dit.test=AuditReproIT | bản sao tạm | 0 | 3 kịch bản tái hiện (xem dưới) |

Cảnh báo build backend: 2 lần 401 từ kho Maven ngoài; 1 cảnh báo tùy chọn MapStruct khi biên dịch test. Log ERROR MIGRATION_FAILED/VERIFICATION_FAILED đến từ test âm tính.

## Tái hiện lỗi (test tạm, không thêm vào repo)

| Kịch bản | Kết quả |
|---|---|
| Ghi danh lại chồng kỳ | 201; nháp 2.000.000 thay vì 1.000.000 (AUD-002) |
| Lưu trữ học viên rồi lập nháp hàng loạt | vẫn tạo 1.000.000 (AUD-003) |
| Kết thúc lớp rồi lập nháp tháng sau | 400 vì không lập được kỳ tương lai: **không tái hiện được** phần lớp, kết luận dựa trên mã |

## Kiểm UI

- API giả lập (hành vi frontend): quyền theo vai (AUD-005), chốt buổi và quét thẻ (AUD-001), thông báo lỗi (AUD-014). Đây là bằng chứng về frontend, không chứng minh chức năng chạy thông.
- Backend thật, **chỉ đọc**, 3 tài khoản demo local (OWNER, platform admin, phụ huynh): đăng nhập, 17 màn quản lý, 3 màn admin, cổng phụ huynh và màn một con; không request lỗi, không lỗi JS, đã đăng xuất. Dữ liệu demo không có buổi học nên **bảng điểm danh chưa được kiểm với backend thật**. Đăng nhập tạo và thu hồi phiên trong DB dev.

## Khoảng trống

Không E2E ghi dữ liệu qua UI; không coverage; không load test; không test accessibility thủ công; không test khôi phục (AUD-013, 009). docs/TEST_PLAN.md lỗi thời.

Lịch sử: PilotJourneyIT đi luồng A→B→C qua HTTP ở backend và nằm trong 368 test đã xanh.
