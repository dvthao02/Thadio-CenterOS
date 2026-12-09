import { apiRequest, apiRequestBlob } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type {
  ChangeSubscriptionRequest,
  CreateTenantRequest,
  IdentityConfirmation,
  PasswordLink,
  PlatformSettings,
  ReasonCode,
  SubscriptionFilter,
  SubscriptionOverviewItem,
  SubscriptionPlan,
  TenantDetail,
  TenantListItem,
  TenantMember,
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

export function downloadCentersCsv(state?: string): Promise<Blob> {
  const search = state ? `?state=${encodeURIComponent(state)}` : "";
  return apiRequestBlob(`/api/v1/platform/subscriptions.csv${search}`, { headers: { Accept: "text/csv" } });
}

export function listSubscriptionPlans(): Promise<SubscriptionPlan[]> {
  return apiRequest("/api/v1/platform/plans");
}

export function createSubscriptionPlan(request: { code: string; name: string; studentLimit: number | null; monthlyPrice: string }): Promise<SubscriptionPlan> {
  return apiRequest("/api/v1/platform/plans", { method: "POST", body: request });
}

/** Bỏ `name`, `isActive` là giữ nguyên. */
export function updateSubscriptionPlan(code: string, request: { studentLimit: number | null; monthlyPrice: string; version: number; name?: string; isActive?: boolean }): Promise<SubscriptionPlan> {
  return apiRequest(`/api/v1/platform/plans/${encodeURIComponent(code)}`, { method: "PUT", body: request });
}

export function getPlatformSettings(): Promise<PlatformSettings> {
  return apiRequest("/api/v1/platform/settings");
}

export function updateBankAccount(request: { bankBin: string; bankName: string | null; accountNumber: string; accountName: string; version: number }): Promise<PlatformSettings> {
  return apiRequest("/api/v1/platform/settings/bank-account", { method: "PUT", body: request });
}

export function addTenantOwner(tenantId: string, request: { identifier: string; displayName?: string; useExistingAccount?: boolean; confirmation: IdentityConfirmation }): Promise<{ tenant: TenantDetail; passwordLink: PasswordLink | null }> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/owners`, { method: "POST", body: request });
}

export function removeTenantOwner(tenantId: string, userId: string, confirmation: IdentityConfirmation): Promise<TenantDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/owners/${encodeURIComponent(userId)}/remove`, { method: "POST", body: { confirmation } });
}

export function listTenantMembers(tenantId: string, options: { guardians: boolean; q?: string; page?: number }): Promise<PageResponse<TenantMember>> {
  const search = new URLSearchParams({ guardians: String(options.guardians), page: String(options.page ?? 0), size: "20" });
  if (options.q) search.set("q", options.q);
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/members?${search}`);
}

export function addTenantMember(tenantId: string, request: { identifier: string; displayName?: string; useExistingAccount?: boolean; roles: string[]; confirmation: IdentityConfirmation }): Promise<{ passwordLink: PasswordLink | null }> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/members`, { method: "POST", body: request });
}

export function removeTenantMember(tenantId: string, userId: string, confirmation: IdentityConfirmation): Promise<void> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/members/${encodeURIComponent(userId)}/remove`, { method: "POST", body: { confirmation } });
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
