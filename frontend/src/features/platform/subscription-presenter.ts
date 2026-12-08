import type { BadgeTone } from "@/components/ui/badge";
import type { SubscriptionState, SubscriptionStatus } from "@/types/tenant";

export const SUBSCRIPTION_STATE_LABELS: Record<SubscriptionState, string> = {
  TRIAL: "Đang dùng thử",
  ACTIVE: "Đang hoạt động",
  EXPIRED: "Đã hết hạn",
  NONE: "Chưa có thuê bao",
};

export const SUBSCRIPTION_STATUS_LABELS: Record<SubscriptionStatus, string> = {
  TRIAL: "Dùng thử",
  ACTIVE: "Đang hoạt động",
  ENDED: "Đã kết thúc",
  CANCELLED: "Đã ngừng",
};

export function subscriptionStateTone(state: SubscriptionState): BadgeTone {
  switch (state) {
    case "ACTIVE":
      return "success";
    case "TRIAL":
      return "info";
    case "EXPIRED":
      return "warning";
    default:
      return "neutral";
  }
}

export function calculateSubscriptionDaysLeft(endsOn: string | null, today: string): number | null {
  if (!endsOn) return null;
  const end = Date.parse(`${endsOn}T00:00:00Z`);
  const start = Date.parse(`${today}T00:00:00Z`);
  if (!Number.isFinite(end) || !Number.isFinite(start)) return null;
  return Math.max(0, Math.floor((end - start) / 86_400_000) + 1);
}

export function studentLimitLabel(limit: number | null): string {
  return limit === null ? "Không giới hạn" : `${limit} học viên`;
}
