export interface UserProfile {
  id: string;
  displayName: string;
  email: string | null;
  phone: string | null;
  /** Hợp đồng mong muốn; backend hiện chưa trả các trường platform này. */
  platformRoles?: string[];
  platformPermissions?: string[];
}

export interface Membership {
  tenantId: string;
  slug: string;
  roles: string[];
  permissions: string[];
}

export interface LoginRequest {
  identifier: string;
  password: string;
}

export const PLATFORM_TENANT_READ = "platform.tenant.read";
export const PLATFORM_TENANT_MANAGE = "platform.tenant.manage";

export function hasPlatformPermission(user: UserProfile, permission: string): boolean {
  return user.platformPermissions?.includes(permission) ?? false;
}
