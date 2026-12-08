# 07 — Frontend

> Audit READ-ONLY ngày 2026-12-08 · nhánh feature/TASK-013-frontend · commit c48a127 **cộng thay đổi chưa commit** (UI) · Issue ID tra tại [22_MASTER_ISSUE_REGISTER.md](22_MASTER_ISSUE_REGISTER.md)

## Tốt

- Một API client: CSRF tự động, Problem Details, traceId hiển thị cho người dùng.
- Không lưu token ở localStorage; sessionStorage chỉ giữ tenant đã chọn.
- Guard ghi rõ chỉ là UX; không có dangerouslySetInnerHTML.
- Phiếu thu giữ Idempotency-Key khi gửi lại.
- lint, typecheck, 62 test, build xanh.

## Vấn đề

| Chủ đề | Nhận xét | Issue |
|---|---|---|
| State | Điểm danh mất thay đổi | AUD-001 |
| Quyền | Không dùng permission khi tải/hiển thị (chỉ thanh bên, nút tạo nhanh, điều chỉnh sau chốt) | AUD-005, 029 |
| Lỗi | Đè detail | AUD-014 |
| Dữ liệu lớn | Cắt danh sách | AUD-008, 018 |
| Data fetching | Tự viết useEffect + setTimeout ở từng màn; memberships/me gọi lặp; không hủy request khi đổi trang | AUD-028 |
| Double submit | Nhiều nút ở chi tiết lớp (ghi danh, tạo buổi, phân công) không khóa khi đang gửi | AUD-029 |
| Thiếu màn | Người giám hộ, đổi mật khẩu nhân sự, sửa lớp/chính sách/lịch | AUD-006, 007, 019 |
| Điều hướng | returnTo ghi mà không đọc | AUD-033 |

Chi tiết đánh giá tĩnh: các màn platform, nhân sự, nhập CSV, báo cáo, tài khoản ngân hàng và panel phụ huynh **chưa đọc từng dòng**.
