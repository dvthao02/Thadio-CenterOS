import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type { ErrorEventDetail, ErrorItem, ErrorSource, ErrorStatus } from "@/types/diagnostics";

const BASE = "/api/v1/platform/errors";

export function listErrors(options: { status?: ErrorStatus | ""; source?: ErrorSource | ""; query?: string; page?: number; size?: number } = {}): Promise<PageResponse<ErrorItem>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.status) search.set("status", options.status);
  if (options.source) search.set("source", options.source);
  if (options.query) search.set("q", options.query);
  return apiRequest(`${BASE}?${search.toString()}`);
}

export function getErrorDetail(id: string): Promise<ErrorEventDetail> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}`);
}

export function changeErrorStatus(id: string, status: ErrorStatus): Promise<ErrorEventDetail> {
  return apiRequest(`${BASE}/${encodeURIComponent(id)}/status`, { method: "POST", body: { status } });
}
