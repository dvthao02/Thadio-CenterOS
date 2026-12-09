import { apiRequest } from "@/lib/api-client";
import type { FeeReminder, Renewals, Revenue } from "@/types/billing";

export function getFeeReminder(tenantId: string, months: number): Promise<FeeReminder> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/fee-reminder?months=${months}`);
}

export function getRenewals(months: number): Promise<Renewals> {
  return apiRequest(`/api/v1/platform/renewals?months=${months}`);
}

export function markFeeReminderSent(tenantId: string): Promise<void> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/fee-reminder/sent`, { method: "POST" });
}

export function getRevenue(months: number): Promise<Revenue> {
  return apiRequest(`/api/v1/platform/revenue?months=${months}`);
}
