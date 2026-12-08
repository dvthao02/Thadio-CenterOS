# 06 — UX/UI & Accessibility (WCAG 2.2 AA)

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## A. Kiểm chứng trực quan/tự động (Playwright, UI thật, **API giả lập**)

- 26 màn ở 320, 375, 390, 768, 1024, 1440, 1920px. Ảnh được xem bằng mắt ở 1440 và 390 (đợt đồng bộ UI cùng ngày); các độ rộng khác chỉ đo tràn.
- Không tràn ngang trang ở 375–1920. Ở 320px: 11 màn tràn 6px (chưa xác định phần tử gây ra).
- Mọi control hiển thị có tên truy cập; mỗi màn đúng một h1; không lỗi JavaScript.
- Đo tương phản chữ ở 390px: không phần tử nào dưới ngưỡng. **Giới hạn:** bỏ qua chữ trên nền trong suốt/gradient, chữ mờ, trạng thái hover/focus/disabled, viền và icon.
- Mục tiêu chạm dưới 24px: các link "quay lại" và link trong bảng/danh sách. SC 2.5.8 có ngoại lệ khoảng cách nên chưa kết luận vi phạm.

## B. Chỉ đánh giá tĩnh

- Tốt: input có label/aria-label, nút trạng thái điểm danh có aria-pressed và cao 56px, Alert có role alert/status, menu mobile đóng bằng Esc.
- Chưa tốt: window.prompt/confirm cho dữ liệu quan trọng; hộp lỗi thay cả trang (AUD-029); không cảnh báo rời trang khi chưa lưu (AUD-001); drawer mobile không thấy quản lý focus; nhiều form chỉ dùng placeholder làm gợi ý trực quan.

## C. NOT_VERIFIED

Điều hướng chỉ bằng bàn phím, thứ tự focus, screen reader, zoom 200%/400%, reduced motion, thiết bị thật (iOS Safari, Android camera), người dùng thật.

## Design system

Có token và class ui-* dùng chung sau đợt đồng bộ; nút, thẻ, bảng, badge nhất quán trong ảnh. Chưa có tài liệu component.

Issue: AUD-005, 006, 014, 029, 033.
