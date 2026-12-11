import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { ReportHub } from "./report-hub";

const mocks = vi.hoisted(() => ({
  membership: { tenantId: "tenant-1", permissions: ["report.read"] as string[] } as { tenantId: string; permissions: string[] } | undefined,
  isLoading: false,
}));

vi.mock("@/hooks/use-selected-membership", () => ({
  useSelectedMembership: () => ({ membership: mocks.membership, isLoading: mocks.isLoading }),
}));

describe("ReportHub", () => {
  it("hiện các báo cáo khi có quyền", () => {
    mocks.membership = { tenantId: "tenant-1", permissions: ["report.read"] };
    mocks.isLoading = false;
    render(<ReportHub />);
    expect(screen.getByRole("heading", { name: "Báo cáo" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Công nợ học phí/ })).toHaveAttribute("href", "/manage/reports/receivables");
  });

  it("chặn direct URL khi không có quyền báo cáo", () => {
    mocks.membership = { tenantId: "tenant-1", permissions: [] };
    mocks.isLoading = false;
    render(<ReportHub />);
    expect(screen.getByText("Bạn không có quyền xem báo cáo.")).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Công nợ học phí/ })).not.toBeInTheDocument();
  });
});
