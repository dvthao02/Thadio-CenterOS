import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { DatabaseStatus } from "./database-status";
import { SystemHealth } from "./system-health";

const mocks = vi.hoisted(() => ({
  getSystemHealth: vi.fn(),
  listProvisionJobs: vi.fn(),
  getSchemaOverview: vi.fn(),
  retryProvision: vi.fn(),
  usePlatformPermission: vi.fn(),
}));

vi.mock("@/services/system-service", () => mocks);
vi.mock("@/services/tenant-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: mocks.usePlatformPermission }));

const job = { tenantId: "t-1", tenantName: "Lớp mẫu", slug: "lop-mau", tenantStatus: "FAILED", status: "FAILED", attempts: 2, errorCode: "MIGRATION_FAILED", createdAt: "2030-01-01T01:00:00Z", finishedAt: "2030-01-01T01:01:00Z" };

describe("SystemHealth", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.usePlatformPermission.mockReturnValue(true);
    mocks.getSystemHealth.mockResolvedValue({ worker: { startedAt: "2030-01-01T00:00:00Z", lastSeenAt: "2030-01-01T00:05:00Z", isAlive: false }, jobs: { pending: 0, running: 0, failed: 1 }, server: { appVersion: "1.0", startedAt: "2030-01-01T00:00:00Z", memoryUsedBytes: 1, memoryMaxBytes: 2, diskFreeBytes: 1, diskTotalBytes: 100 }, requests: { total: 7, clientErrors: 1, serverErrors: 2, slow: 0, p95Millis: 30 }, pools: [{ name: "classos-platform", active: 1, idle: 1, max: 10, waiting: 0 }], openErrors: 3, lastBackupAt: null });
    mocks.listProvisionJobs.mockResolvedValue({ items: [job], page: 0, size: 20, totalItems: 1 });
    mocks.retryProvision.mockResolvedValue({});
  });

  it("báo worker không phản hồi, hiện việc lỗi và cho thử lại rồi tải lại", async () => {
    const user = userEvent.setup();
    render(<SystemHealth />);

    expect(await screen.findByText("Không phản hồi")).toBeInTheDocument();
    expect(screen.getByText("Migration tenant thất bại")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "3 loại lỗi đang mở" })).toHaveAttribute("href", "/platform/errors");
    expect(screen.getByRole("link", { name: "Chưa có bản sao lưu thành công nào" })).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thử lại" }));

    expect(mocks.retryProvision).toHaveBeenCalledWith("t-1");
    await waitFor(() => expect(mocks.listProvisionJobs).toHaveBeenCalledTimes(2));
  });

  it("không có quyền quản lý thì không có nút thử lại", async () => {
    mocks.usePlatformPermission.mockImplementation((permission: string) => permission === "platform.system.read");
    render(<SystemHealth />);

    expect(await screen.findByRole("link", { name: "Lớp mẫu" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Thử lại" })).not.toBeInTheDocument();
  });
});

describe("DatabaseStatus", () => {
  it("cho thấy trung tâm bị lệch phiên bản và việc cần làm", async () => {
    mocks.usePlatformPermission.mockReturnValue(true);
    mocks.getSchemaOverview.mockResolvedValue({
      latestVersion: "014",
      problemCount: 1,
      tenants: { items: [{ tenantId: "t-2", tenantName: "Lớp cũ", slug: "lop-cu", tenantStatus: "SUSPENDED", version: "012", errorCode: null, checkedAt: "2030-01-01T00:00:00Z", state: "MISMATCH" }], page: 0, size: 20, totalItems: 1 },
    });
    render(<DatabaseStatus />);

    expect(await screen.findByText("Lệch phiên bản")).toBeInTheDocument();
    expect(screen.getByText("Phiên bản hiện tại: 014")).toBeInTheDocument();
    expect(screen.getByText("012")).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("1 trung tâm cần cập nhật database");
  });
});
