import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";
import type { TenantDetail } from "@/types/tenant";

import { CreateTenantForm } from "./create-tenant-form";
import { TenantList } from "./tenant-list";
import { TenantProfileCard } from "./tenant-profile-card";

const mocks = vi.hoisted(() => ({ createTenant: vi.fn(), listTenants: vi.fn(), updateTenant: vi.fn(), replace: vi.fn() }));

vi.mock("next/navigation", () => ({ useRouter: () => ({ replace: mocks.replace, back: vi.fn() }) }));
vi.mock("@/services/tenant-service", () => ({
  createTenant: mocks.createTenant,
  listTenants: mocks.listTenants,
  updateTenant: mocks.updateTenant,
}));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const tenant: TenantDetail = {
  id: "t-1", slug: "lop-mau", name: "Lớp mẫu", status: "ACTIVE",
  createdAt: "2030-01-01T00:00:00Z", updatedAt: "2030-01-01T00:00:00Z",
  contactName: null, contactPhone: null, contactEmail: null, version: 3, owners: [], provisioning: null,
};

describe("CreateTenantForm", () => {
  it("gửi tên chủ để tạo tài khoản mới và hiện hướng dẫn của máy chủ khi thiếu", async () => {
    const user = userEvent.setup();
    mocks.createTenant.mockRejectedValueOnce(new ApiError({
      message: "not found", status: 404, code: "RESOURCE_NOT_FOUND",
      problem: { status: 404, code: "RESOURCE_NOT_FOUND", detail: "Nhập tên chủ để tạo tài khoản mới." },
    })).mockResolvedValueOnce(tenant);
    render(<CreateTenantForm />);

    await user.type(screen.getByLabelText("Tên trung tâm"), "Lớp mẫu");
    await user.type(screen.getByLabelText("Đường dẫn"), "lop-mau");
    await user.type(screen.getByLabelText("Email hoặc số điện thoại của chủ"), "0912345678");
    await user.click(screen.getByRole("button", { name: "Tạo trung tâm" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Nhập tên chủ");
    expect(mocks.createTenant).toHaveBeenLastCalledWith({ name: "Lớp mẫu", slug: "lop-mau", ownerIdentifier: "0912345678" });

    await user.type(screen.getByLabelText("Tên chủ"), "Cô Mai");
    await user.click(screen.getByRole("button", { name: "Tạo trung tâm" }));

    expect(mocks.createTenant).toHaveBeenLastCalledWith({ name: "Lớp mẫu", slug: "lop-mau", ownerIdentifier: "0912345678", ownerDisplayName: "Cô Mai" });
    expect(mocks.replace).toHaveBeenCalledWith("/platform/tenants/t-1");
  });
});

describe("TenantList", () => {
  it("tìm và sắp xếp gửi lên máy chủ, hiện chủ và gói", async () => {
    const user = userEvent.setup();
    mocks.listTenants.mockResolvedValue({
      items: [{ ...tenant, ownerName: "Cô Mai", ownerCount: 2, planName: "Trung tâm", subscriptionState: "TRIAL", endsOn: "2030-02-01" }],
      page: 0, size: 10, totalItems: 1,
    });
    render(<TenantList />);

    expect((await screen.findAllByText("Cô Mai (+1)")).length).toBeGreaterThan(0);
    expect(screen.getByText("Trung tâm · dùng thử đến 01/02/2030")).toBeInTheDocument();
    await user.type(screen.getByLabelText("Tìm trung tâm"), "  mai ");
    await user.click(screen.getByRole("button", { name: "Tìm" }));
    await waitFor(() => expect(mocks.listTenants).toHaveBeenLastCalledWith({ status: "", q: "mai", sort: "NEWEST", page: 0, size: 10 }));
    await user.selectOptions(screen.getByLabelText("Sắp xếp"), "NAME");

    await waitFor(() => expect(mocks.listTenants).toHaveBeenLastCalledWith({ status: "", q: "mai", sort: "NAME", page: 0, size: 10 }));
  });
});

describe("TenantProfileCard", () => {
  it("lưu kèm phiên bản đang xem", async () => {
    const user = userEvent.setup();
    const saved = { ...tenant, contactPhone: "028 1234 5678", version: 4 };
    const onSaved = vi.fn();
    mocks.updateTenant.mockResolvedValue(saved);
    render(<TenantProfileCard tenant={tenant} canEdit onSaved={onSaved} />);

    await user.click(screen.getByRole("button", { name: "Sửa" }));
    await user.type(screen.getByLabelText("Điện thoại liên hệ"), "028 1234 5678");
    await user.click(screen.getByRole("button", { name: "Lưu" }));

    expect(mocks.updateTenant).toHaveBeenCalledWith("t-1", { name: "Lớp mẫu", contactName: "", contactPhone: "028 1234 5678", contactEmail: "", version: 3 });
    await waitFor(() => expect(onSaved).toHaveBeenCalledWith(saved));
  });

  it("không có quyền sửa thì không có nút Sửa", () => {
    render(<TenantProfileCard tenant={tenant} canEdit={false} onSaved={vi.fn()} />);

    expect(screen.queryByRole("button", { name: "Sửa" })).not.toBeInTheDocument();
  });
});
