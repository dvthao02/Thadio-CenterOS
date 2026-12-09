import type { PermissionGroups } from "@/components/permission-matrix";

/** Nhãn tiếng Việt cho bảng quyền của nhân viên ClassOS. Thứ tự ở đây là thứ tự hiển thị. */
export const PLATFORM_PERMISSION_GROUPS: PermissionGroups = [
  {
    title: "Trung tâm",
    items: [
      ["platform.tenant.read", "Xem trung tâm, gói và cài đặt"],
      ["platform.tenant.manage", "Tạo, sửa, khóa, mở trung tâm"],
      ["platform.subscription.manage", "Đổi và hủy thuê bao"],
      ["platform.owner.manage", "Thêm, gỡ chủ và nhân sự của trung tâm (mở được dữ liệu học viên)"],
    ],
  },
  {
    title: "Tiền thuê bao",
    items: [
      ["platform.billing.read", "Xem thanh toán và doanh thu"],
      ["platform.billing.record", "Ghi thu và gia hạn"],
      ["platform.billing.void", "Hủy khoản thu"],
      ["platform.settings.manage", "Sửa giá gói, dùng thử, tài khoản nhận tiền"],
    ],
  },
  {
    title: "Tài khoản người dùng",
    items: [
      ["platform.user.read", "Xem tài khoản"],
      ["platform.user.manage", "Tạo, khóa, mở, đăng xuất"],
      ["platform.user.recover", "Cấp link mật khẩu, gỡ xác thực hai lớp (vào được tài khoản người khác)"],
    ],
  },
  {
    title: "Chăm sóc khách hàng",
    items: [
      ["platform.support.read", "Xem sổ hỗ trợ, ghi chú, thông báo"],
      ["platform.support.manage", "Ghi và xử lý hỗ trợ, chăm sóc"],
      ["platform.announcement.manage", "Gửi và gỡ thông báo cho trung tâm"],
    ],
  },
  {
    title: "Hệ thống",
    items: [
      ["platform.system.read", "Xem tình trạng hệ thống và database"],
      ["platform.audit.read", "Xem nhật ký"],
      ["platform.diagnostics.read", "Xem lỗi kỹ thuật"],
      ["platform.diagnostics.manage", "Đổi trạng thái lỗi kỹ thuật"],
      ["platform.backup.read", "Xem lịch sử sao lưu"],
      ["platform.backup.manage", "Yêu cầu sao lưu"],
    ],
  },
];
