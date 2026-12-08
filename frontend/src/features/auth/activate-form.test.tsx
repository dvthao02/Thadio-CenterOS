import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { ActivateForm } from "./activate-form";

const mocks = vi.hoisted(() => ({ redeemPasswordLink: vi.fn() }));

vi.mock("@/services/auth-service", () => ({ redeemPasswordLink: mocks.redeemPasswordLink }));

async function submit(password: string, confirmation: string) {
  const user = userEvent.setup();
  await user.type(await screen.findByLabelText("Mật khẩu mới"), password);
  await user.type(screen.getByLabelText("Nhập lại mật khẩu mới"), confirmation);
  await user.click(screen.getByRole("button", { name: "Đặt mật khẩu" }));
}

describe("ActivateForm", () => {
  afterEach(() => window.history.replaceState(null, "", "/"));

  it("đọc token sau dấu #, xóa khỏi thanh địa chỉ rồi gửi cùng mật khẩu mới", async () => {
    window.history.replaceState(null, "", "/activate#token=token-mau");
    mocks.redeemPasswordLink.mockResolvedValue(undefined);
    render(<ActivateForm />);

    await submit("mat-khau-moi-1", "mat-khau-moi-1");

    expect(window.location.hash).toBe("");
    expect(mocks.redeemPasswordLink).toHaveBeenCalledWith("token-mau", "mat-khau-moi-1");
    expect(await screen.findByRole("link", { name: "Đăng nhập" })).toHaveAttribute("href", "/login");
  });

  it("không gửi khi hai ô mật khẩu khác nhau", async () => {
    window.history.replaceState(null, "", "/activate#token=token-mau");
    render(<ActivateForm />);

    await submit("mat-khau-moi-1", "mat-khau-moi-2");

    expect(screen.getByRole("alert")).toHaveTextContent("chưa khớp");
    expect(mocks.redeemPasswordLink).not.toHaveBeenCalled();
  });

  it("hiện lý do khi link không còn dùng được", async () => {
    window.history.replaceState(null, "", "/activate#token=token-cu");
    mocks.redeemPasswordLink.mockRejectedValue(new ApiError({ message: "Link đã hết hạn hoặc đã dùng", status: 410, code: "PASSWORD_LINK_INVALID" }));
    render(<ActivateForm />);

    await submit("mat-khau-moi-1", "mat-khau-moi-1");

    expect(await screen.findByRole("alert")).toHaveTextContent("Link đã hết hạn hoặc đã dùng");
  });

  it("địa chỉ thiếu token thì không hiện biểu mẫu", async () => {
    window.history.replaceState(null, "", "/activate");
    render(<ActivateForm />);

    expect(await screen.findByRole("alert")).toHaveTextContent("thiếu mã");
    expect(screen.queryByLabelText("Mật khẩu mới")).not.toBeInTheDocument();
  });
});
