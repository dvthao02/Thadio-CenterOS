import { ApiError } from "@/lib/api-error";
import type { Membership } from "@/types/auth";
import type { CenterRole, RoleDataScope } from "@/types/role";
import type { StaffRole, StaffStatus, TeacherStatus } from "@/types/staff";

export const STAFF_ROLES: StaffRole[] = ["OWNER", "MANAGER", "TEACHER", "ACCOUNTANT"];

export const STAFF_ROLE_LABELS: Record<StaffRole, string> = {
  OWNER: "Chủ sở hữu",
  MANAGER: "Quản lý",
  TEACHER: "Giáo viên",
  ACCOUNTANT: "Kế toán",
};

export const ROLE_SCOPE_LABELS: Record<RoleDataScope, string> = {
  ORGANIZATION: "Toàn trung tâm",
  ASSIGNED_CLASSES: "Chỉ lớp được giao",
};

/** Tên cột/vai: vai có sẵn theo nhãn tiếng Việt, vai tự thêm theo tên chủ trung tâm đặt. */
export function roleName(role: CenterRole): string {
  return role.name ?? STAFF_ROLE_LABELS[role.key as StaffRole] ?? role.key;
}

export function membershipRoleLabel(membership: Pick<Membership, "roles" | "customRoles">): string {
  return [...membership.roles.map((role) => STAFF_ROLE_LABELS[role as StaffRole] ?? (role === "GUARDIAN" ? "Phụ huynh" : role)), ...(membership.customRoles ?? [])].join(", ");
}

export const STAFF_STATUS_LABELS: Record<StaffStatus, string> = {
  ACTIVE: "Đang hoạt động",
  REVOKED: "Đã thu hồi",
};

export const TEACHER_STATUS_LABELS: Record<TeacherStatus, string> = {
  ACTIVE: "Đang hoạt động",
  ARCHIVED: "Đã lưu trữ",
};

export function getStaffActionMessage(error: unknown): string {
  if (!(error instanceof ApiError)) return "Đã có lỗi không mong muốn. Vui lòng thử lại.";
  if (error.code === "LAST_OWNER_REQUIRED") return "Tổ chức phải còn ít nhất một Chủ sở hữu. Hãy cấp vai trò này cho người khác trước.";
  if (error.status === 404) return "Chưa có tài khoản với email/SĐT này. Hãy nhập Mật khẩu khởi tạo để tạo tài khoản mới.";
  if (error.status === 400) return "Thông tin chưa hợp lệ. Hãy kiểm tra mật khẩu tối thiểu 8 ký tự và chỉ chọn vai trò được phép.";
  if (error.status === 409) return "Nhân sự hoặc hồ sơ giáo viên đã được sử dụng. Hãy tải lại danh sách và kiểm tra liên kết hiện tại.";
  return error.problem?.detail ?? error.message;
}
