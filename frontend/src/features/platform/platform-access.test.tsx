import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { PlatformAccessGate } from "./platform-access";
import { TenantList } from "./tenant-list";

const mocks = vi.hoisted(() => ({ getPlatformPermissions: vi.fn(), listTenants: vi.fn() }));

vi.mock("@/services/auth-service", () => ({ getPlatformPermissions: mocks.getPlatformPermissions }));
vi.mock("@/services/tenant-service", () => ({ listTenants: mocks.listTenants }));
vi.mock("@/components/logout-button", () => ({ LogoutButton: () => <button type="button">Đăng xuất</button> }));

function renderTenantList(permissions: string[]) {
  mocks.getPlatformPermissions.mockResolvedValue(permissions);
  mocks.listTenants.mockResolvedValue({ items: [], page: 0, size: 10, totalItems: 0 });
  render(<PlatformAccessGate><TenantList /></PlatformAccessGate>);
}

describe("PlatformAccessGate", () => {
  it("chặn tài khoản không có quyền nền tảng và không tải dữ liệu quản trị", async () => {
    renderTenantList([]);

    expect(await screen.findByRole("alert")).toHaveTextContent("không có quyền vào Admin Portal");
    expect(screen.queryByRole("heading", { name: "Trung tâm" })).not.toBeInTheDocument();
    expect(mocks.listTenants).not.toHaveBeenCalled();
  });

  it("quản trị viên thấy nút tạo trung tâm", async () => {
    renderTenantList(["platform.tenant.read", "platform.tenant.manage"]);

    expect(await screen.findByRole("link", { name: "Tạo trung tâm" })).toHaveAttribute("href", "/platform/tenants/new");
  });

  it("chỉ có quyền đọc thì không thấy nút tạo trung tâm", async () => {
    renderTenantList(["platform.tenant.read"]);

    expect(await screen.findByText(/Chưa có trung tâm nào/)).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Tạo trung tâm" })).not.toBeInTheDocument();
  });
});
