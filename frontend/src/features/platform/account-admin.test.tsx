import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import type { AccountDetail } from "@/types/account";

import { AccountDetailView } from "./account-detail-view";
import { AccountList } from "./account-list";

const mocks = vi.hoisted(() => ({ listAccounts: vi.fn(), getAccount: vi.fn(), runAccountAction: vi.fn() }));

vi.mock("@/services/account-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const account: AccountDetail = {
  id: "u-1", displayName: "Cô Mai", email: "mai@example.test", phone: null, status: "ACTIVE",
  createdAt: "2030-01-01T00:00:00Z", lastSignInAt: null, hasMfa: true, hasPlatformRole: false, isFullAdmin: false,
  isCurrentUser: false, activeSessionCount: 2,
  memberships: [{ tenantId: "t-1", tenantName: "Lớp mẫu", slug: "lop-mau", status: "ACTIVE", roles: ["OWNER"] }],
};

describe("AccountList", () => {
  it("tìm tài khoản gửi từ khóa lên máy chủ", async () => {
    const user = userEvent.setup();
    mocks.listAccounts.mockResolvedValue({ items: [{ ...account, tenantCount: 1 }], page: 0, size: 20, totalItems: 1 });
    render(<AccountList />);

    expect(await screen.findByRole("link", { name: "Cô Mai" })).toHaveAttribute("href", "/platform/accounts/u-1");
    await user.type(screen.getByLabelText("Tìm tài khoản"), " 0912 ");
    await user.click(screen.getByRole("button", { name: "Tìm" }));

    await waitFor(() => expect(mocks.listAccounts).toHaveBeenLastCalledWith({ status: "", q: "0912", page: 0, size: 20 }));
  });
});

describe("AccountDetailView", () => {
  it("khóa phải xác nhận, cảnh báo khi là chủ trung tâm, rồi gửi lý do", async () => {
    const user = userEvent.setup();
    mocks.getAccount.mockResolvedValue(account);
    mocks.runAccountAction.mockResolvedValue({ ...account, status: "DISABLED", activeSessionCount: 0 });
    render(<AccountDetailView id="u-1" />);

    await user.click(await screen.findByRole("button", { name: "Khóa tài khoản" }));
    expect(screen.getByRole("status", { name: "" })).toHaveTextContent("là chủ của: Lớp mẫu");
    expect(mocks.runAccountAction).not.toHaveBeenCalled();
    await user.click(screen.getByRole("button", { name: "Xác nhận" }));

    expect(mocks.runAccountAction).toHaveBeenCalledWith("u-1", "disable", "REQUESTED_BY_OWNER");
    expect(await screen.findByRole("button", { name: "Mở khóa" })).toBeInTheDocument();
  });

  it("tài khoản của chính mình không có nút thao tác", async () => {
    mocks.getAccount.mockResolvedValue({ ...account, isCurrentUser: true });
    render(<AccountDetailView id="u-1" />);

    expect(await screen.findByText(/Đây là tài khoản của bạn/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Khóa tài khoản" })).not.toBeInTheDocument();
  });

  it("tài khoản quản trị khác không có link đặt mật khẩu hay gỡ xác thực hai lớp", async () => {
    mocks.getAccount.mockResolvedValue({ ...account, hasPlatformRole: true });
    render(<AccountDetailView id="u-1" />);

    expect(await screen.findByRole("button", { name: "Khóa tài khoản" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Gỡ xác thực hai lớp" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Tạo link đặt mật khẩu" })).not.toBeInTheDocument();
  });
});
