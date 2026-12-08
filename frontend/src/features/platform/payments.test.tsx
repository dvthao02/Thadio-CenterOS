import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { PaymentList } from "./payment-list";
import { RecordPaymentForm } from "./record-payment-form";

const payments = vi.hoisted(() => ({ listSaasPayments: vi.fn(), voidSaasPayment: vi.fn(), previewSaasPayment: vi.fn(), recordSaasPayment: vi.fn() }));
const tenants = vi.hoisted(() => ({ getTenant: vi.fn(), getTenantSubscription: vi.fn(), listTenants: vi.fn(), listSubscriptionPlans: vi.fn() }));

vi.mock("@/services/payment-service", () => payments);
vi.mock("@/services/tenant-service", () => tenants);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const item = {
  id: "p-1", code: "PT-0000ABCD", listAmount: "198000", tenantId: "t-1", tenantName: "Lớp mẫu", planName: "Giáo viên", months: 2, amount: "198000", method: "CASH",
  receivedOn: "2030-01-10", note: null, endsOn: "2030-03-09", status: "RECORDED", voidReason: null, voidedAt: null,
  recordedByName: "Quản trị", recordedAt: "2030-01-10T03:00:00Z",
};

beforeEach(() => vi.clearAllMocks());

describe("PaymentList", () => {
  it("hủy một khoản cần chọn lý do và báo khi gói không tự hoàn lại", async () => {
    const user = userEvent.setup();
    payments.listSaasPayments.mockResolvedValue({ items: [item], page: 0, size: 20, totalItems: 1, totalAmount: "198000" });
    payments.voidSaasPayment.mockResolvedValue({ payment: { ...item, status: "VOIDED" }, subscriptionRestored: false });
    render(<PaymentList />);

    await user.click(await screen.findByRole("button", { name: "Hủy khoản này" }));
    expect(payments.voidSaasPayment).not.toHaveBeenCalled();
    await user.selectOptions(screen.getByLabelText("Lý do"), "DUPLICATE");
    await user.click(screen.getByRole("button", { name: "Xác nhận hủy" }));

    await waitFor(() => expect(payments.voidSaasPayment).toHaveBeenCalledWith("p-1", "DUPLICATE"));
    expect(await screen.findByText(/KHÔNG tự hoàn lại/)).toBeInTheDocument();
  });
});

describe("RecordPaymentForm", () => {
  it("chọn sẵn gói đang dùng, điền giá niêm yết, báo ngày hết hạn mới và gửi lại cùng một khóa khi lỗi", async () => {
    const user = userEvent.setup();
    tenants.listSubscriptionPlans.mockResolvedValue([
      { code: "FREE", name: "Miễn phí", studentLimit: 20, monthlyPrice: "0", isActive: true },
      { code: "TEACHER", name: "Giáo viên", studentLimit: 60, monthlyPrice: "99000", isActive: true },
      { code: "CENTER", name: "Trung tâm", studentLimit: 300, monthlyPrice: "399000", isActive: true },
      { code: "OLD", name: "Gói cũ", studentLimit: 10, monthlyPrice: "50000", isActive: false },
    ]);
    tenants.getTenantSubscription.mockResolvedValue({ subscription: { planCode: "CENTER" } });
    tenants.getTenant.mockResolvedValue({ id: "t-1", name: "Lớp mẫu" });
    payments.previewSaasPayment.mockResolvedValue({
      currentPlanName: "Trung tâm", currentState: "TRIAL", currentEndsOn: "2030-01-20", newEndsOn: "2030-02-09", suggestedAmount: "399000", keepsRemainingDays: false, listAmount: "399000",
    });
    payments.recordSaasPayment.mockRejectedValueOnce(new Error("mất mạng")).mockResolvedValueOnce({ ...item, endsOn: "2030-02-09" });
    render(<RecordPaymentForm tenantId="t-1" />);

    await waitFor(() => expect(screen.getByLabelText("Số tiền đã nhận (đồng)")).toHaveValue("399000"));
    expect(screen.getByLabelText("Gói dịch vụ")).toHaveValue("CENTER");
    expect(payments.previewSaasPayment).toHaveBeenCalledWith("t-1", "CENTER", 1, 0);
    expect(screen.queryByRole("option", { name: /Gói cũ/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("option", { name: /Miễn phí/ })).not.toBeInTheDocument();
    expect(screen.getByText(/không được cộng dồn/)).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Ghi thu và gia hạn" }));
    await screen.findByRole("alert");
    await user.click(screen.getByRole("button", { name: "Ghi thu và gia hạn" }));

    expect(await screen.findByText(/Đã ghi thu/)).toBeInTheDocument();
    const [first, second] = payments.recordSaasPayment.mock.calls;
    expect(first[1]).toBeTruthy();
    expect(second[1]).toBe(first[1]);
    expect(second[2]).toMatchObject({ planCode: "CENTER", months: 1, amount: "399000", method: "BANK_TRANSFER" });
  });
});
