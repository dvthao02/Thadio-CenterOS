import type { TenantStatus } from "./tenant";

export type AccountStatus = "ACTIVE" | "DISABLED";

export interface AccountSummary {
  id: string;
  displayName: string;
  email: string | null;
  phone: string | null;
  status: AccountStatus;
  createdAt: string;
  lastSignInAt: string | null;
  hasMfa: boolean;
  /** Có quyền vào Admin Portal (toàn quyền hoặc vai tự thêm). */
  hasPlatformRole: boolean;
  isFullAdmin: boolean;
}

export interface AccountListItem extends AccountSummary {
  tenantCount: number;
}

export interface AccountMembership {
  tenantId: string;
  tenantName: string;
  slug: string;
  status: TenantStatus | string;
  roles: string[];
}

export interface AccountDetail extends AccountSummary {
  isCurrentUser: boolean;
  activeSessionCount: number;
  memberships: AccountMembership[];
}

export type AccountAction = "disable" | "enable" | "revoke-sessions" | "mfa/reset";
