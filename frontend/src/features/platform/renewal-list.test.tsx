import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { ToastProvider } from "@/components/ui/toast";

import { RenewalList } from "./renewal-list";

const mocks = vi.hoisted(() => ({ getRenewals: vi.fn(), markFeeReminderSent: vi.fn() }));

vi.mock("@/services/billing-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));
vi.mock("./fee-reminder-panel", () => ({ FeeReminderPanel: ({ tenantId }: { tenantId: string }) => <p>Tin của {tenantId}</p> }));
vi.mock("./billing-dialogs", () => ({ BillingDialog: () => null }));

const base = { planName: "Trung tâm", state: "EXPIRED", endsOn: "2026-01-10", daysLeft: -3, amount: "399000", contactName: null, contactPhone: null, lastRemindedAt: null, lastRemindedByName: null };

describe("RenewalList", () => {
  it("hiện số dự kiến thu, đánh dấu đã nhắc rồi sang trung tâm kế", async () => {
    const user = userEvent.setup();
    mocks.getRenewals.mockResolvedValue({
      months: 1, expiringDays: 14, totalAmount: "798000", isTruncated: false,
      items: [{ ...base, tenantId: "t-1", tenantName: "Lớp một", slug: "mot" }, { ...base, tenantId: "t-2", tenantName: "Lớp hai", slug: "hai" }],
    });
    mocks.markFeeReminderSent.mockResolvedValue(undefined);
    render(<ToastProvider><RenewalList /></ToastProvider>);

    expect(await screen.findByText(/dự kiến thu 798\.000/)).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Nhắc phí: Lớp một" }));
    expect(screen.getByText("Tin của t-1")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Đã gửi, sang trung tâm kế" }));

    await waitFor(() => expect(mocks.markFeeReminderSent).toHaveBeenCalledWith("t-1"));
    expect(await screen.findByText("Tin của t-2")).toBeInTheDocument();
  });
});
