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
export const PLATFORM_BILLING_MANAGE = "platform.billing.manage";
export const PLATFORM_SETTINGS_MANAGE = "platform.settings.manage";
export const PLATFORM_BACKUP_MANAGE = "platform.backup.manage";
export const PLATFORM_SUPPORT_MANAGE = "platform.support.manage";
export const PLATFORM_DIAGNOSTICS_MANAGE = "platform.diagnostics.manage";
