import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { BillingSettings } from "./billing-settings";

const mocks = vi.hoisted(() => ({
  listSubscriptionPlans: vi.fn(), getPlatformSettings: vi.fn(), updatePlatformSettings: vi.fn(), updateSubscriptionPlan: vi.fn(),
}));

vi.mock("@/services/tenant-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("BillingSettings", () => {
  it("chỉ lưu hạn mức sau khi xác nhận, gửi kèm phiên bản; để trống là không giới hạn", async () => {
    const user = userEvent.setup();
    mocks.listSubscriptionPlans.mockResolvedValue([
      { code: "FREE", name: "Miễn phí", studentLimit: 20, monthlyPrice: "0", version: 0 },
      { code: "TEACHER", name: "Giáo viên", studentLimit: 60, monthlyPrice: "99000", version: 3 },
    ]);
    mocks.getPlatformSettings.mockResolvedValue({ trialDays: 30, trialPlanCode: "TEACHER", expiringDays: 14, version: 0 });
    mocks.updateSubscriptionPlan.mockResolvedValue({ code: "TEACHER", name: "Giáo viên", studentLimit: null, monthlyPrice: "99000", version: 4 });
    const confirm = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValue(true);
    render(<BillingSettings />);

    const form = await screen.findByRole("form", { name: "Gói Giáo viên" });
    expect(within(screen.getByRole("form", { name: "Gói Miễn phí" })).getByLabelText("Giá mỗi tháng (đồng)")).toBeDisabled();
    await user.clear(within(form).getByLabelText("Hạn mức học viên"));
    await user.click(within(form).getByRole("button", { name: "Lưu gói" }));
    expect(mocks.updateSubscriptionPlan).not.toHaveBeenCalled();
    await user.click(within(form).getByRole("button", { name: "Lưu gói" }));

    await waitFor(() => expect(mocks.updateSubscriptionPlan).toHaveBeenCalledWith("TEACHER", { studentLimit: null, monthlyPrice: "99000", version: 3 }));
    confirm.mockRestore();
  });
});
