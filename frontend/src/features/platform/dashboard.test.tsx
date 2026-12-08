import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { Dashboard } from "./dashboard";

const mocks = vi.hoisted(() => ({ getPlatformDashboard: vi.fn() }));

vi.mock("@/services/dashboard-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("Dashboard", () => {
  it("mỗi số dẫn tới danh sách đã lọc theo đúng số đó", async () => {
    mocks.getPlatformDashboard.mockResolvedValue({
      tenants: { active: 4, provisioning: 0, failed: 1, suspended: 0, createdLast30Days: 2 },
      subscriptions: { trial: 3, active: 1, expiring: 2, expired: 0, expiringDays: 14 },
      upcoming: [],
    });
    render(<Dashboard />);

    expect(await screen.findByRole("link", { name: /Sắp hết hạn/ })).toHaveAttribute("href", "/platform/subscriptions?state=EXPIRING");
    expect(screen.getByRole("link", { name: /Tạo lỗi/ })).toHaveAttribute("href", "/platform/tenants?status=FAILED");
    expect(screen.queryByRole("link", { name: /Mới trong 30 ngày/ })).not.toBeInTheDocument();
    expect(screen.getByText("Không có thuê bao nào có ngày hết hạn.")).toBeInTheDocument();
  });
});
