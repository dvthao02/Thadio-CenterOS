import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { CustomerHealth } from "./customer-health";

const mocks = vi.hoisted(() => ({ getCustomerHealth: vi.fn() }));

vi.mock("@/services/care-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const base = { createdAt: "2026-01-02T00:00:00Z", contactName: null, contactPhone: null, lastStaffSignInAt: null };

describe("CustomerHealth", () => {
  it("mặc định chỉ hiện trung tâm cần chú ý, kèm việc nên làm và số để gọi", async () => {
    const user = userEvent.setup();
    mocks.getCustomerHealth.mockResolvedValue({
      isTruncated: false,
      items: [
        { ...base, tenantId: "t-1", name: "Lớp kẹt", contactName: "Cô Mai", contactPhone: "0905 111 222", activeStudents: 3, activeClasses: 0, completedSessions: 0, issuedInvoices: 0, stage: "NO_DATA" },
        { ...base, tenantId: "t-2", name: "Lớp ổn", activeStudents: 12, activeClasses: 2, completedSessions: 8, issuedInvoices: 12, stage: "HEALTHY" },
      ],
    });
    render(<CustomerHealth />);

    expect(await screen.findByRole("link", { name: "Lớp kẹt" })).toHaveAttribute("href", "/platform/tenants/t-1?tab=care");
    expect(screen.getByText("Hỗ trợ tạo lớp và nhập danh sách")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "0905 111 222" })).toHaveAttribute("href", "tel:0905111222");
    expect(screen.queryByRole("link", { name: "Lớp ổn" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("tab", { name: "Đang dùng tốt · 1" }));
    expect(screen.getByRole("link", { name: "Lớp ổn" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Lớp kẹt" })).not.toBeInTheDocument();
  });
});
