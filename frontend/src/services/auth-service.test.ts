import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";
import type { Membership, UserProfile } from "@/types/auth";

import { confirmMfa, disableMfa, enrollMfa, getMfaStatus, login, resolveLandingPath } from "./auth-service";

const apiRequest = vi.hoisted(() => vi.fn());
vi.mock("@/lib/api-client", () => ({ apiRequest }));

const user: UserProfile = { id: "u1", displayName: "Người dùng mẫu", email: "demo@example.test", phone: null };
const staff: Membership = { tenantId: "t1", slug: "lop-mau", roles: ["OWNER"], permissions: [] };
const guardian: Membership = { tenantId: "t1", slug: "lop-mau", roles: ["GUARDIAN"], permissions: ["parent.read"] };

describe("resolveLandingPath", () => {
  beforeEach(() => {
    apiRequest.mockReset();
    apiRequest.mockResolvedValue({ permissions: [] });
  });

  it("host trung tính: platform > nhân viên > phụ huynh", async () => {
    apiRequest.mockResolvedValue({ permissions: ["platform.tenant.read"] });
    expect(await resolveLandingPath(user, [staff])).toBe("/platform");
    apiRequest.mockResolvedValue({ permissions: [] });
    expect(await resolveLandingPath(user, [staff])).toBe("/select-organization");
    expect(await resolveLandingPath(user, [guardian])).toBe("/learning");
  });

  it("phụ huynh chỉ có role GUARDIAN không bị đẩy vào cổng quản lý", async () => {
    await expect(resolveLandingPath(user, [guardian], "management")).rejects.toMatchObject({ code: "PORTAL_ACCESS_DENIED" });
    expect(await resolveLandingPath(user, [guardian], "learning")).toBe("/learning");
  });

  it("mỗi cổng chỉ nhận đúng loại tài khoản, không chuyển sang cổng khác", async () => {
    expect(await resolveLandingPath(user, [staff], "management")).toBe("/select-organization");
    await expect(resolveLandingPath(user, [staff], "learning")).rejects.toBeInstanceOf(ApiError);
    await expect(resolveLandingPath(user, [staff], "platform")).rejects.toMatchObject({ status: 403 });
    apiRequest.mockResolvedValue({ permissions: ["platform.tenant.read"] });
    expect(await resolveLandingPath(user, [], "platform")).toBe("/platform");
  });

  it("tài khoản không có quyền gì bị từ chối", async () => {
    await expect(resolveLandingPath(user, [])).rejects.toMatchObject({ code: "PORTAL_ACCESS_DENIED" });
  });
});

describe("dịch vụ MFA", () => {
  beforeEach(() => apiRequest.mockReset());

  it("gửi mfaCode tùy chọn khi đăng nhập", async () => {
    apiRequest.mockResolvedValue({ id: "u1" });
    await login({ identifier: "demo@example.test", password: "secret", mfaCode: "123456" });
    expect(apiRequest).toHaveBeenCalledWith("/api/v1/auth/login", {
      method: "POST",
      body: { identifier: "demo@example.test", password: "secret", mfaCode: "123456" },
    });
  });

  it("gọi đúng bốn hợp đồng quản lý MFA", async () => {
    apiRequest.mockResolvedValue({});
    await getMfaStatus();
    await enrollMfa();
    await confirmMfa("123456");
    await disableMfa("mat-khau", "ABCDE-FGHIJ");

    expect(apiRequest).toHaveBeenNthCalledWith(1, "/api/v1/auth/mfa");
    expect(apiRequest).toHaveBeenNthCalledWith(2, "/api/v1/auth/mfa/enroll", { method: "POST", body: {} });
    expect(apiRequest).toHaveBeenNthCalledWith(3, "/api/v1/auth/mfa/confirm", { method: "POST", body: { code: "123456" } });
    expect(apiRequest).toHaveBeenNthCalledWith(4, "/api/v1/auth/mfa/disable", { method: "POST", body: { password: "mat-khau", code: "ABCDE-FGHIJ" } });
  });
});
