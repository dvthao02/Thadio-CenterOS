import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { RegisterForm } from "./register-form";

const mocks = vi.hoisted(() => ({ submitRegistration: vi.fn() }));

vi.mock("@/services/registration-service", () => mocks);

describe("RegisterForm", () => {
  it("gửi đăng ký không kèm ô bỏ trống và nói rõ chưa tạo tài khoản", async () => {
    const user = userEvent.setup();
    mocks.submitRegistration.mockResolvedValue(undefined);
    render(<RegisterForm />);

    await user.type(screen.getByLabelText("Tên trung tâm hoặc lớp"), "Lớp Cô Mai");
    await user.type(screen.getByLabelText("Tên của bạn"), "Mai");
    await user.type(screen.getByLabelText("Số di động"), "0901234567");
    await user.click(screen.getByRole("button", { name: "Gửi đăng ký" }));

    expect(mocks.submitRegistration).toHaveBeenCalledWith({ centerName: "Lớp Cô Mai", contactName: "Mai", phone: "0901234567" });
    expect(await screen.findByText(/chưa có tài khoản nào được tạo/)).toBeInTheDocument();
  });
});
