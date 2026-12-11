import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { SubscriptionBanner, SubscriptionChip } from "./subscription-banner";

const mocks = vi.hoisted(() => ({ get: vi.fn() }));
vi.mock("@/services/tenant-service", () => ({ getTenantSubscriptionUsage: mocks.get }));

describe("SubscriptionBanner", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.get.mockReset();
  });

  it("cảnh báo dùng thử sắp hết và hiện mức dùng học viên", async () => {
    mocks.get.mockResolvedValue({ planCode: "CENTER", planName: "Trung tâm", state: "TRIAL", endsOn: "2026-12-10", daysLeft: 3, studentLimit: 300, activeStudents: 125 });
    render(<SubscriptionBanner />);
    expect(await screen.findByText("Dùng thử còn 3 ngày")).toBeInTheDocument();
    expect(screen.getByText("125/300 học viên")).toBeInTheDocument();
    expect(screen.getByRole("progressbar")).toHaveAttribute("aria-valuenow", "125");
  });

  it("ẩn hoàn toàn khi API trả 403", async () => {
    mocks.get.mockRejectedValue(new ApiError({ message: "Forbidden", status: 403, code: "ACCESS_DENIED" }));
    const { container } = render(<SubscriptionBanner />);
    await waitFor(() => expect(mocks.get).toHaveBeenCalled());
    await waitFor(() => expect(container).toBeEmptyDOMElement());
  });

  it("gói hoạt động bình thường chỉ hiện chip gọn, không chiếm vùng banner", async () => {
    const active = { planCode: "CENTER", planName: "Trung tâm", state: "ACTIVE", endsOn: null, daysLeft: null, studentLimit: 300, activeStudents: 125 } as const;
    mocks.get.mockResolvedValue(active);
    const { container } = render(<SubscriptionBanner />);
    await waitFor(() => expect(mocks.get).toHaveBeenCalled());
    await waitFor(() => expect(container).toBeEmptyDOMElement());

    render(<SubscriptionChip subscription={active} />);
    expect(screen.getByText("Trung tâm")).toBeInTheDocument();
    expect(screen.getByText("125/300 học viên")).toBeInTheDocument();
  });

  it("ưu tiên cảnh báo hết hạn khi đồng thời chạm hạn mức", async () => {
    mocks.get.mockResolvedValue({ planCode: "FREE", planName: "Miễn phí", state: "EXPIRED", endsOn: "2026-12-08", daysLeft: 0, studentLimit: 30, activeStudents: 30 });
    render(<SubscriptionBanner />);
    expect(await screen.findByText("Gói đã hết hạn — đang dùng hạn mức gói miễn phí")).toBeInTheDocument();
    expect(screen.queryByText("Đã chạm hạn mức học viên")).not.toBeInTheDocument();
  });
});
