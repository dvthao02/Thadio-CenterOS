import { apiRequest } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type { ProvisionJobItem, SchemaOverview, SystemHealth } from "@/types/system";

export function getSystemHealth(): Promise<SystemHealth> {
  return apiRequest("/api/v1/platform/system/health");
}

export function listProvisionJobs(page = 0, size = 20): Promise<PageResponse<ProvisionJobItem>> {
  return apiRequest(`/api/v1/platform/system/jobs?page=${page}&size=${size}`);
}

export function getSchemaOverview(page = 0, size = 20): Promise<SchemaOverview> {
  return apiRequest(`/api/v1/platform/system/databases?page=${page}&size=${size}`);
}
