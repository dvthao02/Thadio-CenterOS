import { apiRequest } from "@/lib/api-client";
import type { CareNote, Customers, DueCareNotes, TenantUsage } from "@/types/care";

const BASE = "/api/v1/platform";
const tenant = (id: string) => `${BASE}/tenants/${encodeURIComponent(id)}`;

export function getCustomerHealth(): Promise<Customers> {
  return apiRequest(`${BASE}/customer-health`);
}

export function getTenantUsage(tenantId: string): Promise<TenantUsage> {
  return apiRequest(`${tenant(tenantId)}/usage`);
}

export function listCareNotes(tenantId: string): Promise<CareNote[]> {
  return apiRequest(`${tenant(tenantId)}/care-notes`);
}

export function addCareNote(tenantId: string, request: { body: string; followUpOn?: string }): Promise<CareNote> {
  return apiRequest(`${tenant(tenantId)}/care-notes`, { method: "POST", body: request });
}

export function getDueCareNotes(): Promise<DueCareNotes> {
  return apiRequest(`${BASE}/care-notes/due`);
}

export function completeFollowUp(noteId: string): Promise<CareNote> {
  return apiRequest(`${BASE}/care-notes/${encodeURIComponent(noteId)}/done`, { method: "POST" });
}
