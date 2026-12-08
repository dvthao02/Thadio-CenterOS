import { apiRequest } from "@/lib/api-client";
import type { AccountAction, AccountDetail, AccountListItem, AccountStatus } from "@/types/account";
import type { PageResponse } from "@/types/api";
import type { IdentityConfirmation, PasswordLink, ReasonCode } from "@/types/tenant";

export function listAccounts(options: { status?: AccountStatus | ""; q?: string; page?: number; size?: number } = {}): Promise<PageResponse<AccountListItem>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.status) search.set("status", options.status);
  if (options.q) search.set("q", options.q);
  return apiRequest(`/api/v1/platform/users?${search.toString()}`);
}

export function getAccount(id: string): Promise<AccountDetail> {
  return apiRequest(`/api/v1/platform/users/${encodeURIComponent(id)}`);
}

export interface CreatedAccount {
  account: AccountDetail;
  passwordLink: PasswordLink | null;
}

export function createAccount(request: { identifier: string; displayName: string }): Promise<CreatedAccount> {
  return apiRequest("/api/v1/platform/users", { method: "POST", body: request });
}

export function addPlatformAdmin(request: { identifier: string; displayName?: string; confirmation: IdentityConfirmation }): Promise<CreatedAccount> {
  return apiRequest("/api/v1/platform/admins", { method: "POST", body: request });
}

export function removePlatformAdmin(userId: string, confirmation: IdentityConfirmation): Promise<AccountDetail> {
  return apiRequest(`/api/v1/platform/admins/${encodeURIComponent(userId)}/remove`, { method: "POST", body: { confirmation } });
}

export function runAccountAction(id: string, action: AccountAction, reason: ReasonCode): Promise<AccountDetail> {
  return apiRequest(`/api/v1/platform/users/${encodeURIComponent(id)}/${action}`, { method: "POST", body: { reason } });
}
