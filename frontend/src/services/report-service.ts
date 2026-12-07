import { apiRequest, apiRequestBlob } from "@/lib/api-client";
import type { AttendanceReport, CollectionsReport } from "@/types/management";

function tenantPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}${path}`;
}

function dateRangeSearch(from: string, to: string): URLSearchParams {
  return new URLSearchParams({ from, to });
}

export function getCollectionsReport(tenantId: string, from: string, to: string): Promise<CollectionsReport> {
  return apiRequest(tenantPath(tenantId, `/reports/collections?${dateRangeSearch(from, to)}`));
}

export function downloadCollectionsReportCsv(tenantId: string, from: string, to: string): Promise<Blob> {
  return apiRequestBlob(tenantPath(tenantId, `/reports/collections.csv?${dateRangeSearch(from, to)}`), { headers: { Accept: "text/csv" } });
}

export function getAttendanceReport(
  tenantId: string,
  options: { from: string; to: string; classId?: string; studentId?: string; page?: number; size?: number },
): Promise<AttendanceReport> {
  const search = dateRangeSearch(options.from, options.to);
  if (options.classId) search.set("classId", options.classId);
  if (options.studentId) search.set("studentId", options.studentId);
  search.set("page", String(options.page ?? 0));
  search.set("size", String(options.size ?? 50));
  return apiRequest(tenantPath(tenantId, `/reports/attendance?${search}`));
}

export function downloadAttendanceReportCsv(
  tenantId: string,
  options: { from: string; to: string; classId?: string; studentId?: string },
): Promise<Blob> {
  const search = dateRangeSearch(options.from, options.to);
  if (options.classId) search.set("classId", options.classId);
  if (options.studentId) search.set("studentId", options.studentId);
  return apiRequestBlob(tenantPath(tenantId, `/reports/attendance.csv?${search}`), { headers: { Accept: "text/csv" } });
}
