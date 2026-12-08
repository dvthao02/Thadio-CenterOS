import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import type { TenantDetail } from "@/types/tenant";

import { AccountList } from "./account-list";
import { OwnerManager } from "./owner-manager";
import { revenueCsv, RevenueReport } from "./revenue-report";

const mocks = vi.hoisted(() => ({
  listAccounts: vi.fn(), runAccountAction: vi.fn(), createAccount: vi.fn(), addPlatformAdmin: vi.fn(),
  addTenantOwner: vi.fn(), removeTenantOwner: vi.fn(), listSubscriptions: vi.fn(), getRevenue: vi.fn(),
}));

vi.mock("@/services/account-service", () => ({
  listAccounts: mocks.listAccounts, runAccountAction: mocks.runAccountAction,
  createAccount: mocks.createAccount, addPlatformAdmin: mocks.addPlatformAdmin,
}));
vi.mock("@/services/tenant-service", () => ({
  addTenantOwner: mocks.addTenantOwner, removeTenantOwner: mocks.removeTenantOwner, listSubscriptions: mocks.listSubscriptions,
}));
vi.mock("@/services/billing-service", () => ({ getRevenue: mocks.getRevenue }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const row = { id: "u-1", displayName: "Cô Mai", email: "mai@example.test", phone: null, status: "ACTIVE", createdAt: "2030-01-01T00:00:00Z", lastSignInAt: null, hasMfa: false, hasPlatformRole: false, tenantCount: 1 };

describe("Thao tác ngay trên danh sách tài khoản", () => {
  it("khóa phải xác nhận và gửi lý do", async () => {
    const user = userEvent.setup();
    mocks.listAccounts.mockResolvedValue({ items: [row], page: 0, size: 20, totalItems: 1 });
    mocks.runAccountAction.mockResolvedValue(row);
    render(<AccountList />);

    await user.click(await screen.findByRole("button", { name: "Khóa" }));
    expect(mocks.runAccountAction).not.toHaveBeenCalled();
    await user.selectOptions(screen.getByLabelText("Lý do"), "POLICY_VIOLATION");
    await user.click(screen.getByRole("button", { name: "Xác nhận" }));

    await waitFor(() => expect(mocks.runAccountAction).toHaveBeenCalledWith("u-1", "disable", "POLICY_VIOLATION"));
  });

  it("thêm quản trị phải nhập lại mật khẩu, trả về link đặt mật khẩu dùng một lần", async () => {
    const user = userEvent.setup();
    mocks.listAccounts.mockResolvedValue({ items: [], page: 0, size: 20, totalItems: 0 });
    mocks.addPlatformAdmin.mockResolvedValue({ account: { id: "u-2", displayName: "Anh Nam" }, passwordLink: { token: "tok-1", expiresAt: "2030-01-02T00:00:00Z" } });
    render(<AccountList />);

    await user.click(screen.getByRole("button", { name: "Thêm quản trị" }));
    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "nam@example.test");
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-gia-lap");
    await user.click(screen.getByRole("button", { name: "Cấp quyền quản trị" }));

    expect(mocks.addPlatformAdmin).toHaveBeenCalledWith({ identifier: "nam@example.test", displayName: undefined, confirmation: { password: "mat-khau-gia-lap" } });
    expect(await screen.findByRole("link", { name: "Anh Nam" })).toHaveAttribute("href", "/platform/accounts/u-2");
  });
});

const tenant = {
  id: "t-1", name: "Lớp mẫu", slug: "lop-mau", status: "ACTIVE",
  owners: [{ userId: "u-1", displayName: "Cô Mai", hasSignedIn: true }],
} as unknown as TenantDetail;

describe("OwnerManager", () => {
  it("không cho gỡ khi chỉ còn một chủ; thêm chủ phải nhập lại mật khẩu", async () => {
    const user = userEvent.setup();
    const onChanged = vi.fn();
    mocks.addTenantOwner.mockResolvedValue({ tenant, passwordLink: null });
    render(<OwnerManager tenant={tenant} onChanged={onChanged} />);

    expect(screen.queryByRole("button", { name: "Gỡ quyền chủ" })).not.toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thêm chủ" }));
    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "lan@example.test");
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-gia-lap");
    await user.type(screen.getByLabelText("Mã xác thực hai lớp (nếu đã bật)"), "123456");
    await user.click(screen.getByRole("button", { name: "Xác nhận thêm chủ" }));

    expect(mocks.addTenantOwner).toHaveBeenCalledWith("t-1", { identifier: "lan@example.test", displayName: undefined, confirmation: { password: "mat-khau-gia-lap", mfaCode: "123456" } });
    await waitFor(() => expect(onChanged).toHaveBeenCalledWith(tenant));
  });
});

const revenue = {
  totalAmount: "99000", payments: 1,
  months: [{ month: "2030-01", amount: "0", payments: 0 }, { month: "2030-02", amount: "99000", payments: 1 }],
  plans: [{ planCode: "TEACHER", planName: "Giáo viên", amount: "99000", payments: 1 }],
};

describe("RevenueReport", () => {
  it("hiện cả tháng không thu và dẫn tới danh sách hết hạn", async () => {
    mocks.getRevenue.mockResolvedValue(revenue);
    mocks.listSubscriptions.mockResolvedValue({ items: [], page: 0, size: 1, totalItems: 4 });
    render(<RevenueReport />);

    expect(await screen.findByRole("cell", { name: "01/2030" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Giáo viên" })).toBeInTheDocument();
    expect(await screen.findByRole("link", { name: /4\s*Trung tâm hết hạn/ })).toHaveAttribute("href", "/platform/subscriptions?state=EXPIRED");
  });

  it("CSV giữ số tiền nguyên vẹn dạng chuỗi", () => {
    expect(revenueCsv(revenue)).toBe("﻿Tháng,Số khoản thu,Số tiền (đồng)\r\n01/2030,0,0\r\n02/2030,1,99000");
  });
});
