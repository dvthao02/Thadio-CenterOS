import { beforeEach, describe, expect, it, vi } from "vitest";

import { createInvoiceDraftBatch, recordPayment } from "./finance-service";

const mocks = vi.hoisted(() => ({ apiRequest: vi.fn(), apiRequestBlob: vi.fn() }));
vi.mock("@/lib/api-client", () => ({ apiRequest: mocks.apiRequest, apiRequestBlob: mocks.apiRequestBlob }));

describe("finance-service", () => {
  beforeEach(() => mocks.apiRequest.mockReset().mockResolvedValue({}));

  it("giữ tiền là chuỗi và gửi Idempotency-Key", async () => {
    await recordPayment("tenant-fake", "payment-request-key", { studentId: "student-fake", amount: "150000", method: "BANK_TRANSFER" });
    expect(mocks.apiRequest).toHaveBeenCalledWith("/api/v1/tenants/tenant-fake/payments", {
      method: "POST",
      headers: { "Idempotency-Key": "payment-request-key" },
      body: { studentId: "student-fake", amount: "150000", method: "BANK_TRANSFER" },
    });
  });

  it("tạo nháp hàng loạt theo kỳ", async () => {
    await createInvoiceDraftBatch("tenant-fake", "2026-11", "class-fake");
    expect(mocks.apiRequest).toHaveBeenCalledWith("/api/v1/tenants/tenant-fake/invoices/drafts/batch", { method: "POST", body: { period: "2026-11", classId: "class-fake" } });
  });
});
