import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { PlanList } from "./plan-list";

const mocks = vi.hoisted(() => ({ listSubscriptionPlans: vi.fn() }));

vi.mock("@/services/tenant-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("PlanList", () => {
  it("hiện giá và giới hạn từ máy chủ, gói không giới hạn ghi rõ", async () => {
    mocks.listSubscriptionPlans.mockResolvedValue([
      { code: "TEACHER", name: "Giáo viên", studentLimit: 60, monthlyPrice: "99000" },
      { code: "ENTERPRISE", name: "Doanh nghiệp", studentLimit: null, monthlyPrice: "1490000" },
    ]);
    render(<PlanList />);

    expect(await screen.findByRole("cell", { name: "99.000 ₫" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "60 học viên" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Không giới hạn" })).toBeInTheDocument();
  });
});
