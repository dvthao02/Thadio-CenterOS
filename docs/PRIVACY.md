# PRIVACY — Dữ liệu cá nhân trong ClassOS

> Bản nháp kỹ thuật theo ủy quyền PO (TASK-026, 2026-12-07). **Không phải tư vấn pháp lý.** Trước pilot thật phải rà soát pháp luật Việt Nam hiện hành (bảo vệ dữ liệu cá nhân, dữ liệu trẻ em) với người có chuyên môn; các mục "cần xác nhận" bên dưới chưa được quyết định.

## 1. Dữ liệu hệ thống đang lưu

| Nhóm | Trường | Ở đâu | Chủ thể |
|---|---|---|---|
| Tài khoản | tên hiển thị, email/số điện thoại, băm mật khẩu, phiên, bí mật MFA (mã hóa) | `platform.users/credentials/sessions/user_mfa` | nhân sự trung tâm, phụ huynh |
| Học viên | họ tên, trạng thái, mã điểm danh QR, (tùy chọn) thông tin liên hệ theo form hiện có | schema tenant `students` | **trẻ em/học sinh** |
| Người giám hộ | họ tên, liên hệ, liên kết học viên | `guardians`, `student_guardians` | phụ huynh |
| Học vụ | ghi danh, buổi học, điểm danh | schema tenant | học viên |
| Tài chính | chính sách học phí, hóa đơn, phiếu thu, tài khoản ngân hàng nhận tiền của trung tâm | schema tenant | học viên/phụ huynh/trung tâm |
| Nhật ký | audit (người thực hiện, hành động, trước/sau); log ứng dụng có traceId | `audit_events`, log | nhân sự |

Audit platform dùng mã lý do cố định (không văn bản tự do) để không chứa dữ liệu cá nhân. Không lưu CCCD, địa chỉ nhà, ảnh, sức khỏe ở phạm vi MVP hiện tại; nếu thêm phải đánh giá lại.

## 2. Nguyên tắc đang áp dụng

- Thu thập tối thiểu; phân quyền theo vai trò và phạm vi (giáo viên chỉ lớp được giao; phụ huynh chỉ con có liên kết hợp lệ, SEC-005).
- Platform admin **không** mặc định đọc dữ liệu học viên của tenant (SEC-006).
- Tenant tách schema; không dùng dữ liệu thật ở local/test; fixture là dữ liệu giả.
- Không xóa cứng lịch sử tài chính (BR-008/BR-013); điều chỉnh bằng giao dịch có audit.
- Sao lưu chứa dữ liệu cá nhân: lưu ngoài repo, giới hạn quyền, mã hóa khi rời máy (OPS_RUNBOOK §3).
- Học viên có thể được lưu trữ (ARCHIVED) thay vì xóa.

## 3. Chưa làm / cần xác nhận

1. **Cơ sở pháp lý và thông báo/đồng ý:** ai là bên kiểm soát, ai là bên xử lý (trung tâm hay ClassOS), mẫu thông báo và đồng ý của phụ huynh cho dữ liệu của trẻ em — cần tư vấn pháp lý.
2. **Quyền của chủ thể dữ liệu:** quy trình truy cập/xuất/sửa/xóa theo yêu cầu **chưa có** (chỉ có xuất báo cáo CSV nghiệp vụ). Cần thiết kế export một học viên/một tenant và quy trình xóa/ẩn danh có tính đến nghĩa vụ lưu trữ chứng từ tài chính.
3. **Retention:** thời hạn giữ dữ liệu sau khi ngừng thuê bao (BR-011), bản sao lưu, audit — chưa chốt.
4. **Vị trí dữ liệu/nhà cung cấp:** chưa chọn hạ tầng; cần kiểm tra chuyển dữ liệu ra nước ngoài nếu dùng dịch vụ đám mây ngoài Việt Nam.
5. **Thông báo sự cố:** chưa có quy trình báo cáo vi phạm dữ liệu (OPS_RUNBOOK §8 mới là khung).
6. **Dịch vụ thứ ba:** chưa dùng Zalo/SMS/email/thanh toán; khi tích hợp phải cập nhật tài liệu này và đánh giá nhà cung cấp.
7. **Log:** có traceId, nhưng chưa kiểm toán toàn bộ để chắc chắn không log PII ở mọi nhánh lỗi; cần rà trước pilot.
