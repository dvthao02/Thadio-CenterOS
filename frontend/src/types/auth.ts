export interface UserProfile {
  id: string;
  displayName: string;
  email: string | null;
  phone: string | null;
}

export interface Membership {
  tenantId: string;
  slug: string;
  /** Tên hiển thị của trung tâm; slug chỉ dùng cho địa chỉ/định danh kỹ thuật. */
  tenantName?: string;
  roles: string[];
  /** Tên các vai trung tâm tự thêm. */
  customRoles?: string[];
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
export const PLATFORM_SUBSCRIPTION_MANAGE = "platform.subscription.manage";
export const PLATFORM_OWNER_MANAGE = "platform.owner.manage";
export const PLATFORM_BILLING_READ = "platform.billing.read";
export const PLATFORM_BILLING_RECORD = "platform.billing.record";
export const PLATFORM_BILLING_VOID = "platform.billing.void";
export const PLATFORM_SETTINGS_MANAGE = "platform.settings.manage";
export const PLATFORM_USER_READ = "platform.user.read";
export const PLATFORM_USER_MANAGE = "platform.user.manage";
export const PLATFORM_USER_RECOVER = "platform.user.recover";
export const PLATFORM_SUPPORT_READ = "platform.support.read";
export const PLATFORM_SUPPORT_MANAGE = "platform.support.manage";
export const PLATFORM_ANNOUNCEMENT_MANAGE = "platform.announcement.manage";
export const PLATFORM_SYSTEM_READ = "platform.system.read";
export const PLATFORM_AUDIT_READ = "platform.audit.read";
export const PLATFORM_DIAGNOSTICS_READ = "platform.diagnostics.read";
export const PLATFORM_DIAGNOSTICS_MANAGE = "platform.diagnostics.manage";
export const PLATFORM_BACKUP_READ = "platform.backup.read";
export const PLATFORM_BACKUP_MANAGE = "platform.backup.manage";
export const PLATFORM_ACCESS_MANAGE = "platform.access.manage";
