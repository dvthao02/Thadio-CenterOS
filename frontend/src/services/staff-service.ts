import { apiRequest } from "@/lib/api-client";
import type { IdentityConfirmation, PasswordLink } from "@/types/tenant";
import type { PageResponse } from "@/types/api";
import type { AddStaffMemberInput, StaffMember, StaffRole, Teacher, TeacherInput, TeacherStatus } from "@/types/staff";

function tenantPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}${path}`;
}

export function listStaffMembers(tenantId: string): Promise<StaffMember[]> {
  return apiRequest(tenantPath(tenantId, "/members"));
}

export function addStaffMember(tenantId: string, input: AddStaffMemberInput): Promise<StaffMember> {
  return apiRequest(tenantPath(tenantId, "/members"), { method: "POST", body: input });
}

export function updateStaffMemberRoles(tenantId: string, userId: string, roles: StaffRole[], customRoleIds: string[]): Promise<StaffMember> {
  return apiRequest(tenantPath(tenantId, `/members/${encodeURIComponent(userId)}/roles`), { method: "PUT", body: { roles, customRoleIds } });
}

export function updateStaffMemberTeacher(tenantId: string, userId: string, teacherId: string | null): Promise<StaffMember> {
  return apiRequest(tenantPath(tenantId, `/members/${encodeURIComponent(userId)}/teacher`), { method: "PUT", body: { teacherId } });
}

export function issueMemberPasswordLink(tenantId: string, userId: string, confirmation: IdentityConfirmation): Promise<PasswordLink> {
  return apiRequest(tenantPath(tenantId, `/members/${encodeURIComponent(userId)}/password-link`), { method: "POST", body: confirmation });
}

export function revokeStaffMember(tenantId: string, userId: string): Promise<StaffMember> {
  return apiRequest(tenantPath(tenantId, `/members/${encodeURIComponent(userId)}/revoke`), { method: "POST" });
}

export function listTeacherProfiles(tenantId: string, options: TeacherStatus | "" | { status?: TeacherStatus | ""; page?: number; size?: number } = "ACTIVE"): Promise<PageResponse<Teacher>> {
  const normalized = typeof options === "string" ? { status: options } : options;
  const search = new URLSearchParams({ page: String(normalized.page ?? 0), size: String(normalized.size ?? 100) });
  if (normalized.status) search.set("status", normalized.status);
  return apiRequest(tenantPath(tenantId, `/teachers?${search}`));
}

export function createTeacherProfile(tenantId: string, input: TeacherInput): Promise<Teacher> {
  return apiRequest(tenantPath(tenantId, "/teachers"), { method: "POST", body: input });
}

export function updateTeacherProfile(tenantId: string, teacherId: string, input: TeacherInput & { version: number }): Promise<Teacher> {
  return apiRequest(tenantPath(tenantId, `/teachers/${encodeURIComponent(teacherId)}`), { method: "PATCH", body: input });
}

export function changeTeacherProfileStatus(tenantId: string, teacherId: string, action: "archive" | "restore"): Promise<Teacher> {
  return apiRequest(tenantPath(tenantId, `/teachers/${encodeURIComponent(teacherId)}/${action}`), { method: "POST" });
}
