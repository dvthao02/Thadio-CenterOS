import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { LoginForm } from "./login-form";

const mocks = vi.hoisted(() => ({
  login: vi.fn(),
  getMe: vi.fn(),
  listMemberships: vi.fn(),
  resolveLandingPath: vi.fn(),
  logout: vi.fn(),
  replace: vi.fn(),
  refresh: vi.fn(),
}));

vi.mock("next/navigation", () => ({ useRouter: () => ({ replace: mocks.replace, refresh: mocks.refresh }) }));
vi.mock("@/services/auth-service", () => ({
  login: mocks.login,
  getMe: mocks.getMe,
  listMemberships: mocks.listMemberships,
  resolveLandingPath: mocks.resolveLandingPath,
  logout: mocks.logout,
}));

describe("LoginForm", () => {
  beforeEach(() => {
    mocks.login.mockReset();
    mocks.getMe.mockReset();
    mocks.listMemberships.mockReset();
    mocks.resolveLandingPath.mockReset();
    mocks.logout.mockReset();
    mocks.replace.mockReset();
    mocks.refresh.mockReset();
  });

  it("đăng nhập, tải me/memberships và điều hướng", async () => {
    const user = userEvent.setup();
    mocks.login.mockResolvedValue({});
    mocks.getMe.mockResolvedValue({ id: "user-1", displayName: "Người dùng mẫu", email: "demo@example.test", phone: null });
    mocks.listMemberships.mockResolvedValue([{ tenantId: "tenant-1", slug: "lop-mau", roles: ["OWNER"], permissions: [] }]);
    mocks.resolveLandingPath.mockResolvedValue("/select-organization");
    render(<LoginForm />);

    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "demo@example.test");
    await user.type(screen.getByLabelText("Mật khẩu"), "mat-khau-mau");
    await user.click(screen.getByRole("button", { name: "Đăng nhập" }));

    expect(await screen.findByRole("button", { name: "Đang đăng nhập…" })).toBeDisabled();
    expect(mocks.login).toHaveBeenCalledWith({ identifier: "demo@example.test", password: "mat-khau-mau" });
    expect(mocks.replace).toHaveBeenCalledWith("/select-organization");
  });

  it("hiển thị thông báo thân thiện cho INVALID_CREDENTIALS", async () => {
    const user = userEvent.setup();
    mocks.login.mockRejectedValue(new ApiError({ message: "invalid", status: 401, code: "INVALID_CREDENTIALS", traceId: "trace-login" }));
    render(<LoginForm />);

    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "sai@example.test");
    await user.type(screen.getByLabelText("Mật khẩu"), "sai-mat-khau");
    await user.click(screen.getByRole("button", { name: "Đăng nhập" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("khóa tạm thời");
    expect(screen.getByText(/trace-login/)).toBeInTheDocument();
  });

  it("chuyển sang bước MFA, giữ mật khẩu trong state và gửi lại đủ ba trường", async () => {
    const user = userEvent.setup();
    mocks.login
      .mockRejectedValueOnce(new ApiError({ message: "mfa", status: 401, code: "MFA_REQUIRED" }))
      .mockResolvedValueOnce({});
    mocks.getMe.mockResolvedValue({ id: "user-1", displayName: "Người dùng mẫu", email: "demo@example.test", phone: null });
    mocks.listMemberships.mockResolvedValue([{ tenantId: "tenant-1", slug: "lop-mau", roles: ["OWNER"], permissions: [] }]);
    mocks.resolveLandingPath.mockResolvedValue("/select-organization");
    render(<LoginForm />);

    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "demo@example.test");
    await user.type(screen.getByLabelText("Mật khẩu"), "mat-khau-mau");
    await user.click(screen.getByRole("button", { name: "Đăng nhập" }));

    const mfaInput = await screen.findByLabelText("Mã xác thực");
    expect(mfaInput).toHaveFocus();
    expect(screen.getByLabelText("Mật khẩu")).toHaveValue("mat-khau-mau");
    expect(screen.getByLabelText("Mật khẩu")).toBeDisabled();
    expect(mfaInput).toHaveAttribute("inputmode", "numeric");
    expect(mfaInput).toHaveAttribute("autocomplete", "one-time-code");
    expect(mfaInput).toHaveAttribute("maxlength", "32");

    await user.type(mfaInput, "ABCDE-FGHIJ");
    await user.click(screen.getByRole("button", { name: "Xác minh và đăng nhập" }));

    expect(mocks.login).toHaveBeenLastCalledWith({ identifier: "demo@example.test", password: "mat-khau-mau", mfaCode: "ABCDE-FGHIJ" });
    expect(mocks.replace).toHaveBeenCalledWith("/select-organization");
  });

  it("hiển thị INVALID_MFA_CODE tại ô mã và cho quay lại mà không xóa mật khẩu", async () => {
    const user = userEvent.setup();
    mocks.login
      .mockRejectedValueOnce(new ApiError({ message: "mfa", status: 401, code: "MFA_REQUIRED" }))
      .mockRejectedValueOnce(new ApiError({ message: "invalid", status: 401, code: "INVALID_MFA_CODE" }));
    render(<LoginForm />);

    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "demo@example.test");
    await user.type(screen.getByLabelText("Mật khẩu"), "mat-khau-mau");
    await user.click(screen.getByRole("button", { name: "Đăng nhập" }));
    await user.type(await screen.findByLabelText("Mã xác thực"), "000000");
    await user.click(screen.getByRole("button", { name: "Xác minh và đăng nhập" }));

    expect(await screen.findByText(/Mã xác thực không đúng/)).toHaveAttribute("role", "alert");
    expect(screen.getByLabelText("Mật khẩu")).toHaveValue("mat-khau-mau");
    await user.click(screen.getByRole("button", { name: "Quay lại" }));
    expect(screen.queryByLabelText("Mã xác thực")).not.toBeInTheDocument();
    expect(screen.getByLabelText("Mật khẩu")).toHaveValue("mat-khau-mau");
    expect(screen.getByLabelText("Mật khẩu")).toBeEnabled();
  });
});
