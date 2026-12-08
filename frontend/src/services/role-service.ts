import { apiRequest } from "@/lib/api-client";
import type { CenterRoleTable, PlatformAccessTable, RoleDataScope } from "@/types/role";
import type { IdentityConfirmation, PasswordLink } from "@/types/tenant";

const ACCESS = "/api/v1/platform/access";

export function getPlatformAccessTable(): Promise<PlatformAccessTable> {
  return apiRequest(ACCESS);
}

export function createStaffRole(name: string, confirmation: IdentityConfirmation): Promise<PlatformAccessTable> {
  return apiRequest(`${ACCESS}/roles`, { method: "POST", body: { name, confirmation } });
}

export function saveStaffRoles(roles: { id: string; name: string; permissions: string[]; version: number }[], confirmation: IdentityConfirmation): Promise<PlatformAccessTable> {
  return apiRequest(`${ACCESS}/roles`, { method: "PUT", body: { roles, confirmation } });
}

export function deleteStaffRole(roleId: string, confirmation: IdentityConfirmation): Promise<PlatformAccessTable> {
  return apiRequest(`${ACCESS}/roles/${encodeURIComponent(roleId)}/delete`, { method: "POST", body: { confirmation } });
}

export function addPlatformStaff(request: { identifier: string; displayName?: string; roleIds: string[]; confirmation: IdentityConfirmation }): Promise<{ overview: PlatformAccessTable; passwordLink: PasswordLink | null }> {
  return apiRequest(`${ACCESS}/staff`, { method: "POST", body: request });
}

export function assignPlatformStaff(userId: string, roleIds: string[], confirmation: IdentityConfirmation): Promise<PlatformAccessTable> {
  return apiRequest(`${ACCESS}/staff/${encodeURIComponent(userId)}`, { method: "PUT", body: { roleIds, confirmation } });
}

function centerRoles(tenantId: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}/roles`;
}

export function getCenterRoles(tenantId: string): Promise<CenterRoleTable> {
  return apiRequest(centerRoles(tenantId));
}

export function saveSystemRole(tenantId: string, role: string, permissions: string[], version: number): Promise<CenterRoleTable> {
  return apiRequest(`${centerRoles(tenantId)}/system/${encodeURIComponent(role)}`, { method: "PUT", body: { permissions, version } });
}

export function createCenterRole(tenantId: string, name: string, dataScope: RoleDataScope): Promise<CenterRoleTable> {
  return apiRequest(centerRoles(tenantId), { method: "POST", body: { name, dataScope } });
}

export function saveCenterRole(tenantId: string, roleId: string, name: string, permissions: string[], version: number): Promise<CenterRoleTable> {
  return apiRequest(`${centerRoles(tenantId)}/${encodeURIComponent(roleId)}`, { method: "PUT", body: { name, permissions, version } });
}

export function deleteCenterRole(tenantId: string, roleId: string): Promise<CenterRoleTable> {
  return apiRequest(`${centerRoles(tenantId)}/${encodeURIComponent(roleId)}/delete`, { method: "POST" });
}
