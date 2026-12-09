import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { ToastProvider } from "@/components/ui/toast";

import { RegistrationList, suggestSlug } from "./registration-list";

const mocks = vi.hoisted(() => ({ listRegistrations: vi.fn(), approveRegistration: vi.fn(), rejectRegistration: vi.fn() }));

vi.mock("@/services/registration-service", () => mocks);
vi.mock("./tenant-drawer", () => ({ TenantDrawer: ({ tenant, tab }: { tenant: { id: string }; tab?: string }) => <p>Ngăn {tenant.id} · {tab}</p> }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const item = { id: "r-1", centerName: "Lớp Cô Đào", contactName: "Đào", phone: "+84901234567", email: null, note: null, status: "PENDING", reason: null, tenantId: null, createdAt: "2026-01-02T03:04:00Z", decidedAt: null, decidedByName: null };

describe("RegistrationList", () => {
  it("gợi ý đường dẫn bỏ dấu", () => {
    expect(suggestSlug("  Lớp Cô Đào - Toán 9! ")).toBe("lop-co-dao-toan-9");
  });

  it("duyệt với thông tin điền sẵn rồi mở ngăn người dùng của trung tâm mới ngay trên danh sách", async () => {
    const user = userEvent.setup();
    mocks.listRegistrations.mockResolvedValue({ items: [item], page: 0, size: 20, totalItems: 1 });
    mocks.approveRegistration.mockResolvedValue({ id: "t-9" });
    render(<ToastProvider><RegistrationList /></ToastProvider>);

    await user.click(await screen.findByRole("button", { name: "Duyệt: Lớp Cô Đào" }));
    await user.click(screen.getByRole("button", { name: "Duyệt và tạo trung tâm" }));

    await waitFor(() => expect(mocks.approveRegistration).toHaveBeenCalledWith("r-1", { name: "Lớp Cô Đào", slug: "lop-co-dao", ownerIdentifier: "+84901234567", ownerDisplayName: "Đào" }));
    expect(await screen.findByText("Ngăn t-9 · people")).toBeInTheDocument();
  });

  it("từ chối phải chọn lý do", async () => {
    const user = userEvent.setup();
    mocks.listRegistrations.mockResolvedValue({ items: [item], page: 0, size: 20, totalItems: 1 });
    mocks.rejectRegistration.mockResolvedValue(undefined);
    render(<ToastProvider><RegistrationList /></ToastProvider>);

    await user.click(await screen.findByRole("button", { name: "Từ chối: Lớp Cô Đào" }));
    expect(screen.getByRole("button", { name: "Từ chối đăng ký" })).toBeDisabled();
    await user.selectOptions(screen.getByLabelText("Lý do"), "UNREACHABLE");
    await user.click(screen.getByRole("button", { name: "Từ chối đăng ký" }));

    await waitFor(() => expect(mocks.rejectRegistration).toHaveBeenCalledWith("r-1", "UNREACHABLE"));
  });
});
