import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { AnnouncementBanner } from "@/features/management/announcements/announcement-banner";

import { Announcements } from "./announcements";
import { CommandPalette, foldVietnamese } from "./command-palette";
import { PaymentReceipt } from "./payment-receipt";

const mocks = vi.hoisted(() => ({
  listAnnouncements: vi.fn(), publishAnnouncement: vi.fn(), stopAnnouncement: vi.fn(), getTenantAnnouncements: vi.fn(),
  getTenant: vi.fn(), listTenants: vi.fn(), listAccounts: vi.fn(), getSaasPayment: vi.fn(), push: vi.fn(),
}));

vi.mock("@/services/announcement-service", () => mocks);
vi.mock("@/services/tenant-service", () => mocks);
vi.mock("@/services/account-service", () => mocks);
vi.mock("@/services/payment-service", () => mocks);
vi.mock("@/lib/selected-organization", () => ({ getSelectedTenantId: () => "t-1" }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: mocks.push }) }));
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

beforeEach(() => {
  vi.clearAllMocks();
  localStorage.clear();
});

describe("Announcements", () => {
  it("đăng cho mọi trung tâm với mẫu điền sẵn; thiếu ngày hết hiện thì không gửi", async () => {
    const user = userEvent.setup();
    mocks.listAnnouncements.mockResolvedValue({ items: [], page: 0, size: 20, totalItems: 0 });
    mocks.publishAnnouncement.mockResolvedValue({});
    render(<Announcements />);

    await user.click(await screen.findByRole("button", { name: "Soạn thông báo" }));
    const dialog = screen.getByRole("dialog", { name: "Soạn thông báo" });
    await user.click(within(dialog).getByRole("button", { name: "Nhắc hạn gói" }));
    expect(within(dialog).getByLabelText("Người nhận")).toHaveValue("MANAGERS");
    const form = within(dialog).getByRole("form", { name: "Nội dung thông báo" });
    await user.type(within(form).getByLabelText("Đến hết ngày"), "2099-01-31");
    await user.click(within(form).getByRole("button", { name: "Đăng thông báo" }));

    await waitFor(() => expect(mocks.publishAnnouncement).toHaveBeenCalledWith(expect.objectContaining({
      tenantId: null, audience: "MANAGERS", level: "INFO", title: "Gói dịch vụ sắp hết hạn", endsOn: "2099-01-31",
    })));
  });

  it("gỡ thông báo chỉ sau khi xác nhận", async () => {
    const user = userEvent.setup();
    mocks.listAnnouncements.mockResolvedValue({
      items: [{ id: "a-1", tenantId: null, tenantName: null, audience: "STAFF", level: "INFO", title: "Bảo trì", body: "Tối nay", startsOn: "2030-01-01", endsOn: "2030-01-02", state: "ACTIVE", createdByName: "Quản trị", createdAt: "2030-01-01T00:00:00Z" }],
      page: 0, size: 20, totalItems: 1,
    });
    mocks.stopAnnouncement.mockResolvedValue({});
    render(<Announcements />);

    await user.click(await screen.findByRole("button", { name: "Gỡ Bảo trì" }));
    expect(mocks.stopAnnouncement).not.toHaveBeenCalled();
    await user.click(screen.getByRole("button", { name: "Gỡ thông báo" }));
    await waitFor(() => expect(mocks.stopAnnouncement).toHaveBeenCalledWith("a-1"));
  });
});

describe("AnnouncementBanner", () => {
  it("hiện thông báo và nhớ cái đã đọc trên máy này", async () => {
    const user = userEvent.setup();
    mocks.getTenantAnnouncements.mockResolvedValue([{ id: "a-1", level: "WARNING", title: "Bảo trì", body: "Tối nay", endsOn: "2030-01-02" }]);
    const first = render(<AnnouncementBanner />);

    await user.click(await screen.findByRole("button", { name: "Đã hiểu: Bảo trì" }));
    expect(screen.queryByText("Tối nay")).not.toBeInTheDocument();
    first.unmount();
    render(<AnnouncementBanner />);
    await waitFor(() => expect(mocks.getTenantAnnouncements).toHaveBeenCalledTimes(2));
    expect(screen.queryByText("Tối nay")).not.toBeInTheDocument();
  });
});

describe("CommandPalette", () => {
  it("so khớp bỏ dấu tiếng Việt", () => {
    expect(foldVietnamese("Đăng ký gói")).toBe("dang ky goi");
  });

  it("mở bằng Ctrl+K, tìm trung tâm và đi đến đó bằng bàn phím", async () => {
    const user = userEvent.setup();
    mocks.listTenants.mockResolvedValue({ items: [{ id: "t-9", name: "Lớp cô Hoa", slug: "co-hoa" }] });
    mocks.listAccounts.mockResolvedValue({ items: [] });
    render(<CommandPalette pages={[{ href: "/platform/plans", label: "Gói dịch vụ" }]} />);

    await user.keyboard("{Control>}k{/Control}");
    const input = screen.getByRole("textbox", { name: "Tìm trang, trung tâm, tài khoản" });
    await user.type(input, "hoa");
    await screen.findByRole("button", { name: /Lớp cô Hoa/ });
    await user.type(input, "{Enter}");

    expect(mocks.push).toHaveBeenCalledWith("/platform/tenants/t-9");
  });
});

describe("PaymentReceipt", () => {
  it("hiện giảm giá, ghi rõ không phải hóa đơn điện tử và đánh dấu phiếu đã hủy", async () => {
    mocks.getSaasPayment.mockResolvedValue({
      id: "p-1", code: "PT-0000ABCD", listAmount: "798000", tenantId: "t-1", tenantName: "Lớp mẫu", planName: "Trung tâm", months: 2, amount: "718200", method: "CASH",
      receivedOn: "2030-01-10", note: null, endsOn: "2030-03-09", status: "VOIDED", voidReason: "DUPLICATE", voidedAt: "2030-01-11T00:00:00Z", recordedByName: "Quản trị", recordedAt: "2030-01-10T03:00:00Z",
    });
    render(<PaymentReceipt id="p-1" />);

    expect(await screen.findByText("Mã PT-0000ABCD")).toBeInTheDocument();
    expect(screen.getByText("79.800 ₫")).toBeInTheDocument();
    expect(screen.getByText("718.200 ₫")).toBeInTheDocument();
    expect(screen.getByText(/PHIẾU ĐÃ HỦY/)).toBeInTheDocument();
    expect(screen.getByText(/không phải hóa đơn điện tử/)).toBeInTheDocument();
  });
});
