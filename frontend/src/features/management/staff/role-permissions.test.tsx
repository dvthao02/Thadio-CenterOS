import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import type { CenterRole, CenterRoleTable } from "@/types/role";

import { RolePermissions } from "./role-permissions";

const mocks = vi.hoisted(() => ({ saveSystemRole: vi.fn(), saveCenterRole: vi.fn(), createCenterRole: vi.fn(), deleteCenterRole: vi.fn() }));

vi.mock("@/services/role-service", () => mocks);

const role = (key: string, extra: Partial<CenterRole> = {}): CenterRole => ({
  key, name: null, isSystem: true, isLocked: false, dataScope: "ORGANIZATION", permissions: ["branch.read"], defaultPermissions: ["branch.read"], version: 0, memberCount: 1, ...extra,
});

const items = [
  { code: "student.read", requires: [] },
  { code: "guardian.read", requires: ["student.read"] },
  { code: "payment.read", requires: ["student.read"] },
];

const table: CenterRoleTable = {
  roles: [
    role("OWNER", { isLocked: true, permissions: ["branch.read", "membership.manage", "guardian.read"] }),
    role("TEACHER", { dataScope: "ASSIGNED_CLASSES" }),
    role("ACCOUNTANT"),
  ],
  organizationItems: items,
  assignedClassItems: items.filter((item) => item.code === "student.read"),
};

describe("RolePermissions", () => {
  it("vai Chủ khóa, vai lớp được giao không tích được tiền, kế toán được tích Xem phụ huynh rồi lưu", async () => {
    mocks.saveSystemRole.mockResolvedValue(table);
    const onChanged = vi.fn();
    const user = userEvent.setup();
    render(<RolePermissions tenantId="t-1" table={table} onChanged={onChanged} />);

    expect(screen.getByRole("checkbox", { name: "Chủ sở hữu: Quản lý nhân sự và phân quyền" })).toBeDisabled();
    expect(screen.queryByRole("checkbox", { name: "Giáo viên: Xem phiếu thu" })).not.toBeInTheDocument();
    expect(screen.queryByRole("checkbox", { name: "Kế toán: Quản lý nhân sự và phân quyền" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("checkbox", { name: "Kế toán: Xem phụ huynh" }));
    await user.click(screen.getByRole("button", { name: "Lưu thay đổi" }));
    await user.click(screen.getByRole("button", { name: "Lưu" }));

    await waitFor(() => expect(mocks.saveSystemRole).toHaveBeenCalledWith("t-1", "ACCOUNTANT", ["branch.read", "guardian.read", "student.read"], 0));
    expect(onChanged).toHaveBeenCalledWith(table);
  });
});
