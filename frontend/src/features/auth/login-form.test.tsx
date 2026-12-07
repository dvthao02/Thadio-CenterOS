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
  replace: vi.fn(),
  refresh: vi.fn(),
}));

vi.mock("next/navigation", () => ({ useRouter: () => ({ replace: mocks.replace, refresh: mocks.refresh }) }));
vi.mock("@/services/auth-service", () => ({
  login: mocks.login,
  getMe: mocks.getMe,
  listMemberships: mocks.listMemberships,
  resolveLandingPath: mocks.resolveLandingPath,
}));

describe("LoginForm", () => {
  beforeEach(() => {
    mocks.login.mockReset();
    mocks.getMe.mockReset();
    mocks.listMemberships.mockReset();
    mocks.resolveLandingPath.mockReset();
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
});
