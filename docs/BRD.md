# ClassOS — Business Requirements (BRD)

Phiên bản 0.1 · 2026-12-08 · Trạng thái: **bản nháp chờ Product Owner duyệt**

Nhãn dùng trong tài liệu:
- **[Chốt]** Product Owner đã quyết định.
- **[Đề xuất]** chưa được duyệt; chưa được code.

Trạng thái so với mã hiện tại: `CÓ` · `LỖI` (kèm mã trong [audit](audit/2026-12-08_c48a127/22_MASTER_ISSUE_REGISTER.md)) · `CHƯA`.

## 1. Phạm vi đã chốt ngày 2026-12-08

| # | Quyết định |
|---|---|
| S1 | **[Chốt]** Tính học phí theo buổi **và** theo tháng; thu trước **và** thu sau. Thay Q10 (pilot chỉ thu sau theo buổi). |
| S2 | **[Chốt]** Hỗ trợ học bù, giảm học phí, hoàn tiền và tiền thừa, chuyển lớp và bảo lưu. Thay phần "để sau" của Q3, Q4. |
| S3 | **[Chốt]** Lưu trữ học viên hoặc kết thúc lớp thì tự đóng ghi danh theo ngày người dùng chọn. Phí các buổi đã học trước đó vẫn tính. |
| S4 | **[Chốt]** Thông báo học phí: sao chép tin nhắn và QR, người dùng tự gửi qua Zalo. |
| S5 | **[Chốt]** Bổ sung thêm các trường hợp cần thiết khác (đề xuất ở mục 5, chờ chọn). |

## 2. Hai nguyên tắc nền

**[Đề xuất] N1 — Một "số dư học viên" duy nhất.** Mọi khoản trung tâm đang giữ của học viên (thu thừa, buổi thu trước nhưng không học, chuyển lớp, bảo lưu) đi vào một sổ số dư chỉ ghi thêm. Số dư được trừ vào hóa đơn sau hoặc hoàn lại. Số dư không âm. Một cơ chế thay cho năm cách xử lý riêng.

**[Đề xuất] N2 — Không sửa lịch sử tiền.** Giữ BR-008: hóa đơn đã phát hành và phiếu thu không sửa; mọi thay đổi là một bản ghi mới có lý do, người làm và thời điểm.

Thứ tự tính một hóa đơn: **phí phát sinh → trừ giảm giá → trừ số dư → còn phải thu.**

## 3. Cách tính và thời điểm thu

Chọn ở **từng ghi danh** (đã chốt ở Q3 cũ): cách tính (theo buổi / theo tháng) và thời điểm thu (trước / sau).

| Mã | Trường hợp | Quy tắc | Ví dụ nghiệm thu | Hiện trạng |
|---|---|---|---|---|
| F1 | Theo buổi, thu sau | **[Chốt]** Tính buổi đã chốt: có mặt, đi muộn, vắng không phép. Vắng có phép và buổi hủy không tính. | 150.000/buổi; tháng có 6 có mặt, 1 muộn, 1 vắng phép → **1.050.000** | `CÓ` (AUD-001, 002 đã sửa 2026-12-08) |
| F2 | Theo tháng, thu sau | **[Đề xuất]** Học đủ tháng thu đủ. Vào hoặc nghỉ giữa tháng: học phí × số buổi lớp có trong thời gian ghi danh ÷ tổng số buổi của lớp trong tháng, làm tròn xuống 1.000đ. Vắng không làm giảm phí. | 800.000/tháng, lớp 8 buổi, vào học khi còn 5 buổi → **500.000** | `CÓ` thu đủ tháng; `CHƯA` chia theo buổi |
| F3 | Theo buổi, thu trước | **[Đề xuất]** Đầu kỳ thu theo số buổi đã xếp lịch. Cuối kỳ, buổi vắng phép hoặc bị hủy mà không bù được cộng vào số dư. | Thu 8 × 150.000 = 1.200.000; 1 vắng phép, 1 buổi hủy, không bù → số dư **300.000**; kỳ sau phải thu **900.000** | `CHƯA` |
| F4 | Theo tháng, thu trước | **[Đề xuất]** Đầu kỳ thu đủ tháng. Buổi trung tâm hủy mà không bù thì cộng số dư theo tỷ lệ buổi. | 800.000, hủy 1/8 buổi → số dư **100.000**; kỳ sau phải thu **700.000** | `CHƯA` |
| F5 | Trọn khóa, gói buổi | **[Đề xuất]** Giữ như hiện có; khoản chưa từng lập hóa đơn phải được cảnh báo ở kỳ sau. | Gán khóa 3.000.000 tháng 3, quên lập → tháng 4 vẫn nhắc | `CÓ`; `LỖI` AUD-021 |

Điều kiện kèm theo của thu trước **[Đề xuất]**: lịch học phải tạo trước cho cả kỳ (backend đã sinh lịch lặp, chưa có màn hình); được phát hành hóa đơn trước khi kỳ kết thúc; một học viên có thể có một hóa đơn thu trước và một hóa đơn thu sau trong cùng tháng (đổi Q5).

## 4. Tình huống đã chốt cần hỗ trợ

| Mã | Tình huống | Quy tắc đề xuất | Ví dụ nghiệm thu | Hiện trạng |
|---|---|---|---|---|
| H1 | Học bù | **[Đề xuất]** Gắn một buổi bù với một buổi vắng phép hoặc buổi bị hủy; được bù ở lớp khác. Thu sau: buổi vắng không tính, buổi bù tính như buổi thường. Thu trước: buổi bù thay buổi đã trả, không thu thêm, không cộng số dư. Vắng không phép không được bù. | Thu sau: vắng phép + học bù → **150.000**. Thu trước: vắng phép + học bù → thu thêm **0** | `CHƯA` |
| G1 | Giảm học phí | **[Đề xuất]** Theo ghi danh: phần trăm hoặc số tiền, có ngày hiệu lực và lý do; chỉ OWNER; hiện thành dòng riêng trên hóa đơn. Anh chị em: người dùng tự gán, hệ thống không tự suy. | 1.200.000 giảm 10% → **1.080.000** | `CHƯA` (chỉ điều chỉnh tay sau phát hành) |
| T1 | Thu thừa | **[Đề xuất]** Cho phép; phần dư vào số dư. | Nợ 1.050.000, đóng 1.100.000 → hóa đơn đã trả đủ, số dư **50.000** | `CHƯA` (hiện bị từ chối) |
| T2 | Hoàn tiền | **[Đề xuất]** Chỉ hoàn từ số dư; chỉ OWNER; có lý do, hình thức chi, audit. Hủy phiếu thu nhập sai không phải hoàn tiền. | Số dư 300.000, hoàn 300.000 → số dư **0** | `CHƯA` |
| C1 | Chuyển lớp | **[Đề xuất]** Một thao tác: đóng ghi danh cũ, mở ghi danh mới từ ngày chọn. Phần thu trước chưa học vào số dư. Nợ cũ ở lại với học viên. | Trả trước 8 × 150.000, chuyển sau 3 buổi → số dư **750.000**; lớp mới còn 4 buổi × 200.000 = 800.000 → phải thu **50.000** | `CHƯA` |
| B1 | Bảo lưu | **[Đề xuất]** Tạm ngưng ghi danh từ ngày đến ngày. Thời gian đó không tính phí; phần thu trước vào số dư. | Thu trước 800.000/8 buổi, bảo lưu trùng 4 buổi → số dư **400.000** | `CHƯA` |
| NH1 | Nghỉ học | **[Chốt]** Hỏi ngày nghỉ, đóng mọi ghi danh trong cùng một thao tác. **[Đề xuất]** Nếu đã có điểm danh sau ngày đó thì chặn và báo. | Nghỉ sau 3 buổi, 150.000/buổi → hóa đơn cuối **450.000**, kỳ sau không phát sinh | `CÓ` (AUD-003 đã sửa 2026-12-08; phần chặn [Đề xuất] đã làm, chờ duyệt) |
| TB1 | Thông báo Zalo | **[Chốt]** Từ hóa đơn đã phát hành: sao chép tin nhắn và tải QR. **[Đề xuất]** Nội dung: tên trung tâm, học viên, kỳ, số còn phải thu, hạn đóng, tài khoản, nội dung chuyển khoản; đánh dấu "đã gửi". | Số tiền trong tin nhắn bằng số còn phải thu trên hóa đơn | `CHƯA` |

## 5. Trường hợp bổ sung đề xuất (S5, cần chọn)

| Mã | Trường hợp | Vì sao | Mức đề xuất |
|---|---|---|---|
| E1 | **Số dư và nợ đầu kỳ** khi chuyển từ sổ/Excel sang | Không có thì không bắt đầu dùng giữa chừng được | Cần cho pilot |
| E2 | **Hạn đóng, danh sách quá hạn, tin nhắc nợ** | Hóa đơn hiện không có hạn đóng | Cần cho pilot |
| E3 | **Màn "Việc cuối tháng"**: buổi chưa chốt, ghi danh chưa gán phí, nháp chưa phát hành, hóa đơn chưa gửi | Tránh sót tiền; nối cả quy trình vào một màn | Cần cho pilot |
| E4 | Nghỉ lễ: hủy hàng loạt buổi của mọi lớp theo khoảng ngày | Đỡ thao tác lặp | Nên có |
| E5 | Giáo viên dạy thay một buổi | Người dạy thay cần quyền điểm danh đúng buổi đó | Nên có |
| E6 | Phí phát sinh một lần (sách, đồng phục, lệ phí thi) | Thường gặp ở trung tâm | Nên có |
| E7 | In hoặc gửi biên nhận thu tiền | Phụ huynh nộp tiền mặt cần bằng chứng | Nên có |
| E8 | Học thử trước khi ghi danh | Chưa biết nhu cầu | Để sau |

## 6. Câu hỏi còn mở

| # | Câu hỏi | Chặn |
|---|---|---|
| O1 | Chia học phí tháng theo số buổi (F2) và làm tròn xuống 1.000đ có đúng cách bạn đang thu không? | F2, F4, B1 |
| O2 | Buổi bù phải học trong bao lâu? Quá hạn thì cộng số dư hay mất? | H1, F3 |
| O3 | Bảo lưu tối đa bao lâu? | B1 |
| O4 | Ai được giảm giá và hoàn tiền: chỉ OWNER hay cả MANAGER? | G1, T2 |
| O5 | Người kiêm giáo viên và kế toán được điểm danh lớp nào? | AUD-032 |
| O6 | Ai được đặt lại mật khẩu của tài khoản dùng chung nhiều trung tâm? Đề xuất: chỉ platform admin; OWNER chỉ thu hồi quyền ở trung tâm mình. | AUD-007 |

## 7. Tác động kỹ thuật

Các mục sau **đụng vào lõi tiền** và cần migration mới (không sửa migration đã chạy):

| Hiện tại | Cần đổi | Cho |
|---|---|---|
| Phiếu thu bắt buộc phân bổ hết vào hóa đơn | Phần dư ghi vào sổ số dư | T1, N1 |
| Dòng hóa đơn chỉ là số dương, bốn loại phí | Thêm dòng giảm giá và trừ số dư | G1, F3, F4 |
| Một hóa đơn sống cho mỗi học viên mỗi tháng | Phân biệt thu trước và thu sau | F3, F4 |
| Không lập nháp kỳ tương lai; không phát hành trước khi hết kỳ | Cho phép với thu trước | F3, F4 |
| Hóa đơn không có hạn đóng | Thêm hạn đóng | E2, TB1 |
| Ghi danh chỉ có đang học hoặc đã kết thúc | Thêm khoảng tạm ngưng | B1 |
| Không có liên kết buổi bù | Thêm liên kết với buổi vắng hoặc hủy | H1 |

## 8. Thứ tự thực hiện đề xuất

Mỗi đợt đi trọn từ quy tắc → backend và test → màn hình → chạy thử đúng vai trò. Ví dụ ở mục 3 và 4 là test nghiệm thu.

| Đợt | Nội dung | Xong khi |
|---|---|---|
| 0 | Remote riêng, CI, sao lưu (AUD-004, 009, 010) | Mã và dữ liệu mất máy vẫn khôi phục được |
| 1 | Sửa lỗi lõi: AUD-001, 002, 005, 006, 008, 014; nghỉ học (NH1) | Một chu kỳ theo buổi, thu sau chạy đúng cho từng vai (code và test tự động đạt 2026-12-08; chưa chạy thử đúng vai trên backend thật) |
| 2 | Thông báo Zalo, hạn đóng, giảm giá, số dư đầu kỳ, màn cuối tháng (TB1, E1–E3, G1) | **Pilot được** với người thu sau theo buổi |
| 3 | Sổ số dư, thu thừa, hoàn tiền (T1, T2) | Đối soát: tiền thu = đã phân bổ + số dư + đã hoàn |
| 4 | Theo tháng chia buổi, thu trước (F2–F4) | Đạt các ví dụ F2–F4 |
| 5 | Học bù, chuyển lớp, bảo lưu (H1, C1, B1) | Đạt các ví dụ H1, C1, B1 |

Trước khi dùng dữ liệu thật còn phải đóng các điều kiện ở [Release Go/No-Go](audit/2026-12-08_c48a127/27_RELEASE_GO_NO_GO.md) (tài khoản, bảo mật, dữ liệu trẻ em, giám sát).
