import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ManagementShell } from "./management-shell";

const mocks = vi.hoisted(() => ({
  selected: {
    membership: {
      tenantId: "tenant-1",
      tenantName: "Trung tâm Ánh Dương",
      slug: "anh-duong",
      roles: ["OWNER"],
      permissions: ["class.read", "attendance.read", "student.read", "student.create", "teacher.read", "tuition.read", "report.read", "payment.read", "membership.manage"],
    },
    isLoading: false,
  } as { membership?: Record<string, unknown>; isLoading: boolean },
}));

vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => mocks.selected }));
vi.mock("@/components/portal-shell", () => ({
  PortalShell: ({ navItems, context, children }: { navItems: { href: string; label: string }[]; context: React.ReactNode; children: React.ReactNode }) => <div>{context}<nav>{navItems.map((item) => <a key={item.href} href={item.href}>{item.label}</a>)}</nav>{children}</div>,
}));
vi.mock("./announcements/announcement-banner", () => ({ AnnouncementBanner: () => null }));
vi.mock("./subscription/subscription-banner", () => ({
  useSubscriptionUsage: () => ({ isLoading: false, subscription: { planName: "Trung tâm" } }),
  SubscriptionChip: () => <span>Gói Trung tâm</span>,
  SubscriptionBanner: () => null,
}));

describe("ManagementShell", () => {
  beforeEach(() => { mocks.selected.isLoading = false; });

  it("dùng IA mới, tên trung tâm và lọc theo permission", () => {
    render(<ManagementShell><p>Nội dung</p></ManagementShell>);
    expect(screen.getByRole("link", { name: /Trung tâm Ánh Dương/ })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Lịch học" })).toHaveAttribute("href", "/manage/schedule");
    expect(screen.getByRole("link", { name: "Giáo viên" })).toHaveAttribute("href", "/manage/teachers");
    expect(screen.getByRole("link", { name: "Nhân sự & phân quyền" })).toHaveAttribute("href", "/manage/staff");
    expect(screen.queryByRole("link", { name: "Nhập CSV" })).not.toBeInTheDocument();
    expect(screen.getAllByRole("link", { name: "Báo cáo" })).toHaveLength(1);
  });

  it("không ló toàn bộ menu trong lúc chưa tải xong quyền", () => {
    mocks.selected.isLoading = true;
    render(<ManagementShell><p>Nội dung</p></ManagementShell>);
    expect(screen.queryByRole("link", { name: "Lịch học" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Nhân sự & phân quyền" })).not.toBeInTheDocument();
  });
});
