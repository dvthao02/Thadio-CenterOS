import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type { SupportCase, SupportCaseDetail, SupportStatus } from "@/types/support";

const BASE = "/api/v1/platform/support-cases";

export function listSupportCases(options: { status?: SupportStatus | ""; tenantId?: string; page?: number; size?: number } = {}): Promise<PageResponse<SupportCase>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.status) search.set("status", options.status);
  if (options.tenantId) search.set("tenantId", options.tenantId);
  return apiRequest(`${BASE}?${search.toString()}`);
}

export function getSupportCase(id: string): Promise<SupportCaseDetail> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}`);
}

export function createSupportCase(request: { tenantId: string; title: string; note?: string }): Promise<SupportCaseDetail> {
  return apiRequest(BASE, { method: "POST", body: request });
}

export function addSupportNote(id: string, body: string): Promise<SupportCaseDetail> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}/notes`, { method: "POST", body: { body } });
}

export function changeSupportStatus(id: string, status: SupportStatus, version: number): Promise<SupportCaseDetail> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}`, { method: "PATCH", body: { status, version } });
}
