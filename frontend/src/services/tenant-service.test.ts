import { beforeEach, describe, expect, it, vi } from "vitest";

import {
  cancelTenantSubscription,
  changeTenantSubscription,
  getTenantSubscription,
  getTenantSubscriptionUsage,
  listSubscriptionPlans,
} from "./tenant-service";

const mocks = vi.hoisted(() => ({ apiRequest: vi.fn() }));
vi.mock("@/lib/api-client", () => ({ apiRequest: mocks.apiRequest }));

describe("tenant-service subscription", () => {
  beforeEach(() => mocks.apiRequest.mockReset().mockResolvedValue({}));

  it("gọi đúng các API đọc gói và thuê bao platform", async () => {
    await listSubscriptionPlans();
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/platform/plans");
    await getTenantSubscription("tenant/fake");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/platform/tenants/tenant%2Ffake/subscription");
  });

  it("giữ giá tiền ngoài payload và gửi đúng lệnh đổi/ngừng thuê bao", async () => {
    await changeTenantSubscription("tenant-1", { planCode: "CENTER", status: "ACTIVE", note: "Đã thu thủ công" });
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/platform/tenants/tenant-1/subscription", {
      method: "PUT",
      body: { planCode: "CENTER", status: "ACTIVE", note: "Đã thu thủ công" },
    });
    await cancelTenantSubscription("tenant-1");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/platform/tenants/tenant-1/subscription/cancel", { method: "POST" });
  });

  it("gọi API gói của tổ chức đang chọn", async () => {
    await getTenantSubscriptionUsage("tenant/1");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant%2F1/subscription");
  });
});
