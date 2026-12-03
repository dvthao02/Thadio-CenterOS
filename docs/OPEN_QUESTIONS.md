# ClassOS — Open Questions

Quy ước: **Đã trả lời** = Product Owner xác nhận; **Mở** = chưa quyết, không code phần liên quan; **Giả định** = AI đề xuất, chưa duyệt.

## Đã trả lời (2026-12-03)

| ID | Câu hỏi | Trả lời |
|---|---|---|
| Q-P1 | Khách pilot là ai? | Cả gia sư và trung tâm nhỏ, ưu tiên gia sư trước |
| Q-P2 | Thu học phí theo cách nào? | Cả theo buổi và theo tháng |
| Q-P3 | Thu trước hay thu sau? | Có cả hai |
| Q-P4 | Phụ huynh xác thực thế nào? | Lời mời từ giáo viên |

## Mở — cần chốt trước khi code phần liên quan

| ID | Câu hỏi | Chặn task | Gợi ý/giả định |
|---|---|---|---|
| Q1 | Giáo viên đang dùng sổ/Excel thế nào? Mẫu cột, cách ghi điểm danh và thu tiền thực tế? | TASK-001 | Cần 1 mẫu thật đã bỏ thông tin cá nhân |
| Q2 | ~~Học phí theo buổi: trạng thái nào tính phí? Học bù?~~ | TASK-019/020 | **Đã trả lời 2026-12-03:** tính PRESENT, LATE, ABSENT_UNEXCUSED; không tính ABSENT_EXCUSED; chưa làm học bù ở pilot đầu. Còn mở: giảm phí khi đi muộn (chưa làm), nghỉ lễ (buổi CANCELLED thì không thu phí theo §5.3) |
| Q3 | Thu trước: hoàn hay bù trừ vào kỳ sau khi nghỉ/hủy buổi? Chọn kiểu thu ở mức lớp hay ghi danh? | TASK-019/020 | *Giả định:* chọn theo ghi danh; bù trừ vào kỳ sau, không hoàn tiền |
| Q4 | Học viên vào giữa tháng có tính prorate? Giảm giá, chuyển lớp, nợ cũ? | TASK-019/020 | Mở |
| Q5 | Hóa đơn theo từng ghi danh hay gộp nhiều lớp một học viên? Đánh số và điều chỉnh? | TASK-020/021 | *Giả định:* gộp theo học viên, theo kỳ |
| Q6 | ~~Quy tắc làm tròn VND và đơn vị tiền tệ~~ | TASK-019 | **Đã trả lời 2026-12-03:** VND, số nguyên đồng, không lẻ, không cần quy tắc làm tròn |
| Q7 | Chủ tổ chức tự đăng ký hay platform admin duyệt? Gói dùng thử, hết hạn, giới hạn? | TASK-009/025 | **Đã chốt cho pilot (2026-12-03, ADR-015):** chỉ platform admin tạo tổ chức qua Admin API, chủ phải là tài khoản đã có. Tự đăng ký, gói dùng thử, hết hạn, giới hạn: còn mở (TASK-025) |
| Q8 | Chi nhánh/giáo viên dạy nhiều lớp/kế toán có xem học viên toàn tổ chức không? | TASK-008/014 | Đã chốt cho pilot (2026-12-03, ADR-014): Quản lý và Kế toán xem cả tổ chức, Giáo viên chỉ lớp được phân công; phạm vi theo chi nhánh để sau |
| Q9 | ~~Gia sư cá nhân: một tài khoản có đồng thời OWNER và TEACHER không?~~ | TASK-008 | **Đã trả lời 2026-12-03:** có, một tài khoản mang cả hai vai |
| Q10 | ~~Có cắt giảm thu trước hoặc tính theo tháng khỏi pilot đầu không?~~ | TASK-019 | **Đã trả lời 2026-12-03:** pilot đầu chỉ thu sau, theo buổi; thu trước, theo tháng, prorate làm sau |
| Q11 | Phụ huynh có nhiều người giám hộ không? Thu hồi quyền khi nào, ai thu hồi? Link mời hết hạn sau bao lâu? | TASK-024 | Mở |
| Q12 | Chính sách lưu trữ, export, xóa dữ liệu, backup, khôi phục, hỗ trợ kỹ thuật | TASK-026 | Mở; cần rà soát pháp lý trước pilot thật |
| Q13 | Rà soát pháp luật Việt Nam về dữ liệu cá nhân của trẻ em và phụ huynh | Trước pilot thật | Mở; không phải tư vấn pháp lý |
| Q14 | Mỗi tenant một subdomain (`thaynam.classos.vn`) và `api.classos.vn` là host khác nhau, trong khi AGENTS.md §8 nghiêng về cùng origin để đơn giản cookie/CSRF. Chọn cách phân giải tenant từ host và phạm vi cookie nào? | Trước TASK-013 | Mở; cần ADR riêng, không quyết định trong TASK-011B |
| Q15 | Đường dẫn API của Learning Portal: `/api/v1/tenants/{id}/learning/**` (đề xuất) hay khác? Link của tenant dẫn tới cổng đăng nhập hay website công khai (M12, ngoài MVP)? | TASK-024 | Mở; đề xuất: cổng đăng nhập, link không tự cấp quyền (BR-010) |
| Q16 | Audit của hành động trong tenant (học phí, điểm danh) ghi ở bảng audit trong schema tenant (ADR-017) hay dùng `platform.audit_events`? | TASK-018/021 | Mở; đề xuất: bảng cục bộ trong tenant |
| Q17 | Học sinh/người học trưởng thành có tài khoản riêng không, độ tuổi và quyền thế nào? Cần role mới (`STUDENT`) và migration. | Sau MVP | Mở; MVP chỉ có tài khoản người giám hộ |
