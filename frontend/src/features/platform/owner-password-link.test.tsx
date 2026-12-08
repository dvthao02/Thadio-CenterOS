import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { OwnerPasswordLink } from "./owner-password-link";

const mocks = vi.hoisted(() => ({ issuePasswordLink: vi.fn() }));

vi.mock("@/services/tenant-service", () => ({ issuePasswordLink: mocks.issuePasswordLink }));

describe("OwnerPasswordLink", () => {
  it("chỉ tạo link sau khi xác nhận", async () => {
    const user = userEvent.setup();
    mocks.issuePasswordLink.mockResolvedValue({ token: "token-mau", expiresAt: "2030-01-01T00:00:00Z" });
    render(<OwnerPasswordLink userId="user-1" name="Chủ mẫu" />);

    await user.click(screen.getByRole("button", { name: "Tạo link đặt mật khẩu" }));
    expect(mocks.issuePasswordLink).not.toHaveBeenCalled();
    await user.click(screen.getByRole("button", { name: "Xác nhận tạo link" }));

    expect(mocks.issuePasswordLink).toHaveBeenCalledWith("user-1");
    expect(await screen.findByLabelText("Link đặt mật khẩu của Chủ mẫu")).toHaveValue(`${window.location.origin}/activate#token=token-mau`);
  });

  it("báo lỗi khi máy chủ từ chối", async () => {
    const user = userEvent.setup();
    mocks.issuePasswordLink.mockRejectedValue(new ApiError({ message: "Không được phép", status: 409, code: "CONFLICT" }));
    render(<OwnerPasswordLink userId="user-1" name="Chủ mẫu" />);

    await user.click(screen.getByRole("button", { name: "Tạo link đặt mật khẩu" }));
    await user.click(screen.getByRole("button", { name: "Xác nhận tạo link" }));

    expect(await screen.findByRole("alert")).toBeInTheDocument();
    expect(screen.queryByLabelText("Link đặt mật khẩu của Chủ mẫu")).not.toBeInTheDocument();
  });
});
