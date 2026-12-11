import { apiRequest, apiRequestBlob } from "@/lib/api-client";
import type { IdentityConfirmation, PasswordLink } from "@/types/tenant";
import type { PageResponse } from "@/types/api";
import type {
  Guardian,
  GuardianAccount,
  GuardianRelationship,
  RecordStatus,
  Student,
  StudentCard,
  StudentGuardian,
  StudentImportResult,
  StudentInput,
  StudentCheckInCode,
} from "@/types/student";

function tenantPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}${path}`;
}

export function listStudents(tenantId: string, options: { status?: RecordStatus | ""; q?: string; page?: number; size?: number } = {}): Promise<PageResponse<Student>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.status) search.set("status", options.status);
  if (options.q) search.set("q", options.q);
  return apiRequest(tenantPath(tenantId, `/students?${search}`));
}

export function listStudentOverview(
  tenantId: string,
  options: { status?: RecordStatus | ""; q?: string; classId?: string; hasDebt?: boolean; page?: number; size?: number } = {},
): Promise<PageResponse<StudentCard>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.status) search.set("status", options.status);
  if (options.q) search.set("q", options.q);
  if (options.classId) search.set("classId", options.classId);
  if (options.hasDebt) search.set("hasDebt", "true");
  return apiRequest(`/api/v1/tenants/${encodeURIComponent(tenantId)}/students/overview?${search}`);
}
export function getStudent(tenantId: string, studentId: string): Promise<Student> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}`));
}

export function createStudent(tenantId: string, input: StudentInput): Promise<Student> {
  return apiRequest(tenantPath(tenantId, "/students"), { method: "POST", body: input });
}

export function updateStudent(tenantId: string, studentId: string, input: StudentInput & { version: number }): Promise<Student> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}`), { method: "PATCH", body: input });
}

export function changeStudentArchiveStatus(tenantId: string, studentId: string, action: "archive" | "restore", effectiveTo?: string): Promise<Student> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/${action}`), { method: "POST", body: effectiveTo ? { effectiveTo } : undefined });
}

export function listStudentGuardians(tenantId: string, studentId: string): Promise<StudentGuardian[]> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/guardians`));
}

export function listGuardians(tenantId: string, q: string): Promise<PageResponse<Guardian>> {
  const search = new URLSearchParams({ status: "ACTIVE", q, page: "0", size: "20" });
  return apiRequest(tenantPath(tenantId, `/guardians?${search}`));
}

export function getGuardian(tenantId: string, guardianId: string): Promise<Guardian> {
  return apiRequest(tenantPath(tenantId, `/guardians/${encodeURIComponent(guardianId)}`));
}

export function createGuardian(tenantId: string, input: { fullName: string; phone?: string; email?: string }): Promise<Guardian> {
  return apiRequest(tenantPath(tenantId, "/guardians"), { method: "POST", body: input });
}

export function updateGuardian(tenantId: string, guardianId: string, input: { fullName: string; phone?: string; email?: string; version: number }): Promise<Guardian> {
  return apiRequest(tenantPath(tenantId, `/guardians/${encodeURIComponent(guardianId)}`), { method: "PATCH", body: input });
}

export function linkGuardian(tenantId: string, studentId: string, guardianId: string, relationship: GuardianRelationship, isPrimary: boolean): Promise<StudentGuardian> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/guardians/${encodeURIComponent(guardianId)}`), {
    method: "PUT",
    body: { relationship, isPrimary },
  });
}

export function revokeGuardianLink(tenantId: string, studentId: string, guardianId: string): Promise<void> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/guardians/${encodeURIComponent(guardianId)}/revoke`), { method: "POST" });
}

export function getGuardianAccount(tenantId: string, guardianId: string): Promise<GuardianAccount> {
  return apiRequest(tenantPath(tenantId, `/guardians/${encodeURIComponent(guardianId)}/account`));
}

export function grantGuardianAccount(tenantId: string, guardianId: string, input: { identifier: string; displayName?: string; initialPassword?: string }): Promise<GuardianAccount> {
  return apiRequest(tenantPath(tenantId, `/guardians/${encodeURIComponent(guardianId)}/account`), { method: "POST", body: input });
}

export function issueGuardianPasswordLink(tenantId: string, guardianId: string, confirmation: IdentityConfirmation): Promise<PasswordLink> {
  return apiRequest(tenantPath(tenantId, `/guardians/${encodeURIComponent(guardianId)}/account/password-link`), { method: "POST", body: confirmation });
}

export function revokeGuardianAccount(tenantId: string, guardianId: string): Promise<GuardianAccount> {
  return apiRequest(tenantPath(tenantId, `/guardians/${encodeURIComponent(guardianId)}/account/revoke`), { method: "POST" });
}

export function downloadStudentImportTemplate(tenantId: string): Promise<Blob> {
  return apiRequestBlob(tenantPath(tenantId, "/imports/students/template.csv"), { headers: { Accept: "text/csv" } });
}

export function previewStudentImport(tenantId: string, csv: string): Promise<StudentImportResult> {
  return apiRequest(tenantPath(tenantId, "/imports/students/preview"), {
    method: "POST",
    headers: { "Content-Type": "text/csv; charset=UTF-8" },
    body: csv,
    bodyType: "text",
  });
}

export function commitStudentImport(tenantId: string, csv: string, skipInvalid: boolean): Promise<StudentImportResult> {
  return apiRequest(tenantPath(tenantId, `/imports/students?skipInvalid=${skipInvalid}`), {
    method: "POST",
    headers: { "Content-Type": "text/csv; charset=UTF-8" },
    body: csv,
    bodyType: "text",
  });
}

export function getStudentCheckInCode(tenantId: string, studentId: string): Promise<StudentCheckInCode> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/check-in-code`));
}

export function rotateStudentCheckInCode(tenantId: string, studentId: string): Promise<StudentCheckInCode> {
  return apiRequest(tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/check-in-code/rotate`), { method: "POST" });
}

export function studentCheckInQrUrl(tenantId: string, studentId: string): string {
  return tenantPath(tenantId, `/students/${encodeURIComponent(studentId)}/check-in-qr.svg`);
}
