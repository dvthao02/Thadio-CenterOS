import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { BillingSettings } from "./billing-settings";

const mocks = vi.hoisted(() => ({
  listSubscriptionPlans: vi.fn(), getPlatformSettings: vi.fn(), updatePlatformSettings: vi.fn(),
}));

vi.mock("@/services/tenant-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("BillingSettings", () => {
  it("gói dùng thử chỉ chọn được gói đang bán và có thu phí; lưu kèm phiên bản", async () => {
    const user = userEvent.setup();
    mocks.listSubscriptionPlans.mockResolvedValue([
      { code: "FREE", name: "Miễn phí", studentLimit: 20, monthlyPrice: "0", version: 0, isActive: true },
      { code: "TEACHER", name: "Giáo viên", studentLimit: 60, monthlyPrice: "99000", version: 3, isActive: true },
      { code: "OLD", name: "Gói cũ", studentLimit: 10, monthlyPrice: "50000", version: 1, isActive: false },
    ]);
    mocks.getPlatformSettings.mockResolvedValue({ trialDays: 30, trialPlanCode: "TEACHER", expiringDays: 14, version: 2 });
    mocks.updatePlatformSettings.mockResolvedValue({ trialDays: 15, trialPlanCode: "TEACHER", expiringDays: 14, version: 3 });
    render(<BillingSettings />);

    const days = await screen.findByLabelText("Số ngày dùng thử (1–90)");
    expect(screen.getByRole("option", { name: "Giáo viên" })).toBeInTheDocument();
    expect(screen.queryByRole("option", { name: "Gói cũ" })).not.toBeInTheDocument();
    expect(screen.queryByRole("option", { name: "Miễn phí" })).not.toBeInTheDocument();
    await user.clear(days);
    await user.type(days, "15");
    await user.click(screen.getByRole("button", { name: "Lưu cài đặt" }));

    await waitFor(() => expect(mocks.updatePlatformSettings).toHaveBeenCalledWith({ trialDays: 15, trialPlanCode: "TEACHER", expiringDays: 14, version: 2 }));
  });
});
