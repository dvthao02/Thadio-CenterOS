import { apiRequest } from "@/lib/api-client";
import type { FeeReminder, Revenue } from "@/types/billing";

export function getFeeReminder(tenantId: string, months: number): Promise<FeeReminder> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/fee-reminder?months=${months}`);
}

export function getRevenue(months: number): Promise<Revenue> {
  return apiRequest(`/api/v1/platform/revenue?months=${months}`);
}
