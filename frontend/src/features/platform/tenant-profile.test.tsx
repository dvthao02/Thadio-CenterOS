import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ToastProvider } from "@/components/ui/toast";

import { TenantDetailView } from "./tenant-detail-view";
import { toTenantTab } from "./tenant-tabs";

const mocks = vi.hoisted(() => ({
  getTenant: vi.fn(), changeTenantStatus: vi.fn(), retryProvision: vi.fn(),
  getTenantUsage: vi.fn(), listCareNotes: vi.fn(), addCareNote: vi.fn(), completeFollowUp: vi.fn(),
  listSupportCases: vi.fn(),
}));

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@/services/tenant-service", () => ({ getTenant: mocks.getTenant, changeTenantStatus: mocks.changeTenantStatus, retryProvision: mocks.retryProvision }));
vi.mock("@/services/care-service", () => ({
  getTenantUsage: mocks.getTenantUsage, listCareNotes: mocks.listCareNotes, addCareNote: mocks.addCareNote, completeFollowUp: mocks.completeFollowUp,
}));
vi.mock("@/services/support-service", () => ({ listSupportCases: mocks.listSupportCases }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const tenant = {
  id: "t-1", name: "Lớp mẫu", slug: "lop-mau", status: "ACTIVE", owners: [], provisioning: null,
  contactName: null, contactPhone: null, contactEmail: null, version: 0, createdAt: "2030-01-01T00:00:00Z", updatedAt: "2030-01-01T00:00:00Z",
};

beforeEach(() => {
  mocks.getTenant.mockResolvedValue(tenant);
  mocks.getTenantUsage.mockResolvedValue({ activeStudents: 55, studentLimit: 60, planName: "Giáo viên", activeMembers: 2, lastSignInAt: null });
  mocks.listCareNotes.mockResolvedValue([]);
  mocks.listSupportCases.mockResolvedValue({ items: [], page: 0, size: 20, totalItems: 0 });
});

const view = () => render(<ToastProvider><TenantDetailView id="t-1" /></ToastProvider>);

describe("Hồ sơ trung tâm", () => {
  it("tổng quan báo mức dùng sắp chạm hạn mức; chuyển tab giữ trên đường dẫn", async () => {
    window.history.replaceState({}, "", "/platform/tenants/t-1");
    const user = userEvent.setup();
    view();

    expect(await screen.findByRole("meter", { name: "Học viên so với hạn mức" })).toHaveAttribute("aria-valuenow", "92");
    expect(screen.getByText(/Sắp chạm hạn mức/)).toBeInTheDocument();
    expect(mocks.listCareNotes).not.toHaveBeenCalled();

    await user.click(screen.getByRole("tab", { name: "Chăm sóc" }));
    expect(screen.getByRole("tab", { name: "Chăm sóc" })).toHaveAttribute("aria-selected", "true");
    expect(window.location.search).toBe("?tab=care");
    await user.click(screen.getByRole("button", { name: "Thêm ghi chú" }));
    await user.type(screen.getByLabelText("Ghi chú"), "Gọi hỏi thăm");
    mocks.addCareNote.mockResolvedValue({});
    await user.click(screen.getByRole("button", { name: "Lưu ghi chú" }));

    expect(mocks.addCareNote).toHaveBeenCalledWith("t-1", { body: "Gọi hỏi thăm", followUpOn: undefined });
    expect(await screen.findByText("Đã lưu ghi chú.")).toBeInTheDocument();
  });

  it("tạm khóa phải xác nhận trong hộp nổi; đóng hộp thì không làm gì", async () => {
    const user = userEvent.setup();
    view();

    await user.click(await screen.findByRole("button", { name: "Tạm khóa" }));
    expect(screen.getByRole("dialog", { name: "Tạm khóa: Lớp mẫu" })).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Hủy" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(mocks.changeTenantStatus).not.toHaveBeenCalled();

    mocks.changeTenantStatus.mockResolvedValue({ ...tenant, status: "SUSPENDED" });
    await user.click(screen.getByRole("button", { name: "Tạm khóa" }));
    await user.click(screen.getByRole("button", { name: "Xác nhận" }));

    await waitFor(() => expect(mocks.changeTenantStatus).toHaveBeenCalledWith("t-1", "suspend", "REQUESTED_BY_OWNER"));
    expect(await screen.findByRole("button", { name: "Kích hoạt lại" })).toBeInTheDocument();
  });

  it("giá trị tab lạ trên đường dẫn thì về Tổng quan", () => {
    expect(toTenantTab("billing")).toBe("billing");
    expect(toTenantTab("xyz")).toBe("overview");
    expect(toTenantTab(undefined)).toBe("overview");
  });
});
