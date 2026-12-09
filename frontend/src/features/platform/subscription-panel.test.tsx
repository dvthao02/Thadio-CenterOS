import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { SubscriptionPanel } from "./subscription-panel";

const detail = {
  tenantId: "tenant-1",
  subscription: null,
  effective: { planCode: "FREE", planName: "Miễn phí", state: "NONE", endsOn: null, studentLimit: 20 },
  history: [],
} as const;
const plans = [{ code: "CENTER", name: "Trung tâm", studentLimit: 300, monthlyPrice: "499000", isActive: true }];

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  listPlans: vi.fn(),
  change: vi.fn(),
  cancel: vi.fn(),
}));
vi.mock("@/services/tenant-service", () => ({
  getTenantSubscription: mocks.get,
  listSubscriptionPlans: mocks.listPlans,
  changeTenantSubscription: mocks.change,
  cancelTenantSubscription: mocks.cancel,
}));

describe("SubscriptionPanel", () => {
  beforeEach(() => {
    mocks.get.mockReset().mockResolvedValue(detail);
    mocks.listPlans.mockReset().mockResolvedValue(plans);
    mocks.change.mockReset().mockResolvedValue({ ...detail, effective: { ...detail.effective, planCode: "CENTER", planName: "Trung tâm", state: "ACTIVE", studentLimit: 300 } });
    mocks.cancel.mockReset();
  });

  it("hiển thị giá chuỗi và xác nhận trước khi kích hoạt gói", async () => {
    const user = userEvent.setup();
    render(<SubscriptionPanel tenantId="tenant-1" canManage />);
    expect(await screen.findByText("Miễn phí")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Kích hoạt/đổi gói" }));
    expect(screen.getByText(/499\.000 ₫\/tháng/)).toBeInTheDocument();
    await user.selectOptions(screen.getByLabelText("Gói dịch vụ"), "CENTER");
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Kích hoạt/đổi gói" }));
    expect(screen.getAllByRole("dialog")[1]).toHaveTextContent("ảnh hưởng hạn mức tạo học viên");
    expect(mocks.change).not.toHaveBeenCalled();
    await user.click(screen.getByRole("button", { name: "Xác nhận đổi gói" }));
    expect(mocks.change).toHaveBeenCalledWith("tenant-1", {
      planCode: "CENTER",
      status: "ACTIVE",
      endsOn: undefined,
      note: undefined,
    });
  });
});
