import type { PermissionGroups } from "@/components/permission-matrix";

/** Nhãn tiếng Việt cho quyền trong trung tâm. Thứ tự ở đây là thứ tự hiển thị. */
export const TENANT_PERMISSION_GROUPS: PermissionGroups = [
  {
    title: "Học viên và phụ huynh",
    items: [
      ["student.read", "Xem học viên"],
      ["student.create", "Thêm học viên"],
      ["student.update", "Sửa học viên"],
      ["guardian.read", "Xem phụ huynh"],
      ["guardian.manage", "Sửa phụ huynh, cấp tài khoản phụ huynh"],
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
      ["membership.manage", "Quản lý nhân sự và phân quyền"],
      ["settings.manage", "Đổi tài khoản nhận tiền"],
    ],
  },
];
