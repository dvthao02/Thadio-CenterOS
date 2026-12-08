import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { PlanList } from "./plan-list";

const mocks = vi.hoisted(() => ({ listSubscriptionPlans: vi.fn(), createSubscriptionPlan: vi.fn(), updateSubscriptionPlan: vi.fn() }));

vi.mock("@/services/tenant-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const PLANS = [
  { code: "TEACHER", name: "Giáo viên", studentLimit: 60, monthlyPrice: "99000", version: 3, isActive: true },
  { code: "ENTERPRISE", name: "Doanh nghiệp", studentLimit: null, monthlyPrice: "1490000", version: 0, isActive: false },
];

describe("PlanList", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.listSubscriptionPlans.mockResolvedValue(PLANS);
  });

  it("hiện giá, giới hạn và tình trạng bán từ máy chủ", async () => {
    render(<PlanList />);

    expect(await screen.findByRole("cell", { name: "99.000 ₫" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "60 học viên" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Không giới hạn" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Ngừng bán" })).toBeInTheDocument();
  });

  it("sửa gói gửi kèm phiên bản, để trống hạn mức là không giới hạn", async () => {
    const user = userEvent.setup();
    mocks.updateSubscriptionPlan.mockResolvedValue(PLANS[0]);
    render(<PlanList />);

    await user.click(await screen.findByRole("button", { name: "Sửa gói Giáo viên" }));
    const dialog = screen.getByRole("dialog", { name: "Sửa gói Giáo viên" });
    await user.clear(within(dialog).getByLabelText("Hạn mức học viên"));
    await user.click(within(dialog).getByRole("button", { name: "Lưu gói" }));

    await waitFor(() => expect(mocks.updateSubscriptionPlan).toHaveBeenCalledWith("TEACHER", { name: "Giáo viên", studentLimit: null, monthlyPrice: "99000", version: 3 }));
  });

  it("ngừng bán chỉ gửi sau khi xác nhận", async () => {
    const user = userEvent.setup();
    mocks.updateSubscriptionPlan.mockResolvedValue(PLANS[0]);
    render(<PlanList />);

    await user.click(await screen.findByRole("button", { name: "Ngừng bán gói Giáo viên" }));
    expect(mocks.updateSubscriptionPlan).not.toHaveBeenCalled();
    await user.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Ngừng bán" }));

    await waitFor(() => expect(mocks.updateSubscriptionPlan).toHaveBeenCalledWith("TEACHER", { studentLimit: 60, monthlyPrice: "99000", version: 3, isActive: false }));
  });

  it("thêm gói: giá phải lớn hơn 0, mã viết hoa", async () => {
    const user = userEvent.setup();
    mocks.createSubscriptionPlan.mockResolvedValue(PLANS[0]);
    render(<PlanList />);

    await user.click(await screen.findByRole("button", { name: "Thêm gói" }));
    const dialog = screen.getByRole("dialog", { name: "Thêm gói" });
    await user.type(within(dialog).getByLabelText("Mã gói (không đổi được sau khi tạo)"), "center_plus");
    await user.type(within(dialog).getByLabelText("Tên gói"), "Trung tâm mở rộng");
    await user.type(within(dialog).getByLabelText("Giá mỗi tháng (đồng)"), "0");
    await user.click(within(dialog).getByRole("button", { name: "Lưu gói" }));
    expect(mocks.createSubscriptionPlan).not.toHaveBeenCalled();
    await user.clear(within(dialog).getByLabelText("Giá mỗi tháng (đồng)"));
    await user.type(within(dialog).getByLabelText("Giá mỗi tháng (đồng)"), "599000");
    await user.click(within(dialog).getByRole("button", { name: "Lưu gói" }));

    await waitFor(() => expect(mocks.createSubscriptionPlan).toHaveBeenCalledWith({ code: "CENTER_PLUS", name: "Trung tâm mở rộng", studentLimit: null, monthlyPrice: "599000" }));
  });
});
