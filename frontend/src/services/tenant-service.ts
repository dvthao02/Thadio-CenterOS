import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type {
  ChangeSubscriptionRequest,
  CreateTenantRequest,
  PlatformSettings,
  ReasonCode,
  SubscriptionFilter,
  SubscriptionOverviewItem,
  SubscriptionPlan,
  TenantDetail,
  TenantListItem,
  TenantSort,
  TenantStatus,
  TenantSubscriptionDetail,
  TenantSubscriptionUsage,
  UpdateTenantRequest,
} from "@/types/tenant";

export function listTenants(options: {
  status?: TenantStatus | "";
  q?: string;
  sort?: TenantSort;
  page?: number;
  size?: number;
} = {}): Promise<PageResponse<TenantListItem>> {
  const search = new URLSearchParams({
    page: String(options.page ?? 0),
    size: String(options.size ?? 20),
  });
  if (options.status) search.set("status", options.status);
  if (options.q) search.set("q", options.q);
  if (options.sort) search.set("sort", options.sort);
  return apiRequest(`/api/v1/platform/tenants?${search.toString()}`);
}

export function getTenant(id: string): Promise<TenantDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}`);
}

export function createTenant(request: CreateTenantRequest): Promise<TenantDetail> {
  return apiRequest("/api/v1/platform/tenants", { method: "POST", body: request });
}

export function updateTenant(id: string, request: UpdateTenantRequest): Promise<TenantDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}`, { method: "PATCH", body: request });
}

export function changeTenantStatus(
  id: string,
  action: "suspend" | "reactivate" | "archive",
  reason: ReasonCode,
): Promise<TenantDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}/${action}`, {
    method: "POST",
    body: { reason },
  });
}

export function retryProvision(id: string): Promise<TenantDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}/retry-provision`, {
    method: "POST",
  });
}

export function listSubscriptions(options: { state?: SubscriptionFilter | ""; page?: number; size?: number } = {}): Promise<PageResponse<SubscriptionOverviewItem>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.state) search.set("state", options.state);
  return apiRequest(`/api/v1/platform/subscriptions?${search.toString()}`);
}

export function listSubscriptionPlans(): Promise<SubscriptionPlan[]> {
  return apiRequest("/api/v1/platform/plans");
}

export function updateSubscriptionPlan(code: string, request: { studentLimit: number | null; monthlyPrice: string; version: number }): Promise<SubscriptionPlan> {
  return apiRequest(`/api/v1/platform/plans/${encodeURIComponent(code)}`, { method: "PUT", body: request });
}

export function getPlatformSettings(): Promise<PlatformSettings> {
  return apiRequest("/api/v1/platform/settings");
}

export function updatePlatformSettings(request: PlatformSettings): Promise<PlatformSettings> {
  return apiRequest("/api/v1/platform/settings", { method: "PUT", body: request });
}

export function getTenantSubscription(id: string): Promise<TenantSubscriptionDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}/subscription`);
}

export function changeTenantSubscription(
  id: string,
  request: ChangeSubscriptionRequest,
): Promise<TenantSubscriptionDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}/subscription`, {
    method: "PUT",
    body: request,
  });
}

export function cancelTenantSubscription(id: string): Promise<TenantSubscriptionDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}/subscription/cancel`, {
    method: "POST",
  });
}

export function getTenantSubscriptionUsage(tenantId: string): Promise<TenantSubscriptionUsage> {
  return apiRequest(`/api/v1/tenants/${encodeURIComponent(tenantId)}/subscription`);
}

/** Token chỉ được trả đúng một lần. */
export function issuePasswordLink(userId: string): Promise<{ token: string; expiresAt: string }> {
  return apiRequest(`/api/v1/platform/users/${userId}/password-link`, { method: "POST" });
}
