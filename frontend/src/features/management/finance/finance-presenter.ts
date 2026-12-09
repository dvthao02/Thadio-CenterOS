import type { BadgeTone } from "@/components/ui/badge";
import type { FeePolicy, FeePolicyType, InvoiceStatus, InvoiceWarning, PaymentStatus } from "@/types/management";

export const INVOICE_STATUS_LABELS: Record<InvoiceStatus, string> = { DRAFT: "Nháp", ISSUED: "Đã phát hành", VOID: "Đã hủy" };
export const INVOICE_STATUS_TONES: Record<InvoiceStatus, BadgeTone> = { DRAFT: "neutral", ISSUED: "info", VOID: "danger" };
export const PAYMENT_STATUS_LABELS: Record<PaymentStatus, string> = { UNPAID: "Chưa thu", PARTIAL: "Thu một phần", PAID: "Đã thu đủ" };
export const PAYMENT_STATUS_TONES: Record<PaymentStatus, BadgeTone> = { UNPAID: "danger", PARTIAL: "warning", PAID: "success" };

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

/** "2026-11" thành "11/2026". */
export function monthLabel(period: string): string {
  const [year, month] = period.split("-");
  return `${month}/${year}`;
}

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
