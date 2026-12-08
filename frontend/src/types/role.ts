import type { PermissionItem } from "@/components/permission-matrix";

export interface StaffRoleDefinition {
  id: string;
  name: string;
  permissions: string[];
  version: number;
  memberCount: number;
}

export interface PlatformStaff {
  userId: string;
  displayName: string;
  email: string | null;
  phone: string | null;
  status: "ACTIVE" | "DISABLED";
  isFullAdmin: boolean;
  roleIds: string[];
}

export interface PlatformAccessTable {
  items: PermissionItem[];
  basePermission: string;
  roles: StaffRoleDefinition[];
  staff: PlatformStaff[];
}

export type RoleDataScope = "ORGANIZATION" | "ASSIGNED_CLASSES";

export interface CenterRole {
  /** Mã vai có sẵn hoặc id vai tự thêm. */
  key: string;
  name: string | null;
  isSystem: boolean;
  isLocked: boolean;
  dataScope: RoleDataScope;
  permissions: string[];
  defaultPermissions: string[];
  version: number;
  memberCount: number;
}

export interface CenterRoleTable {
  roles: CenterRole[];
  organizationItems: PermissionItem[];
  assignedClassItems: PermissionItem[];
}
