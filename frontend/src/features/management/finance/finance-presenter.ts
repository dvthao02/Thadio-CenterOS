import type { FeePolicy, FeePolicyType, InvoiceWarning } from "@/types/management";

export const FEE_POLICY_TYPE_LABELS: Record<FeePolicyType, string> = {
  PER_SESSION: "Theo buổi",
  MONTHLY: "Theo tháng",
  COURSE: "Trọn khóa",
  PACKAGE: "Gói/combo",
};

export const INVOICE_ITEM_TYPE_LABELS = {
  SESSION_FEE: "Phí theo buổi",
  MONTHLY_FEE: "Phí theo tháng",
  COURSE_FEE: "Phí trọn khóa",
  PACKAGE_FEE: "Phí gói/combo",
  ADJUSTMENT: "Điều chỉnh",
} as const;

export function feePolicyTypeDescription(policy: Pick<FeePolicy, "type" | "sessionsCount">): string {
  const label = FEE_POLICY_TYPE_LABELS[policy.type];
  return policy.type === "PACKAGE" && policy.sessionsCount !== null
    ? `${label} · ${policy.sessionsCount} buổi`
    : label;
}

export function invoiceWarningExplanation(warning: InvoiceWarning): string {
  if (warning.code !== "PACKAGE_SESSIONS_EXCEEDED") return warning.message;
  const exceeded = warning.count ? ` ${warning.count} buổi` : " số buổi";
  return `Đã học vượt${exceeded} trong gói. Hệ thống không tự tính thêm tiền; hãy gán gói mới trước khi tiếp tục nếu cần.`;
}

export function invoiceWarningLabel(warning: InvoiceWarning): string {
  return warning.code === "PACKAGE_SESSIONS_EXCEEDED" ? "Vượt số buổi của gói/combo" : warning.code;
}
