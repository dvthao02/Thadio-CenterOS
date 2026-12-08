import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { SubscriptionList } from "./subscription-list";

const mocks = vi.hoisted(() => ({ listSubscriptions: vi.fn(), getPlatformSettings: vi.fn(async () => ({ expiringDays: 14 })) }));

vi.mock("@/services/tenant-service", () => mocks);
vi.mock("@/services/dashboard-service", () => ({ getPlatformDashboard: async () => ({ subscriptions: { trial: 3, active: 1, expiring: 2, expired: 1, expiringDays: 14 } }) }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("SubscriptionList", () => {
  it("lọc sắp hết hạn, hiện số ngày còn lại và số để gọi", async () => {
    const user = userEvent.setup();
    mocks.listSubscriptions.mockResolvedValue({
      items: [{ tenantId: "t-1", tenantName: "Lớp mẫu", slug: "lop-mau", tenantStatus: "ACTIVE", planName: "Giáo viên", state: "TRIAL", endsOn: "2030-01-10", daysLeft: 5, contactName: "Cô Mai", contactPhone: "0905 111 222" }],
      page: 0, size: 20, totalItems: 1,
    });
    render(<SubscriptionList />);
    await screen.findByRole("tab", { name: "Sắp hết hạn (≤ 14 ngày) · 2" });

    await user.click(screen.getByRole("tab", { name: "Sắp hết hạn (≤ 14 ngày) · 2" }));

    await waitFor(() => expect(mocks.listSubscriptions).toHaveBeenLastCalledWith({ state: "EXPIRING", page: 0, size: 20 }));
    expect(await screen.findByText("còn 5 ngày")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Lớp mẫu" })).toHaveAttribute("href", "/platform/tenants/t-1");
    expect(screen.getByRole("link", { name: "0905 111 222" })).toHaveAttribute("href", "tel:0905111222");
  });
});
