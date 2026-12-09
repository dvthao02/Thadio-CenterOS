import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { Dashboard } from "./dashboard";

const mocks = vi.hoisted(() => ({
  getPlatformDashboard: vi.fn(), getSystemHealth: vi.fn(), listSubscriptions: vi.fn(), getDueCareNotes: vi.fn(), completeFollowUp: vi.fn(),
  getRevenue: vi.fn(async () => ({ totalAmount: "1500000", payments: 2, months: [{ month: "2030-01", amount: "1500000", payments: 2 }], plans: [] })),
}));
vi.mock("@/services/billing-service", () => ({ getRevenue: mocks.getRevenue }));

vi.mock("@/services/registration-service", () => ({ listRegistrations: async () => ({ items: [], page: 0, size: 1, totalItems: 0 }) }));
vi.mock("@/services/dashboard-service", () => ({ getPlatformDashboard: mocks.getPlatformDashboard }));
vi.mock("@/services/system-service", () => ({ getSystemHealth: mocks.getSystemHealth }));
vi.mock("@/services/tenant-service", () => ({ listSubscriptions: mocks.listSubscriptions }));
vi.mock("@/services/care-service", () => ({ getDueCareNotes: mocks.getDueCareNotes, completeFollowUp: mocks.completeFollowUp }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const dashboard = {
  tenants: { active: 4, provisioning: 0, failed: 1, suspended: 0, createdLast30Days: 2 },
  subscriptions: { trial: 3, active: 1, expiring: 2, expired: 1, expiringDays: 14 },
  upcoming: [],
};
const health = { worker: { isAlive: true }, jobs: { failed: 0 }, openErrors: 0, lastBackupAt: new Date().toISOString() };

describe("Dashboard", () => {
  it("mỗi số dẫn tới danh sách đã lọc theo đúng số đó, không có việc gì thì không cảnh báo", async () => {
    mocks.getPlatformDashboard.mockResolvedValue(dashboard);
    mocks.getSystemHealth.mockResolvedValue(health);
    mocks.listSubscriptions.mockResolvedValue({ items: [], page: 0, size: 10, totalItems: 0 });
    mocks.getDueCareNotes.mockResolvedValue({ items: [], total: 0 });
    render(<Dashboard />);

    expect(await screen.findByRole("link", { name: /Sắp hết hạn/ })).toHaveAttribute("href", "/platform/subscriptions?state=EXPIRING");
    expect(screen.getByRole("link", { name: /Tạo lỗi/ })).toHaveAttribute("href", "/platform/tenants?status=FAILED");
    expect(screen.queryByRole("link", { name: /Mới trong 30 ngày/ })).not.toBeInTheDocument();
    expect(screen.getByText("Không có thuê bao nào có ngày hết hạn.")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Đã thu tháng này/ })).toHaveAttribute("href", "/platform/revenue");
    expect(screen.queryByText("Cần chú ý")).not.toBeInTheDocument();
  });

  it("nêu việc cần xử lý và trung tâm đã hết hạn", async () => {
    mocks.getPlatformDashboard.mockResolvedValue(dashboard);
    mocks.getSystemHealth.mockResolvedValue({ worker: { isAlive: false }, jobs: { failed: 1 }, openErrors: 3, lastBackupAt: null });
    mocks.listSubscriptions.mockResolvedValue({
      items: [{ tenantId: "t-1", tenantName: "Lớp hết hạn", planCode: "TEACHER", planName: "Giáo viên", state: "EXPIRED", endsOn: "2030-01-01", daysLeft: null, contactName: null, contactPhone: null }],
      page: 0, size: 10, totalItems: 1,
    });
    mocks.getDueCareNotes.mockResolvedValue({ items: [{ id: "n-1", tenantId: "t-1", tenantName: "Lớp cần gọi", body: "Hỏi gia hạn", followUpOn: "2030-01-01", contactPhone: null }], total: 1 });
    render(<Dashboard />);

    expect(await screen.findByRole("link", { name: "3 loại lỗi kỹ thuật đang mở" })).toHaveAttribute("href", "/platform/errors");
    expect(screen.getByRole("link", { name: "Worker tạo database đang không chạy" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Chưa có bản sao lưu thành công nào" })).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "Đã hết hạn, chưa gia hạn (1)" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Lớp hết hạn" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Lớp cần gọi" })).toHaveAttribute("href", "/platform/tenants/t-1?tab=care");
  });
});
