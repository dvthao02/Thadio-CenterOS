# P1 — Module Khách hàng (Platform)

2026-12-08 · Trạng thái: **đã thay bằng [PLATFORM_ADMIN.md](PLATFORM_ADMIN.md), không dùng nữa** · Vị trí trong lộ trình: [MODULES.md](MODULES.md) bước 1

"Khách hàng" là tên trên giao diện cho một tổ chức (kể cả gia sư cá nhân). Trong mã, API và database vẫn là `tenant`.

## 1. Mục tiêu

Người vận hành đưa một khách hàng mới vào dùng được **hoàn toàn trên màn hình**, không phải gõ lệnh trên máy chủ (AUD-025).

## 2. Màn hình

```text
Khách hàng
├── Danh sách      tìm theo tên hoặc đường dẫn · lọc trạng thái
│                  cột: tên, chủ, liên hệ, trạng thái, ngày tạo
├── Thêm mới
│   ├── Tổ chức    tên · đường dẫn (tự gợi ý từ tên, sửa được)
│   ├── Chủ        email hoặc số điện thoại
│   │              chưa có tài khoản → thêm họ tên và mật khẩu tạm
│   └── Liên hệ    người liên hệ, điện thoại, email, ghi chú
├── Chi tiết       sửa tên và liên hệ · chủ kèm email/điện thoại
│                  trạng thái tạo schema (tiếng Việt) · thuê bao · tạm khóa, mở lại, lưu trữ
└── Tài khoản của chủ
                   đăng nhập bằng mật khẩu tạm → bắt buộc đổi mật khẩu
                   đổi mật khẩu bất cứ lúc nào ở trang Tài khoản & bảo mật
```

## 3. Quy tắc

| # | Quy tắc |
|---|---|
| 1 | Email/điện thoại đã có tài khoản thì gắn làm chủ, **không** đổi mật khẩu và không đổi tên của tài khoản đó. |
| 2 | Tạo tài khoản chủ, tổ chức, quyền OWNER, thuê bao dùng thử và yêu cầu tạo schema nằm trong một transaction: lỗi thì không tạo gì. |
| 3 | Tài khoản được tạo bằng mật khẩu tạm bị backend chặn mọi API cho đến khi đổi mật khẩu (trừ đăng nhập, đổi mật khẩu, đăng xuất). Không chỉ chặn ở giao diện. |
| 4 | Không ghi mật khẩu, email, điện thoại vào log. Tạo và sửa khách hàng đều ghi nhật ký. |
| 5 | Chỉ quản trị platform có quyền; chủ tổ chức gọi API này nhận 403. |

## 4. Thay đổi kỹ thuật

- Migration platform `V012`: cột liên hệ và ghi chú cho `tenants`; `users.must_change_password`.
- `POST /platform/tenants` nhận thêm `ownerName`, `ownerInitialPassword`, liên hệ.
- `GET /platform/tenants` nhận thêm `q`; trả thêm tên chủ và liên hệ.
- Thêm `PATCH /platform/tenants/{id}` (tên, liên hệ, ghi chú).
- Chi tiết trả thêm email/điện thoại của chủ.

## 5. Xong khi

1. Thêm khách hàng có chủ chưa có tài khoản → chủ đăng nhập, bị yêu cầu đổi mật khẩu, đổi xong vào được tổ chức của mình.
2. Thêm khách hàng cho tài khoản đã có → mật khẩu cũ vẫn dùng được.
3. Trùng đường dẫn hoặc mật khẩu tạm không đạt → báo lỗi rõ, không tạo tài khoản mồ côi.
4. Đang dùng mật khẩu tạm mà gọi API khác → bị chặn.
5. `infra/ops/check.ps1` đạt toàn bộ (module này đụng đăng nhập nên phải chạy hết).

Lưu ý: tổ chức chỉ chuyển sang "Hoạt động" khi worker tạo schema đang chạy. Trên máy dev hiện chạy tay; theo dõi worker thuộc P2.

## 6. Không làm trong bước này

Đặt lại mật khẩu quên và khóa tài khoản (P5) · quản lý gói và tiền thuê bao (P3) · trạng thái migration (P2) · dashboard (P4) · khách tự đăng ký · bắt đổi mật khẩu tạm cho nhân sự và phụ huynh (M1).
