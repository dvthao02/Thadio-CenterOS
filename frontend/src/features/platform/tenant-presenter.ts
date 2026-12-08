import type { BadgeTone } from "@/components/ui/badge";
import type { ProvisionErrorCode, TenantStatus } from "@/types/tenant";

export const TENANT_STATUS_LABELS: Record<TenantStatus, string> = {
  PROVISIONING: "Đang khởi tạo",
  ACTIVE: "Hoạt động",
  FAILED: "Khởi tạo lỗi",
  SUSPENDED: "Tạm khóa",
  ARCHIVED: "Đã lưu trữ",
};

export const PROVISION_ERROR_LABELS: Record<ProvisionErrorCode, string> = {
  MIGRATION_FAILED: "Migration tenant thất bại",
  SCHEMA_CONFLICT: "Xung đột schema",
  VERIFICATION_FAILED: "Kiểm tra sau khởi tạo thất bại",
  ATTEMPTS_EXCEEDED: "Vượt số lần thử",
  TENANT_STATE_CHANGED: "Trạng thái tổ chức đã thay đổi",
  UNEXPECTED: "Lỗi không mong muốn",
};

export function statusTone(status: TenantStatus): BadgeTone {
  switch (status) {
    case "ACTIVE":
      return "success";
    case "FAILED":
      return "danger";
    case "SUSPENDED":
      return "warning";
    case "ARCHIVED":
      return "neutral";
    default:
      return "info";
  }
}
