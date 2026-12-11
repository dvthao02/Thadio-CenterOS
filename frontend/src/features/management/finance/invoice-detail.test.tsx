import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { InvoiceDetail } from "./invoice-detail";

const mocks = vi.hoisted(() => ({ invoice: vi.fn() }));
vi.mock("@/services/finance-service", () => ({
  getInvoice: mocks.invoice, getInvoiceRecalculation: vi.fn(), adjustInvoice: vi.fn(), discardInvoice: vi.fn(), issueInvoice: vi.fn(), voidInvoice: vi.fn(),
}));
vi.mock("@/services/settings-service", () => ({ getInvoicePaymentQr: vi.fn(), invoicePaymentQrImageUrl: () => "/qr.svg" }));

describe("Chi tiết hóa đơn", () => {
  it("hiện từng khoản điều chỉnh kèm lý do để số phải thu cộng khớp", async () => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.invoice.mockResolvedValue({
      id: "i1", invoiceNumber: "HD-1", period: "2026-10", studentName: "An", status: "ISSUED", paymentStatus: "UNPAID", version: 1,
      total: "200000", payableTotal: "180000", outstandingTotal: "180000", warnings: [],
      items: [{ id: "l1", type: "SESSION_FEE", className: "Toán 9", description: "2 buổi", quantity: "2", unitAmount: "100000", amount: "200000" }],
      adjustments: [{ id: "a1", amount: "-20000", reason: "Giảm vì nghỉ lễ", createdAt: "2026-10-31T09:00:00+07:00", createdBy: "u1" }],
    });
    render(<InvoiceDetail invoiceId="i1" />);

    expect(await screen.findByText("Giảm vì nghỉ lễ")).toBeInTheDocument();
    expect(screen.getByText(/-20\.000/)).toBeInTheDocument();
  });
});
