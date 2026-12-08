import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { SupportDetail } from "./support-detail";

const mocks = vi.hoisted(() => ({ getSupportCase: vi.fn(), addSupportNote: vi.fn(), changeSupportStatus: vi.fn() }));

vi.mock("@/services/support-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));

const item = {
  id: "s-1", tenantId: "t-1", tenantName: "Lớp mẫu", title: "Không đăng nhập được", status: "OPEN",
  createdByName: "Quản trị", createdAt: "2030-01-10T03:00:00Z", updatedAt: "2030-01-10T03:00:00Z", version: 2,
};

describe("SupportDetail", () => {
  it("đổi trạng thái gửi kèm phiên bản; ghi chú lỗi thì giữ nguyên nội dung đang gõ", async () => {
    const user = userEvent.setup();
    mocks.getSupportCase.mockResolvedValue({ item, notes: [] });
    mocks.changeSupportStatus.mockResolvedValue({ item: { ...item, status: "DONE", version: 3 }, notes: [] });
    mocks.addSupportNote.mockRejectedValue(new Error("mất mạng"));
    render(<SupportDetail id="s-1" />);

    await user.click(await screen.findByRole("button", { name: "Chuyển sang Xong" }));
    await waitFor(() => expect(mocks.changeSupportStatus).toHaveBeenCalledWith("s-1", "DONE", 2));

    await user.type(screen.getByLabelText("Thêm ghi chú"), "Đã gọi lại");
    await user.click(screen.getByRole("button", { name: "Lưu ghi chú" }));

    expect(await screen.findByRole("alert")).toBeInTheDocument();
    expect(screen.getByLabelText("Thêm ghi chú")).toHaveValue("Đã gọi lại");
  });
});
