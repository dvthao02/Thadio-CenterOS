import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { Payments } from "./payments";

const mocks = vi.hoisted(() => ({ payments: vi.fn(), invoices: vi.fn(), record: vi.fn(), students: vi.fn() }));
vi.mock("@/services/finance-service", () => ({ listPayments: mocks.payments, listInvoices: mocks.invoices, recordPayment: mocks.record, voidPayment: vi.fn() }));
vi.mock("@/services/student-service", () => ({ listStudents: mocks.students }));

describe("Payments", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.payments.mockResolvedValue({ items: [] });
    mocks.invoices.mockResolvedValue({ items: [] });
    mocks.record.mockResolvedValue({});
    mocks.students.mockResolvedValue({ items: [{ id: "st9", fullName: "Zũng", status: "ARCHIVED" }] });
  });

  it("tìm học viên trên máy chủ, gồm cả người đã nghỉ, rồi ghi phiếu thu", async () => {
    const user = userEvent.setup();
    render(<Payments />);

    await user.click(await screen.findByRole("button", { name: "Ghi nhận thu tiền" }));
    await user.type(await screen.findByLabelText("Tìm học viên để thu tiền"), "Zũng{Enter}");
    expect(mocks.students).toHaveBeenCalledWith("tenant-1", { q: "Zũng", size: 20 });
    expect(mocks.record).not.toHaveBeenCalled();
    await user.click(await screen.findByRole("button", { name: "Zũng (đã nghỉ)" }));
    await user.type(screen.getByLabelText("Số tiền thu"), "450000");
    await user.click(screen.getByRole("button", { name: "Ghi nhận phiếu thu" }));

    expect(mocks.record).toHaveBeenCalledWith("tenant-1", expect.any(String), expect.objectContaining({ studentId: "st9", amount: "450000" }));
  });

  it("chưa chọn học viên thì không ghi phiếu thu", async () => {
    const user = userEvent.setup();
    render(<Payments />);

    await user.click(await screen.findByRole("button", { name: "Ghi nhận thu tiền" }));
    await user.type(await screen.findByLabelText("Số tiền thu"), "450000");
    await user.click(screen.getByRole("button", { name: "Ghi nhận phiếu thu" }));

    expect(mocks.record).not.toHaveBeenCalled();
    expect(screen.getByText("Hãy tìm và chọn học viên.")).toBeInTheDocument();
  });
});
