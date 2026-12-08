import { apiRequest } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { PORTAL_HOME, type Portal } from "@/lib/portal";
import type { LoginRequest, Membership, MfaConfirmation, MfaEnrollment, MfaStatus, UserProfile } from "@/types/auth";
import { PLATFORM_TENANT_READ } from "@/types/auth";

export function login(request: LoginRequest): Promise<UserProfile> {
  return apiRequest<UserProfile>("/api/v1/auth/login", { method: "POST", body: request });
}

export function logout(): Promise<void> {
  return apiRequest<void>("/api/v1/auth/logout", { method: "POST" });
}

export function getMe(): Promise<UserProfile> {
  return apiRequest<UserProfile>("/api/v1/auth/me");
}

export function listMemberships(): Promise<Membership[]> {
  return apiRequest<Membership[]>("/api/v1/auth/memberships");
}

export async function getPlatformPermissions(): Promise<string[]> {
  const access = await apiRequest<{ permissions: string[] }>("/api/v1/auth/platform-access");
  return access.permissions;
}

export function redeemPasswordLink(token: string, newPassword: string): Promise<void> {
  return apiRequest<void>("/api/v1/auth/password-link", { method: "POST", body: { token, newPassword } });
}

export function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  return apiRequest<void>("/api/v1/auth/change-password", {
    method: "POST",
    body: { currentPassword, newPassword },
  });
}

export function getMfaStatus(): Promise<MfaStatus> {
  return apiRequest<MfaStatus>("/api/v1/auth/mfa");
}

export function enrollMfa(): Promise<MfaEnrollment> {
  return apiRequest<MfaEnrollment>("/api/v1/auth/mfa/enroll", { method: "POST", body: {} });
}

export function confirmMfa(code: string): Promise<MfaConfirmation> {
  return apiRequest<MfaConfirmation>("/api/v1/auth/mfa/confirm", { method: "POST", body: { code } });
}

export function disableMfa(password: string, code: string): Promise<void> {
  return apiRequest<void>("/api/v1/auth/mfa/disable", { method: "POST", body: { password, code } });
}

/** Vai trò nhân viên = bất kỳ role nào ngoài GUARDIAN; người giám hộ chỉ vào Learning Portal. */
export function isStaffMembership(membership: Membership): boolean {
  return (membership.customRoles?.length ?? 0) > 0 || membership.roles.some((role) => role !== "GUARDIAN");
}

function isGuardian(membership: Membership): boolean {
  return membership.roles.includes("GUARDIAN");
}

/**
 * Chọn trang đích sau đăng nhập. Khi đang ở tên miền của một cổng (admin./app./parent.) tài khoản phải có quyền vào đúng cổng đó,
 * nếu không thì từ chối thay vì đẩy sang cổng khác. Host trung tính (localhost) chọn theo thứ tự platform, nhân viên, phụ huynh.
 * Chỉ là quyết định UX; backend vẫn kiểm quyền thật cho mọi endpoint.
 */
export async function resolveLandingPath(memberships: Membership[], portal: Portal | null = null): Promise<string> {
  const wants = (target: Portal) => portal === null || portal === target;

  if (wants("platform") && (await getPlatformPermissions()).includes(PLATFORM_TENANT_READ)) return PORTAL_HOME.platform;
  if (wants("management") && memberships.some(isStaffMembership)) return "/select-organization";
  if (wants("learning") && memberships.some(isGuardian)) return PORTAL_HOME.learning;
  throw new ApiError({ message: "Tài khoản không có quyền vào cổng này", status: 403, code: "PORTAL_ACCESS_DENIED" });
}
