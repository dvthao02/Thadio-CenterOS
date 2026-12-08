import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type { AuditEntry, AuditQuery } from "@/types/audit";

export function listAuditEvents({ page = 0, size = 20, ...filters }: AuditQuery = {}): Promise<PageResponse<AuditEntry>> {
  const search = new URLSearchParams({ page: String(page), size: String(size) });
  for (const [name, value] of Object.entries(filters)) {
    if (value) search.set(name, value);
  }
  return apiRequest(`/api/v1/platform/audit-events?${search.toString()}`);
}
