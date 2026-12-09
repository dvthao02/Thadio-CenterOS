import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type { RegistrationRequest, RegistrationStatus, RegistrationSubmission, RejectReason } from "@/types/registration";
import type { CreateTenantRequest, TenantDetail } from "@/types/tenant";

const BASE = "/api/v1/platform/registration-requests";

/** Công khai: gửi đăng ký dùng thử, không tạo tài khoản. */
export function submitRegistration(request: RegistrationSubmission): Promise<void> {
  return apiRequest("/api/v1/auth/registration-requests", { method: "POST", body: request });
}

export function listRegistrations(status: RegistrationStatus, page = 0, size = 20): Promise<PageResponse<RegistrationRequest>> {
  return apiRequest(`${BASE}?status=${status}&page=${page}&size=${size}`);
}

export function approveRegistration(id: string, request: CreateTenantRequest): Promise<TenantDetail> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}/approve`, { method: "POST", body: request });
}

export function rejectRegistration(id: string, reason: RejectReason): Promise<void> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}/reject`, { method: "POST", body: { reason } });
}
