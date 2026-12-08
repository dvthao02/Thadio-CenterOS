# 04 — Vibe-coding Anti-patterns

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Kết quả quét (mã chạy, không tính test)

| Mẫu | Kết quả | Cách kiểm |
|---|---|---|
| Dữ liệu giả/mock/hardcode kết quả | Không thấy | đọc service/màn hình, grep |
| TODO/FIXME/HACK, console.*, System.out, printStackTrace | Không thấy | grep |
| Tắt type safety (any, @ts-ignore) | Không thấy. 1 @SuppressWarnings("unchecked") ở TenantTransactionManager; 3 eslint-disable no-img-element có giải thích | grep |
| Test bị tắt/skip/only | Không thấy | grep |
| Nút không có handler / UI-only | Không thấy ở các màn đã đọc | đọc mã |
| Catch nuốt lỗi | Có chủ ý và hạn chế: dashboard ẩn ô chỉ số khi request lỗi (che cả lỗi 500, không chỉ 403); logout().catch trong login; quét camera bỏ qua lỗi detect; useSelectedMembership không bắt lỗi | đọc mã |

## Phát hiện đúng kiểu "trông xong mà chưa xong"

| Mẫu | Vị trí / bằng chứng | Tác động | Issue |
|---|---|---|---|
| Happy path với một vai trò | Chi tiết lớp/học viên chỉ chạy cho OWNER/MANAGER | Vai khác hỏng | AUD-005 |
| UI hành động không khớp dữ liệu gửi đi | Chốt buổi không gửi marks | Mất dữ liệu | AUD-001 |
| API xong, UI chưa | 8 nhóm chức năng | Bế tắc | AUD-006, 019 |
| Giới hạn tĩnh giả định ít dữ liệu | size=100 | Mất truy cập dữ liệu | AUD-008, 018 |
| Xử lý lỗi đẹp nhưng vô dụng | Câu chung đè detail | Không sửa được | AUD-014 |
| Mã chết | /manage/[section] | Nhiễu | AUD-034 |
| Trùng lặp | tenantPath lặp ở nhiều service; mẫu load lặp ở màn hình | Bảo trì | AUD-028 |
| Tài liệu AI tạo bị cũ | README, TEST_PLAN | Hiểu sai | AUD-027 |

Nhìn chung backend không mang dấu hiệu vibe-coding rõ (có ràng buộc DB, test đối kháng, khóa dòng); frontend có.
