# So sánh ClassOS với thị trường và hướng sản phẩm

2026-12-08 · Trạng thái: **ý kiến đề xuất, chờ Product Owner chọn**

Thông tin đối thủ lấy từ **trang quảng cáo của chính họ**, đọc ngày 2026-12-08, chưa dùng thử và chưa kiểm chứng. Thông tin ClassOS lấy từ mã trên máy.

## 1. Kết luận

**Chưa đủ để thành sản phẩm.** Lõi tính tiền chắc, nhưng chưa ai ngoài máy phát triển dùng được, và những thứ giáo viên nhìn thấy đang kém các gói miễn phí.

## 2. So tính năng

| Khả năng | ClassOS | Thị trường |
|---|---|---|
| Điểm danh, quét QR | Có | Phổ biến |
| Học phí theo buổi, theo tháng, trọn khóa | Có | Phổ biến |
| QR chuyển khoản | Có | Phổ biến |
| Chạy trên mạng, tự đăng ký | **Không** | Cả 7 sản phẩm đã xem |
| Gửi thông báo qua Zalo | **Không** | Nhiều nơi gửi tay miễn phí, gửi tự động ở gói trả phí |
| Phụ huynh xem bằng link, không cần tài khoản | **Không** (phải có tài khoản) | Loppi, Klassi, CenStu, Sổ Gia Sư, Schoolory |
| Giảm học phí | **Không** | Ghi Danh Việt, CenStu, Sổ Gia Sư |
| Học bù | **Không** | Ghi Danh Việt, CenStu, Sổ Gia Sư, Schoolory |
| Lịch lặp hằng tuần | Có ở backend, chưa có màn hình | Ghi Danh Việt, CenStu, Sổ Gia Sư, Schoolory |
| Tự đối soát chuyển khoản | Không | ClassQR, Ghi Danh Việt, Schoolory (gói trả phí) |
| Bài tập, nhận xét gửi phụ huynh | Không | Phổ biến |
| Cài như ứng dụng trên điện thoại | Không | Loppi, Sổ Gia Sư, CenStu |
| Hóa đơn đã chốt không sửa được, nhật ký, tách vai, tách dữ liệu | **Có, làm kỹ** | Không thấy các trang quảng cáo nói tới (không có nghĩa là họ không có) |

## 3. Giá đang có trên thị trường (đồng/tháng)

| Sản phẩm | Miễn phí | Trả phí |
|---|---|---|
| Sổ Gia Sư | 8 học viên | khoảng 42.000–60.000; tự công bố hơn 4.000 giáo viên |
| Loppi | 10 học viên | 30.000 (25) · 79.000 (75) · 149.000 (200) |
| Ghi Danh Việt | 50 lượt học, đủ tính năng | 199.000 (151 trở xuống) · 399.000 (400 trở xuống) |
| ClassQR | 30 học viên, 3 lớp | không công bố |
| Klassi | 1 lớp | 250.000 (giáo viên) |
| Schoolory | Không | từ 39 USD |

Giá giả định trong AGENTS.md §15 (giáo viên 99.000) **không cạnh tranh** ở nhóm gia sư cá nhân.

## 4. Ba hướng

| | A. Gia sư cá nhân (kế hoạch hiện tại) | B. Trung tâm nhỏ cần kiểm soát tiền | C. Làm theo đơn đặt hàng |
|---|---|---|---|
| Khách | 1 người dạy | 2–10 giáo viên, 50–300 học viên, có người thu tiền riêng | Từng trung tâm cụ thể |
| Lý do mua | Tiện, rẻ | Chủ biết ai thu, thu bao nhiêu, còn thiếu ai | Được chỉnh theo ý và hỗ trợ tận nơi |
| Lợi thế hiện có | Gần như không | Hóa đơn bất biến, nhật ký, tách vai | Toàn bộ mã nguồn |
| Cạnh tranh | Rất gắt, nhiều gói miễn phí | Gắt vừa; vẫn có Ghi Danh Việt, CenStu, Loppi | Thấp, nhưng khó nhân rộng |
| Phải làm thêm | Rất nhiều và phải hoàn hảo trên điện thoại | Mục 5 | Tùy hợp đồng |

**Đề xuất: B, có điều kiện kiểm chứng trước.** Lợi thế của B chưa được khách nào xác nhận. Trước khi code thêm: (1) hỏi 5 chủ trung tâm đang thu tiền thế nào và đau nhất chỗ nào; (2) tự dùng thử Ghi Danh Việt và CenStu một chu kỳ. Nếu các công cụ đó đã giải quyết được nỗi đau của họ thì chuyển sang C.

## 5. Tối thiểu để bán được theo hướng B

1. **Chạy thật:** máy chủ, tên miền, HTTPS, sao lưu ngoài máy, CI, cảnh báo (AUD-009, 010, 011).
2. **Trọn chu kỳ tiền:** giảm giá, nợ đầu kỳ, hạn đóng, màn chốt cuối tháng, in phiếu thu, tiền thừa.
3. **Báo phụ huynh:** chép tin nhắn Zalo kèm link hóa đơn và QR.
4. **Vào dùng nhanh:** nhập Excel gồm cả nợ cũ, lịch lặp.
5. **Dữ liệu cá nhân:** điều khoản, đồng ý, xóa hoặc ẩn danh.

Sau khi bán được: tự đối soát chuyển khoản, học bù, nhận xét học tập.

Link hóa đơn không cần đăng nhập ở mục 3 đụng quy tắc BR-010. Đề xuất: link chỉ hiện **một hóa đơn** (số tiền, dòng phí, QR), có hạn và thu hồi được; hồ sơ học viên vẫn cần đăng nhập.

## 6. Bối cảnh pháp lý (nguồn thứ cấp, cần người có chuyên môn xác nhận)

- Dạy thêm ngoài nhà trường có thu tiền phải đăng ký kinh doanh và công khai mức thu (Thông tư 29/2024, sửa bởi Thông tư 19/2026).
- Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15 và Nghị định 356/2025 có hiệu lực từ 01/01/2026.
- Hộ kinh doanh doanh thu trên 1 tỷ đồng/năm phải dùng hóa đơn điện tử; phiếu thu của ClassOS không phải hóa đơn điện tử.

## 7. Nguồn

- [Loppi](https://loppi.io.vn/bang-gia) · [Klassi](https://klassi.vn/pricing) · [ClassQR](https://classqr.vn/) · [Ghi Danh Việt](https://ghidanhviet.com/) · [CenStu](https://censtu.com/) · [Sổ Gia Sư](https://sogiasu.com/pricing) · [Schoolory](https://schoolory.com/vi/pricing)
- [Quy định dạy thêm 2026–2027](https://luatvietnam.vn/linh-vuc-khac/tong-hop-quy-dinh-day-them-hoc-them-moi-nhat-883-112343-article.html) · [Hộ kinh doanh dạy thêm](https://xcyber.vn/ho-kinh-doanh-day-them/) · [Luật BVDLCN (PwC)](https://www.pwc.com/vn/vn/publications/legal-news-brief/250811-personal-data-protection-law.html) · [Nghị định 356/2025 (EY)](https://www.ey.com/vi_vn/technical/tax/tax-and-law-updates/nghi-dinh-so-356-2025-nd-cp-quy-dinh-chi-tiet-mot-so-dieu-va-bien-phap-thi-hanh-luat-bao-ve-du-lieu-ca-nhan)
