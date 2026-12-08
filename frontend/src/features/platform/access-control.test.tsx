import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import type { PlatformAccessTable } from "@/types/role";

import { AccessControl } from "./access-control";

const mocks = vi.hoisted(() => ({
  getPlatformAccessTable: vi.fn(), createStaffRole: vi.fn(), saveStaffRoles: vi.fn(), deleteStaffRole: vi.fn(), addPlatformStaff: vi.fn(), assignPlatformStaff: vi.fn(),
}));

vi.mock("@/services/role-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const table: PlatformAccessTable = {
  items: [
    { code: "platform.tenant.read", requires: [] },
    { code: "platform.billing.read", requires: [] },
    { code: "platform.billing.record", requires: ["platform.billing.read"] },
  ],
  basePermission: "platform.tenant.read",
  roles: [{ id: "r-1", name: "Kế toán ClassOS", permissions: ["platform.tenant.read"], version: 3, memberCount: 2 }],
  staff: [
    { userId: "u-1", displayName: "Chị Hà", email: "ha@example.test", phone: null, status: "ACTIVE", isFullAdmin: true, roleIds: [] },
    { userId: "u-2", displayName: "Anh Bình", email: "binh@example.test", phone: null, status: "ACTIVE", isFullAdmin: false, roleIds: ["r-1"] },
  ],
};

describe("AccessControl", () => {
  beforeEach(() => {
    Object.values(mocks).forEach((mock) => mock.mockReset());
    mocks.getPlatformAccessTable.mockResolvedValue(table);
    mocks.saveStaffRoles.mockResolvedValue(table);
  });

  it("cột Toàn quyền khóa, tích quyền ghi thu kèm quyền xem rồi lưu sau khi nhập lại mật khẩu", async () => {
    const user = userEvent.setup();
    render(<AccessControl />);

    expect(await screen.findByRole("checkbox", { name: "Toàn quyền: Ghi thu và gia hạn" })).toBeDisabled();
    expect(screen.getByRole("checkbox", { name: "Kế toán ClassOS: Xem trung tâm, gói và cài đặt" })).toBeDisabled();
    await user.click(screen.getByRole("checkbox", { name: "Kế toán ClassOS: Ghi thu và gia hạn" }));
    expect(screen.getByRole("checkbox", { name: "Kế toán ClassOS: Xem thanh toán và doanh thu" })).toBeChecked();
    expect(mocks.saveStaffRoles).not.toHaveBeenCalled();

    await user.click(screen.getByRole("button", { name: "Lưu thay đổi" }));
    expect(screen.getByRole("dialog")).toHaveTextContent("2 người đang giữ vai");
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-cua-toi");
    await user.click(screen.getByRole("button", { name: "Lưu" }));

    await waitFor(() => expect(mocks.saveStaffRoles).toHaveBeenCalledWith(
      [{ id: "r-1", name: "Kế toán ClassOS", version: 3, permissions: ["platform.tenant.read", "platform.billing.record", "platform.billing.read"] }],
      { password: "mat-khau-cua-toi" },
    ));
  });

  it("chưa có vai nào: tạo vai ngay ở tab Nhân viên rồi chuyển sang bảng quyền để tích", async () => {
    mocks.getPlatformAccessTable.mockResolvedValue({ ...table, roles: [] });
    mocks.createStaffRole.mockResolvedValue(table);
    const user = userEvent.setup();
    render(<AccessControl />);
    await user.click(await screen.findByRole("tab", { name: "Nhân viên" }));

    expect(screen.queryByRole("button", { name: "Thêm nhân viên" })).not.toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Tạo vai" }));
    await user.type(screen.getByLabelText("Tên vai"), "Chăm sóc khách");
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-cua-toi");
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Thêm vai" }));

    expect(await screen.findByRole("checkbox", { name: "Kế toán ClassOS: Ghi thu và gia hạn" })).toBeEnabled();
    expect(mocks.createStaffRole).toHaveBeenCalledWith("Chăm sóc khách", { password: "mat-khau-cua-toi" });
  });

  it("tab Nhân viên: người toàn quyền không có nút sửa, gỡ nhân viên gửi danh sách vai rỗng", async () => {
    mocks.assignPlatformStaff.mockResolvedValue(table);
    const user = userEvent.setup();
    render(<AccessControl />);
    await user.click(await screen.findByRole("tab", { name: "Nhân viên" }));

    const full = screen.getByRole("link", { name: "Chị Hà" }).closest("tr")!;
    expect(within(full).queryByRole("button")).not.toBeInTheDocument();
    await user.click(within(screen.getByRole("link", { name: "Anh Bình" }).closest("tr")!).getByRole("button", { name: "Gỡ" }));
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-cua-toi");
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Gỡ" }));

    await waitFor(() => expect(mocks.assignPlatformStaff).toHaveBeenCalledWith("u-2", [], { password: "mat-khau-cua-toi" }));
  });
});
