import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ChangePasswordForm } from "./change-password-form";

const mocks = vi.hoisted(() => ({ changePassword: vi.fn() }));
vi.mock("@/services/auth-service", () => ({ changePassword: mocks.changePassword }));

describe("ChangePasswordForm", () => {
  beforeEach(() => mocks.changePassword.mockReset());

  it("không gửi khi hai mật khẩu mới không khớp", async () => {
    const user = userEvent.setup();
    render(<ChangePasswordForm />);
    await user.type(screen.getByLabelText("Mật khẩu hiện tại"), "mat-khau-cu");
    await user.type(screen.getByLabelText("Mật khẩu mới"), "mat-khau-moi");
    await user.type(screen.getByLabelText("Nhập lại mật khẩu mới"), "khong-trung-khop");
    await user.click(screen.getByRole("button", { name: "Đổi mật khẩu" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("chưa khớp");
    expect(mocks.changePassword).not.toHaveBeenCalled();
  });

  it("thông báo thu hồi các phiên khác sau khi đổi thành công", async () => {
    mocks.changePassword.mockResolvedValue(undefined);
    const user = userEvent.setup();
    render(<ChangePasswordForm />);
    await user.type(screen.getByLabelText("Mật khẩu hiện tại"), "mat-khau-cu");
    await user.type(screen.getByLabelText("Mật khẩu mới"), "mat-khau-moi");
    await user.type(screen.getByLabelText("Nhập lại mật khẩu mới"), "mat-khau-moi");
    await user.click(screen.getByRole("button", { name: "Đổi mật khẩu" }));
    expect(await screen.findByText(/các phiên đăng nhập khác/i)).toBeInTheDocument();
    expect(mocks.changePassword).toHaveBeenCalledWith("mat-khau-cu", "mat-khau-moi");
  });
});
