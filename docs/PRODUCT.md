# ClassOS — Product (TASK-001)

Trạng thái: **bản nháp chờ Product Owner duyệt phạm vi MVP**. Mục đánh dấu *Đã duyệt* là câu trả lời trực tiếp của Product Owner ngày 2026-12-03; mục đánh dấu *Giả định* chưa được xác nhận. Chi tiết blueprint ở [AGENTS.md](../AGENTS.md).

## 1. Giá trị cốt lõi
**Điểm danh → Tính học phí → Gửi thông báo → Ghi nhận thanh toán.** Thay sổ giấy, Excel và tin nhắn rời rạc.

## 2. Quyết định nghiệp vụ đã duyệt (từ Product Owner)

| # | Chủ đề | Quyết định | Hệ quả cần xử lý |
|---|---|---|---|
| P1 | Khách pilot | Cả gia sư cá nhân và trung tâm nhỏ, **ưu tiên gia sư trước** | Thiết kế mô hình cho trung tâm (nhiều vai trò) nhưng pilot và UI đầu tiên tối giản cho một giáo viên tự làm mọi việc |
| P2 | Cách tính học phí | **Cả hai: theo buổi và theo tháng** | Cần Strategy học phí (§7) từ TASK-019; mỗi lớp/ghi danh chọn một kiểu |
| P3 | Thời điểm thu | **Có cả hai: thu trước và thu sau** | Cần quy tắc hoàn/bù khi thu trước, và chọn kiểu thu theo lớp hoặc ghi danh; xem OPEN_QUESTIONS Q3 |
| P4 | Xác thực phụ huynh | **Lời mời từ giáo viên** (link dùng một lần, phụ huynh tạo tài khoản) | Link không tự cấp quyền toàn bộ hồ sơ (BR-010); cần thiết kế thu hồi quyền |

Lưu ý: P2 và P3 cùng lúc làm tăng số trường hợp biên so với phương án đơn giản. Nếu cần thu hẹp để ra pilot nhanh, đề xuất cắt giảm ở OPEN_QUESTIONS Q10.

## 3. Persona pilot

| Persona | Mô tả | Ưu tiên | Trạng thái |
|---|---|---|---|
| Gia sư cá nhân | Một người vừa dạy, vừa điểm danh, vừa thu tiền; vài lớp nhỏ; dùng điện thoại là chính | Điểm danh ít thao tác trên mobile, tổng kết học phí nhanh, nhắn phụ huynh | Pilot đầu tiên (đã duyệt) |
| Chủ trung tâm nhỏ | Chủ + vài giáo viên + kế toán/lễ tân | Phân quyền, báo cáo công nợ | Sau gia sư (đã duyệt thứ tự) |
| Phụ huynh | Xem lịch, chuyên cần, khoản phải thu của con | Đơn giản, bảo mật | Qua lời mời (đã duyệt) |

Số giáo viên pilot (3–5), chu kỳ pilot và thời lượng là mục tiêu đề xuất trong AGENTS.md §1, chưa có khách xác nhận (*Giả định*).

## 4. Actor và quyền (tóm tắt, chi tiết AGENTS.md §5.1)
PLATFORM_ADMIN, OWNER, MANAGER, TEACHER, ACCOUNTANT, GUARDIAN. Với gia sư cá nhân, một tài khoản đóng vai OWNER và đồng thời TEACHER (*Giả định*, cần xác nhận ở Q9).

## 5. Luồng nghiệp vụ rút gọn

**A. Đăng ký tổ chức:** tạo tài khoản → tạo tenant + provision → tạo lớp, nhập học viên, thiết lập học phí.
**B. Lớp và điểm danh:** tạo lớp → ghi danh → tạo buổi học (`class_session`) → điểm danh → chốt buổi.
**C. Học phí và thanh toán:** gán chính sách học phí → tạo hóa đơn nháp → chốt (snapshot) → thông báo phụ huynh → ghi nhận thu tiền (một phần hoặc đủ).

Thu trước và thu sau đều đi qua luồng C nhưng khác thời điểm tạo hóa đơn và cách xử lý chênh lệch; quy tắc cụ thể chờ Q2–Q5.

## 6. Phạm vi MVP đề xuất (chờ duyệt)

**Trong phạm vi:** đăng nhập và phân quyền cơ bản; học viên và người giám hộ; lớp, ghi danh, buổi học; điểm danh mobile-first; học phí theo buổi và theo tháng; hóa đơn, phiếu thu thủ công (tiền mặt/chuyển khoản), thu một phần, công nợ; Parent Portal qua lời mời (xem lịch, chuyên cần, khoản phải thu); báo cáo cơ bản và CSV.

**Ngoài phạm vi MVP:** marketplace, LMS, AI, chấm công/lương, kế toán tổng hợp, thanh toán tự động (SaaS hoặc học phí), tuyển sinh/landing page, hóa đơn điện tử theo quy định thuế, lịch lặp phức tạp, danh sách chờ.

**Thứ tự nhận thức rủi ro:** phần cách ly tenant (TASK-011/012) chặn mọi nghiệp vụ thật; không bỏ qua dù pilot ưu tiên gia sư.

## 7. Tiêu chí thành công pilot (đề xuất, chưa xác nhận)
Có 3–5 giáo viên dùng thử; hoàn tất một chu kỳ điểm danh và thu học phí thực tế; ghi lại thời gian thao tác, lỗi và phản hồi; xác minh sự sẵn sàng trả tiền.
