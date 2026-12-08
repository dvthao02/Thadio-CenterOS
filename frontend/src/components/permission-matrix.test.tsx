import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { PermissionMatrix, togglePermission } from "./permission-matrix";

const items = [
  { code: "student.read", requires: [] },
  { code: "guardian.read", requires: ["student.read"] },
  { code: "guardian.manage", requires: ["guardian.read"] },
];

describe("togglePermission", () => {
  it("tích quyền sửa thì tích kèm quyền xem, theo cả chuỗi", () => {
    expect([...togglePermission(new Set(), "guardian.manage", true, items)].sort()).toEqual(["guardian.manage", "guardian.read", "student.read"]);
  });

  it("bỏ quyền xem thì bỏ luôn các quyền cần nó", () => {
    const all = new Set(["student.read", "guardian.read", "guardian.manage", "branch.read"]);
    expect([...togglePermission(all, "student.read", false, items)]).toEqual(["branch.read"]);
  });
});

describe("PermissionMatrix", () => {
  it("ô nhóm tích mọi quyền vai được nhận trong nhóm, bỏ qua quyền nền và quyền không cho phép", async () => {
    const onToggle = vi.fn();
    const user = userEvent.setup();
    render(
      <PermissionMatrix
        caption="Bảng thử"
        base="branch.read"
        groups={[{ title: "Học viên", items: [["branch.read", "Xem chi nhánh"], ["student.read", "Xem học viên"], ["guardian.read", "Xem phụ huynh"], ["data.export", "Xuất dữ liệu"]] }]}
        columns={[{ key: "r1", label: "Kế toán", selected: new Set(["branch.read", "student.read"]), allowed: new Set(["student.read", "guardian.read"]) }]}
        onToggle={onToggle}
      />,
    );

    const group = screen.getByRole("checkbox", { name: "Kế toán: cả nhóm Học viên" });
    expect(group).toBePartiallyChecked();
    await user.click(group);
    expect(onToggle.mock.calls).toEqual([["r1", "student.read", true], ["r1", "guardian.read", true]]);
  });
});
