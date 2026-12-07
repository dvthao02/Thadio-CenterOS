import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type {
  CreateTenantRequest,
  ReasonCode,
  TenantDetail,
  TenantStatus,
  TenantSummary,
} from "@/types/tenant";

export function listTenants(options: {
  status?: TenantStatus | "";
  page?: number;
  size?: number;
} = {}): Promise<PageResponse<TenantSummary>> {
  const search = new URLSearchParams({
    page: String(options.page ?? 0),
    size: String(options.size ?? 20),
  });
  if (options.status) search.set("status", options.status);
  return apiRequest(`/api/v1/platform/tenants?${search.toString()}`);
}

export function getTenant(id: string): Promise<TenantDetail> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(id)}`);
}

export function createTenant(request: CreateTenantRequest): Promise<TenantDetail> {
  return apiRequest("/api/v1/platform/tenants", { method: "POST", body: request });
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
