export interface UserProfile {
  id: string;
  displayName: string;
  email: string | null;
  phone: string | null;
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
  mfaCode?: string;
}

export interface MfaStatus {
  enabled: boolean;
  recoveryCodesLeft: number;
}

export interface MfaEnrollment {
  secret: string;
  otpauthUri: string;
  qrSvg: string;
}

export interface MfaConfirmation {
  recoveryCodes: string[];
}

export const PLATFORM_TENANT_READ = "platform.tenant.read";
export const PLATFORM_TENANT_MANAGE = "platform.tenant.manage";
export const PLATFORM_USER_MANAGE = "platform.user.manage";
export const PLATFORM_AUDIT_READ = "platform.audit.read";
