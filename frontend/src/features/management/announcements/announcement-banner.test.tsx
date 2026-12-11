import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { AnnouncementBanner } from "./announcement-banner";

const mocks = vi.hoisted(() => ({ get: vi.fn() }));
vi.mock("@/services/announcement-service", () => ({ getTenantAnnouncements: mocks.get }));

describe("AnnouncementBanner", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    localStorage.clear();
    mocks.get.mockReset().mockResolvedValue([
      { id: "a1", level: "WARNING", title: "Bảo trì", body: "Tối nay" },
      { id: "a2", level: "INFO", title: "Tính năng mới", body: "Đã có báo cáo" },
    ]);
  });

  it("chỉ hiện một thông báo, đóng xong mới chuyển sang thông báo kế", async () => {
    const user = userEvent.setup();
    render(<AnnouncementBanner />);
    expect(await screen.findByText("Bảo trì")).toBeInTheDocument();
    expect(screen.queryByText("Tính năng mới")).not.toBeInTheDocument();
    expect(screen.getByText("Còn 1 thông báo khác.")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Đã hiểu: Bảo trì" }));
    expect(await screen.findByText("Tính năng mới")).toBeInTheDocument();
  });
});
