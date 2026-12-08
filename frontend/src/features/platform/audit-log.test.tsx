import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import type { AuditEntry } from "@/types/audit";

import { AuditLog } from "./audit-log";

const mocks = vi.hoisted(() => ({ listAuditEvents: vi.fn() }));

vi.mock("@/services/audit-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

const failed: AuditEntry = {
  id: "e-1", occurredAt: "2030-01-01T00:00:00Z", action: "user.login_failed", actorUserId: null, actorName: null,
  subjectUserId: "u-1", subjectName: "Cô Lan", tenantId: null, tenantName: null, oldValue: null, newValue: "MFA", reason: null, traceId: null,
};

describe("AuditLog", () => {
  it("mặc định xem thao tác quản trị, đổi nhóm thì gọi lại và hiện nội dung dễ đọc", async () => {
    const user = userEvent.setup();
    mocks.listAuditEvents.mockResolvedValue({ items: [failed], page: 0, size: 20, totalItems: 1 });
    render(<AuditLog />);

    await waitFor(() => expect(mocks.listAuditEvents).toHaveBeenLastCalledWith(expect.objectContaining({ category: "CHANGES", page: 0 })));
    await user.selectOptions(screen.getByLabelText("Nhóm"), "SIGN_IN");

    await waitFor(() => expect(mocks.listAuditEvents).toHaveBeenLastCalledWith(expect.objectContaining({ category: "SIGN_IN" })));
    expect(await screen.findByText("Sai mã hai lớp")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Cô Lan" })).toHaveAttribute("href", "/platform/accounts/u-1");
    expect(screen.getByRole("cell", { name: "Chưa đăng nhập" })).toBeInTheDocument();
  });

  it("không ghi là hệ thống khi người làm không còn trong database", async () => {
    mocks.listAuditEvents.mockResolvedValue({ items: [{ ...failed, action: "user.mfa_enabled", actorUserId: "u-9" }], page: 0, size: 20, totalItems: 1 });
    render(<AuditLog />);

    expect(await screen.findByRole("cell", { name: "Tài khoản không còn" })).toBeInTheDocument();
  });

  it("mở từ một tài khoản thì lọc theo tài khoản đó, gồm cả đăng nhập", async () => {
    mocks.listAuditEvents.mockResolvedValue({ items: [], page: 0, size: 20, totalItems: 0 });
    render(<AuditLog userId="u-1" />);

    await waitFor(() => expect(mocks.listAuditEvents).toHaveBeenLastCalledWith(expect.objectContaining({ category: "", userId: "u-1" })));
    expect(screen.getByRole("link", { name: "Xem tất cả" })).toHaveAttribute("href", "/platform/audit");
  });
});
