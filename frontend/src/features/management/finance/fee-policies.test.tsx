import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { FeePolicies } from "./fee-policies";

const mocks = vi.hoisted(() => ({ list: vi.fn(), create: vi.fn() }));
vi.mock("@/services/finance-service", () => ({ listFeePolicies: mocks.list, createFeePolicy: mocks.create }));

describe("FeePolicies", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.list.mockReset().mockResolvedValue({ items: [], page: 0, size: 100, totalItems: 0 });
    mocks.create.mockReset().mockResolvedValue({});
  });

  it("bắt buộc số buổi và gửi sessionsCount cho gói/combo", async () => {
    const user = userEvent.setup();
    render(<FeePolicies />);
    await screen.findByText("Chưa có chính sách học phí.");
    await user.click(screen.getByRole("button", { name: "Thêm chính sách" }));
    await user.type(screen.getByLabelText("Tên chính sách"), "Combo 20 buổi");
    await user.selectOptions(screen.getByLabelText("Loại chính sách"), "PACKAGE");
    await user.type(screen.getByLabelText("Số tiền VND"), "2000000");
    await user.type(screen.getByLabelText("Số buổi trong gói"), "20");
    await user.click(screen.getByRole("button", { name: "Tạo chính sách" }));
    expect(mocks.create).toHaveBeenCalledWith("tenant-1", {
      name: "Combo 20 buổi",
      type: "PACKAGE",
      amount: "2000000",
      note: undefined,
      sessionsCount: 20,
    });
  });

  it("không gửi sessionsCount cho loại trọn khóa", async () => {
    const user = userEvent.setup();
    render(<FeePolicies />);
    await screen.findByText("Chưa có chính sách học phí.");
    await user.click(screen.getByRole("button", { name: "Thêm chính sách" }));
    await user.type(screen.getByLabelText("Tên chính sách"), "Khóa luyện thi");
    await user.selectOptions(screen.getByLabelText("Loại chính sách"), "COURSE");
    await user.type(screen.getByLabelText("Số tiền VND"), "5000000");
    await user.click(screen.getByRole("button", { name: "Tạo chính sách" }));
    expect(mocks.create).toHaveBeenCalledWith("tenant-1", {
      name: "Khóa luyện thi",
      type: "COURSE",
      amount: "5000000",
      note: undefined,
    });
  });
});
