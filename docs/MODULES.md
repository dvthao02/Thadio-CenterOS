# ClassOS — Cây module, phụ thuộc và thứ tự làm

Phiên bản 0.1 · 2026-12-08 · Trạng thái: **chờ Product Owner duyệt từng bước**

Tình trạng lấy từ mã trên nhánh `feature/TASK-013-frontend` (route, controller) và [danh sách lỗi audit](audit/2026-12-08_c48a127/22_MASTER_ISSUE_REGISTER.md). Quy tắc nghiệp vụ chi tiết ở [BRD](BRD.md).

Ký hiệu: ✅ dùng được · ⚠️ có nhưng thiếu · ❌ chưa có

"Khung" = phần phải có để module dùng được trọn vẹn. "Để sau" = chi tiết làm sau khi mọi khung đã xong.

## 1. Cây module

```text
ClassOS
├── NỀN (cả ba cổng dùng chung)
│   ├── Tài khoản & đăng nhập        ⚠️  chưa đặt lại mật khẩu, chưa khóa tài khoản
│   ├── Phân quyền & phạm vi         ✅
│   ├── Cách ly dữ liệu theo schema  ✅
│   └── Ghi nhật ký (audit)          ⚠️  ghi thiếu một số thao tác
│
├── PLATFORM (/platform) — người vận hành ClassOS
│   ├── P1 Khách hàng (tổ chức)      ⚠️
│   ├── P2 Hệ thống & Schema         ⚠️
│   ├── P3 Gói & Thuê bao            ⚠️
│   ├── P4 Dashboard                 ❌  hiện chỉ có một đường dẫn
│   └── P5 Tài khoản & Nhật ký       ❌
│
├── MANAGEMENT (/manage) — trung tâm, giáo viên, kế toán
│   ├── M1 Cài đặt & Nhân sự         ⚠️
│   ├── M2 Học viên & Phụ huynh      ✅
│   ├── M3 Lớp, Ghi danh & Lịch      ⚠️
│   ├── M4 Điểm danh                 ✅
│   ├── M5 Học phí & Thu tiền        ⚠️
│   ├── M6 Thông báo                 ❌
│   └── M7 Báo cáo & Tổng quan       ✅
│
└── LEARNING (/learning) — phụ huynh
    ├── L1 Con của tôi (lịch, chuyên cần, hóa đơn, QR, lịch sử thu)  ✅
    └── L2 Nhận thông báo            ❌
```

## 2. Module nào ảnh hưởng module nào

Mũi tên `A → B` nghĩa là B dùng dữ liệu của A.

```mermaid
flowchart LR
    ID[Tài khoản] --> P1[P1 Khách hàng]
    P1 --> P2[P2 Schema]
    P1 --> P3[P3 Gói]
    P2 --> M1[M1 Cài đặt & Nhân sự]
    P3 -- giới hạn học viên --> M2[M2 Học viên]
    P1 --> P4[P4 Dashboard]
    P2 --> P4
    P3 --> P4
    M1 --> M3[M3 Lớp & Lịch]
    M2 --> M3
    M3 --> M4[M4 Điểm danh]
    M3 --> M5[M5 Học phí]
    M4 --> M5
    M1 -- tài khoản ngân hàng --> M5
    M5 --> M6[M6 Thông báo]
    M5 --> M7[M7 Báo cáo]
    M4 --> M7
    M2 --> L1[L1 Phụ huynh]
    M3 --> L1
    M4 --> L1
    M5 --> L1
    M6 --> L2[L2 Nhận thông báo]
```

Sửa một module thì phải kiểm tra lại:

| Sửa ở | Kiểm tra lại | Vì |
|---|---|---|
| Tài khoản, phân quyền | **Tất cả** | Mọi màn và API đi qua đây |
| P2 Schema, migration | Mọi module Management và Learning | Đổi cấu trúc dữ liệu của mọi khách hàng |
| P3 Gói | M2 (thêm, khôi phục, nhập CSV học viên) | Hạn mức học viên |
| M2 Học viên | M3, M5, L1 | Lưu trữ học viên sẽ đóng ghi danh |
| M3 Lớp, ghi danh, lịch | M4, M5, L1 | Quyết định ai được điểm danh và bị tính tiền |
| M4 Điểm danh | M5, M7, L1 | Học phí theo buổi tính từ điểm danh đã chốt |
| M5 Học phí | M6, M7, L1 | Công nợ và báo cáo lấy từ hóa đơn, phiếu thu |

## 3. Nội dung từng module

### Platform

| Module | Đã có | Khung còn thiếu | Để sau |
|---|---|---|---|
| **P1 Khách hàng** | Danh sách lọc theo trạng thái, tạo, chi tiết, tạm khóa, mở lại, lưu trữ | Tạo tài khoản chủ ngay trên màn hình (hiện phải gõ lệnh trên máy chủ, AUD-025); tìm theo tên; thông tin liên hệ | Ghi chú chăm sóc, xuất danh sách |
| **P2 Hệ thống & Schema** | Trạng thái tạo schema, thử lại khi lỗi | Mỗi khách hàng đang ở phiên bản migration nào, ai lỗi (AUD-022); worker còn chạy không (AUD-011) | Nâng cấp hàng loạt có kiểm soát, sao lưu theo khách hàng |
| **P3 Gói & Thuê bao** | 4 gói cố định; đổi, hủy thuê bao trong chi tiết khách hàng | Danh sách sắp hết hạn và hết hạn; ghi nhận tiền thuê bao thu tay | Sửa gói trên màn hình, thanh toán tự động |
| **P4 Dashboard** | — | Số khách hàng theo trạng thái; tạo schema lỗi; thuê bao sắp hết hạn | Biểu đồ tăng trưởng, doanh thu |
| **P5 Tài khoản & Nhật ký** | Xác thực 2 bước cho quản trị | Đặt lại mật khẩu, khóa tài khoản (AUD-007); xem nhật ký (AUD-023) | Nhiều mức quyền quản trị |

Ràng buộc của P2: màn hình chỉ **xem trạng thái và đặt yêu cầu**; việc đổi cấu trúc dữ liệu do worker riêng làm. API đang chạy không được có quyền tạo, sửa bảng (AGENTS.md §4).

P4 đứng đầu menu nhưng làm **sau** P1–P3, vì nó chỉ tổng hợp số liệu của ba module đó.

### Management

| Module | Đã có | Khung còn thiếu | Để sau |
|---|---|---|---|
| **M1 Cài đặt & Nhân sự** | Thêm nhân sự, vai trò, hồ sơ giáo viên; tài khoản ngân hàng | Thông tin trung tâm và chi nhánh; đổi mật khẩu cho nhân sự | Nhiều chi nhánh |
| **M2 Học viên & Phụ huynh** | Hồ sơ, nhập CSV, phụ huynh, cấp tài khoản, thẻ QR | Nút xuất dữ liệu học viên | Xóa/ẩn danh theo yêu cầu (AUD-012) |
| **M3 Lớp, Ghi danh & Lịch** | Tạo lớp, phân công, ghi danh, tạo từng buổi, kết thúc lớp | Sửa thông tin lớp; tạo lịch lặp; sửa buổi (AUD-019) | Chuyển lớp, bảo lưu, học bù |
| **M4 Điểm danh** | Điểm danh, quét QR, chốt, điều chỉnh | — | Cảnh báo khi điều chỉnh sau khi đã phát hành hóa đơn (AUD-020) |
| **M5 Học phí & Thu tiền** | Chính sách, hóa đơn, phát hành, phiếu thu, công nợ | Hạn đóng, giảm giá, số dư đầu kỳ, màn chốt cuối tháng; sửa chính sách; xem và in phiếu thu | Thu thừa, hoàn tiền, thu trước, chia theo buổi |
| **M6 Thông báo** | — | Chép tin nhắn kèm QR để gửi Zalo | Gửi tự động |
| **M7 Báo cáo & Tổng quan** | Công nợ, thu tiền, chuyên cần, CSV | — | Báo cáo nâng cao |

## 4. Thứ tự làm, duyệt từng bước

Mỗi bước: tôi trình phạm vi và màn hình dự kiến → bạn duyệt → code kèm test → bạn xem chạy thử → duyệt commit → bước sau.

| Bước | Nội dung | Phụ thuộc | Trạng thái |
|---|---|---|---|
| 0 | Chốt đợt sửa lỗi lõi: commit, nâng cấp dữ liệu máy dev, chạy lại backend | — | Chờ duyệt |
| 1 | P1 Khách hàng | 0 | Chờ duyệt |
| 2 | P2 Hệ thống & Schema | 1 | |
| 3 | P3 Gói & Thuê bao | 1 | |
| 4 | P4 Dashboard | 1, 2, 3 | |
| 5 | P5 Tài khoản & Nhật ký | 1; cần trả lời câu O6 trong BRD | |
| 6 | M1 Cài đặt & Nhân sự | 5 (đổi, đặt lại mật khẩu) | |
| 7 | M3 Lớp & Lịch (M2, M4 đã đủ khung trừ nút xuất dữ liệu) | 6 | |
| 8 | M5 Học phí & Thu tiền | 7; cần trả lời câu O1 trong BRD | |
| 9 | M6 Thông báo + L2 | 8 | |
| 10 | Làm các mục "Để sau" theo ưu tiên | | |

**Phương án đi pilot sớm:** 0 → 1 → 8 → 9, rồi mới quay lại 2–7. Lý do: với 3–5 khách hàng đầu, schema và thuê bao theo dõi bằng tay được, còn thiếu hạn đóng, giảm giá, số dư đầu kỳ và gửi thông báo thì giáo viên không dùng được cho một kỳ thu thật.

Trước khi dùng dữ liệu thật vẫn phải có kho mã từ xa, CI và sao lưu (AUD-004, 009, 010) và các điều kiện trong [Go/No-Go](audit/2026-12-08_c48a127/27_RELEASE_GO_NO_GO.md).
