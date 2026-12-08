/** Nhãn tiếng Việt cho bảng phân quyền. Thứ tự trong các danh sách là thứ tự hiển thị; mã lạ hiện nguyên mã. */

export const TENANT_ROLE_COLUMNS = [
  { code: "OWNER", label: "Chủ trung tâm" },
  { code: "MANAGER", label: "Quản lý" },
  { code: "TEACHER", label: "Giáo viên" },
  { code: "ACCOUNTANT", label: "Kế toán" },
  { code: "GUARDIAN", label: "Phụ huynh" },
];

export const DATA_SCOPE_LABELS: Record<string, string> = {
  ORGANIZATION: "Toàn trung tâm",
  ASSIGNED_CLASSES: "Lớp được giao",
  LINKED_CHILDREN: "Con của mình",
};

export const PERMISSION_GROUPS: { title: string; items: [string, string][] }[] = [
  {
    title: "Học viên và phụ huynh",
    items: [
      ["student.read", "Xem học viên"],
      ["student.create", "Thêm học viên"],
      ["student.update", "Sửa học viên"],
      ["guardian.manage", "Quản lý phụ huynh"],
      ["data.export", "Xuất dữ liệu học viên"],
    ],
  },
  {
    title: "Lớp học và điểm danh",
    items: [
      ["class.read", "Xem lớp"],
      ["class.manage", "Tạo, sửa lớp"],
      ["enrollment.manage", "Ghi danh"],
      ["schedule.manage", "Xếp lịch học"],
      ["attendance.read", "Xem điểm danh"],
      ["attendance.write", "Điểm danh"],
      ["attendance.adjust", "Sửa điểm danh đã chốt"],
    ],
  },
  {
    title: "Học phí và thu tiền",
    items: [
      ["tuition.read", "Xem học phí"],
      ["tuition.manage", "Lập học phí, hóa đơn"],
      ["tuition.finalize", "Phát hành, điều chỉnh hóa đơn"],
      ["payment.read", "Xem phiếu thu"],
      ["payment.record", "Ghi thu tiền"],
      ["report.read", "Xem báo cáo"],
    ],
  },
  {
    title: "Tổ chức",
    items: [
      ["branch.read", "Xem chi nhánh"],
      ["branch.manage", "Quản lý chi nhánh"],
      ["teacher.read", "Xem giáo viên"],
      ["teacher.manage", "Quản lý giáo viên"],
      ["membership.manage", "Phân vai cho nhân viên"],
      ["settings.manage", "Đổi tài khoản nhận tiền"],
    ],
  },
  { title: "Cổng phụ huynh", items: [["parent.read", "Xem thông tin của con"]] },
];

export const PLATFORM_PERMISSION_LABELS: Record<string, string> = {
  "platform.tenant.read": "Xem trung tâm, gói, tình trạng hệ thống",
  "platform.tenant.manage": "Tạo, khóa, mở trung tâm và đổi gói",
  "platform.user.manage": "Quản lý tài khoản người dùng",
  "platform.audit.read": "Xem nhật ký",
  "platform.billing.manage": "Xem, ghi và hủy thanh toán thuê bao",
  "platform.settings.manage": "Sửa giá, hạn mức gói và dùng thử",
  "platform.backup.manage": "Xem lịch sử và yêu cầu sao lưu",
  "platform.support.manage": "Ghi và xử lý sổ hỗ trợ",
  "platform.diagnostics.manage": "Xem và xử lý lỗi kỹ thuật",
};
