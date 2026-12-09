import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { ToastProvider } from "@/components/ui/toast";
import { ApiError } from "@/lib/api-error";
import type { TenantDetail } from "@/types/tenant";

import { TenantMembers } from "./tenant-members";

const mocks = vi.hoisted(() => ({ listTenantMembers: vi.fn(), addTenantMember: vi.fn(), removeTenantMember: vi.fn() }));

vi.mock("@/services/tenant-service", () => mocks);
vi.mock("@/services/account-service", () => ({ runAccountAction: vi.fn() }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const member = { userId: "u-1", displayName: "Thầy Nam", email: "nam@example.com", phone: null, accountStatus: "ACTIVE", roles: ["TEACHER"], customRoles: [], lastSignInAt: null, hasMfa: false, otherTenants: 0 };

describe("TenantMembers", () => {
  it("thêm tài khoản phải chọn vai, nhập lại mật khẩu; số đã có tài khoản thì phải xác nhận", async () => {
    const user = userEvent.setup();
    mocks.listTenantMembers.mockResolvedValue({ items: [member], page: 0, size: 20, totalItems: 1 });
    mocks.addTenantMember
      .mockRejectedValueOnce(new ApiError({ message: "x", code: "ACCOUNT_EXISTS", status: 409, problem: { detail: "Số này đã là tài khoản của \"Cô Hoa\"." } }))
      .mockResolvedValue({ passwordLink: null });
    render(<ToastProvider><TenantMembers tenant={{ id: "t-1", status: "ACTIVE" } as TenantDetail} /></ToastProvider>);

    expect(await screen.findByText("nam@example.com")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thêm tài khoản" }));
    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "ke.toan@example.com");
    expect(screen.getByRole("button", { name: "Xác nhận thêm" })).toBeDisabled();

    await user.click(screen.getByLabelText("Kế toán"));
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-cua-toi");
    await user.click(screen.getByRole("button", { name: "Xác nhận thêm" }));

    await waitFor(() => expect(mocks.addTenantMember).toHaveBeenCalledWith("t-1", { identifier: "ke.toan@example.com", displayName: undefined, roles: ["ACCOUNTANT"], confirmation: { password: "mat-khau-cua-toi" } }));
    // Số đã có tài khoản: không thêm cho tới khi tích xác nhận.
    expect(await screen.findByText(/đã là tài khoản của "Cô Hoa"/)).toBeInTheDocument();
    await user.click(screen.getByLabelText("Dùng tài khoản này (đúng là cùng một người)"));
    await user.click(screen.getByRole("button", { name: "Xác nhận thêm" }));
    await waitFor(() => expect(mocks.addTenantMember).toHaveBeenLastCalledWith("t-1", expect.objectContaining({ useExistingAccount: true })));
    expect(await screen.findByText("Người này đã có tài khoản, đăng nhập bằng mật khẩu đang dùng.")).toBeInTheDocument();
  });
});
