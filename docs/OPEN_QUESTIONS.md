# ClassOS — Open Questions

Quy ước: **Đã trả lời** = Product Owner xác nhận; **Mở** = chưa quyết, không code phần liên quan; **Giả định** = AI đề xuất, chưa duyệt.

## Đã trả lời (2026-12-03)

| ID | Câu hỏi | Trả lời |
|---|---|---|
| Q-P1 | Khách pilot là ai? | Cả gia sư và trung tâm nhỏ, ưu tiên gia sư trước |
| Q-P2 | Thu học phí theo cách nào? | Cả theo buổi và theo tháng |
| Q-P3 | Thu trước hay thu sau? | Có cả hai |
| Q-P4 | Phụ huynh xác thực thế nào? | Lời mời từ giáo viên |

## Đã trả lời (2026-12-08)

Các câu này **thay** quyết định cũ ở Q3, Q4, Q10 bên dưới. Quy tắc chi tiết và câu hỏi còn mở: [BRD.md](BRD.md).

| ID | Câu hỏi | Trả lời |
|---|---|---|
| Q-S1 | Bản đầy đủ cần cách tính và thu nào? | Theo buổi và theo tháng; thu trước và thu sau |
| Q-S2 | Tình huống nào cần hỗ trợ? | Học bù; giảm học phí; hoàn tiền, tiền thừa; chuyển lớp, bảo lưu; và bổ sung các trường hợp cần thiết khác (đề xuất ở BRD mục 5, chờ chọn) |
| Q-S3 | Lưu trữ học viên hoặc kết thúc lớp thì ghi danh ra sao? | Tự đóng ghi danh theo ngày người dùng chọn |
| Q-S4 | Gửi thông báo học phí thế nào? | Sao chép tin nhắn và QR, tự gửi qua Zalo |

## Mở — cần chốt trước khi code phần liên quan

| ID | Câu hỏi | Chặn task | Gợi ý/giả định |
|---|---|---|---|
| Q1 | Giáo viên đang dùng sổ/Excel thế nào? Mẫu cột, cách ghi điểm danh và thu tiền thực tế? | TASK-001 | Cần 1 mẫu thật đã bỏ thông tin cá nhân |
| Q2 | ~~Học phí theo buổi: trạng thái nào tính phí? Học bù?~~ | TASK-019/020 | **Đã trả lời 2026-12-03:** tính PRESENT, LATE, ABSENT_UNEXCUSED; không tính ABSENT_EXCUSED; chưa làm học bù ở pilot đầu. Còn mở: giảm phí khi đi muộn (chưa làm), nghỉ lễ (buổi CANCELLED thì không thu phí theo §5.3) |
| Q3 | Thu trước: hoàn hay bù trừ vào kỳ sau khi nghỉ/hủy buổi? Chọn kiểu thu ở mức lớp hay ghi danh? | TASK-019/020 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** để sau pilot đầu (pilot chỉ thu sau). Khi làm thu trước: chọn theo ghi danh, bù trừ vào kỳ sau, không hoàn tiền |
| Q4 | Học viên vào giữa tháng có tính prorate? Giảm giá, chuyển lớp, nợ cũ? | TASK-019/020 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** không prorate ở pilot (thu sau theo buổi nên tự đúng: chỉ tính buổi đã diễn ra theo ghi danh còn hiệu lực); giảm giá, chuyển lớp, nợ cũ: để sau |
| Q5 | Hóa đơn theo từng ghi danh hay gộp nhiều lớp một học viên? Đánh số và điều chỉnh? | TASK-020/021 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** một hóa đơn cho mỗi học viên mỗi kỳ (gộp nhiều lớp, mỗi ghi danh một dòng); số hóa đơn tăng dần theo tổ chức; hóa đơn đã chốt chỉ điều chỉnh bằng giao dịch có liên kết (BR-008) |
| Q6 | ~~Quy tắc làm tròn VND và đơn vị tiền tệ~~ | TASK-019 | **Đã trả lời 2026-12-03:** VND, số nguyên đồng, không lẻ, không cần quy tắc làm tròn |
| Q7 | Chủ tổ chức tự đăng ký hay platform admin duyệt? Gói dùng thử, hết hạn, giới hạn? | TASK-009/025 | **Đã chốt cho pilot (2026-12-03, ADR-015):** chỉ platform admin tạo tổ chức qua Admin API, chủ phải là tài khoản đã có. Tự đăng ký, gói dùng thử, hết hạn, giới hạn: còn mở (TASK-025) |
| Q8 | Chi nhánh/giáo viên dạy nhiều lớp/kế toán có xem học viên toàn tổ chức không? | TASK-008/014 | Đã chốt cho pilot (2026-12-03, ADR-014): Quản lý và Kế toán xem cả tổ chức, Giáo viên chỉ lớp được phân công; phạm vi theo chi nhánh để sau |
| Q9 | ~~Gia sư cá nhân: một tài khoản có đồng thời OWNER và TEACHER không?~~ | TASK-008 | **Đã trả lời 2026-12-03:** có, một tài khoản mang cả hai vai |
| Q10 | ~~Có cắt giảm thu trước hoặc tính theo tháng khỏi pilot đầu không?~~ | TASK-019 | **Đã trả lời 2026-12-03:** pilot đầu chỉ thu sau, theo buổi; thu trước, theo tháng, prorate làm sau |
| Q11 | Phụ huynh có nhiều người giám hộ không? Thu hồi quyền khi nào, ai thu hồi? Link mời hết hạn sau bao lâu? | TASK-024 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** nhiều người giám hộ cho một học viên; OWNER hoặc MANAGER mời và thu hồi bất kỳ lúc nào (thu hồi có hiệu lực ngay, có audit); link mời dùng một lần, hết hạn 7 ngày (ADR-007); link không bao giờ cấp quyền xem hồ sơ (BR-010). **Cập nhật khi làm TASK-024 (theo ủy quyền PO):** MVP chưa làm link mời; nhân viên có `guardian.manage` cấp tài khoản trực tiếp (gắn tài khoản sẵn có hoặc tạo mới với mật khẩu khởi tạo, phụ huynh đổi ngay qua `change-password`). Link mời/quên mật khẩu qua email/SMS cần nhà cung cấp gửi tin — làm sau, khi chọn kênh gửi |
| Q12 | Chính sách lưu trữ, export, xóa dữ liệu, backup, khôi phục, hỗ trợ kỹ thuật | TASK-026 | Mở; cần rà soát pháp lý trước pilot thật |
| Q13 | Rà soát pháp luật Việt Nam về dữ liệu cá nhân của trẻ em và phụ huynh | Trước pilot thật | Mở; không phải tư vấn pháp lý |
| Q14 | Mỗi tenant một subdomain (`thaynam.classos.vn`) và `api.classos.vn` là host khác nhau, trong khi AGENTS.md §8 nghiêng về cùng origin để đơn giản cookie/CSRF. Chọn cách phân giải tenant từ host và phạm vi cookie nào? | Trước TASK-013 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** MVP dùng MỘT origin (frontend proxy /api tới backend, cookie host-only, đúng AGENTS.md §8); tenant chọn theo membership, không theo subdomain. Subdomain theo tenant: để sau, cần ADR riêng |
| Q15 | Đường dẫn API của Learning Portal: `/api/v1/tenants/{id}/learning/**` (đề xuất) hay khác? Link của tenant dẫn tới cổng đăng nhập hay website công khai (M12, ngoài MVP)? | TASK-024 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** dùng `/api/v1/tenants/{tenantId}/learning/**`; link của tenant dẫn tới cổng đăng nhập, không tự cấp quyền (BR-010) |
| Q16 | Audit của hành động trong tenant (học phí, điểm danh) ghi ở bảng audit trong schema tenant (ADR-017) hay dùng `platform.audit_events`? | TASK-018/021 | **Quyết định theo ủy quyền PO (2026-12-06, 'chọn phương án tối ưu'):** bảng `audit_events` cục bộ trong schema tenant (thêm ở migration tenant cùng TASK-018), ghi cùng transaction nghiệp vụ |
| Q17 | Học sinh/người học trưởng thành có tài khoản riêng không, độ tuổi và quyền thế nào? Cần role mới (`STUDENT`) và migration. | Sau MVP | Mở; MVP chỉ có tài khoản người giám hộ |

## Q17 — Thêm nhân sự bằng lời mời thay vì tìm tài khoản có sẵn (TASK-016A)
- Hiện trạng: OWNER nhập email/SĐT của tài khoản đã đăng ký; không có tài khoản thì 404, nghĩa là OWNER dò được một email/SĐT có tài khoản ClassOS hay không. Đã giới hạn ở người có quyền `membership.manage` (OWNER).
- Đề xuất (theo ủy quyền PO 2026-12-06): giữ cách này cho pilot (vài giáo viên, PO tự tạo tài khoản bằng `create-user`); trước khi mở đăng ký công khai thì chuyển sang luồng lời mời gửi email (token dùng một lần, hết hạn) và trả phản hồi không phân biệt có/không có tài khoản. Cần chọn nhà cung cấp email trước.

## Q18 — Quy tắc điểm danh đã chọn theo ủy quyền (TASK-018)
- Chốt buổi chỉ khi điểm danh đủ mọi học viên trong danh sách; không điểm danh buổi tương lai; sửa sau chốt cần `attendance.adjust` (OWNER, MANAGER) + lý do + audit.
- Còn mở cho PO: giáo viên có được chốt buổi hay chỉ quản lý chốt (hiện giáo viên được chốt buổi lớp mình); giới hạn thời gian sửa sau chốt (hiện không giới hạn); có cần thông báo phụ huynh khi vắng không (TASK-024).
