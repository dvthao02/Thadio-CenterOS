import { render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { RoleMatrix } from "./role-matrix";

const mocks = vi.hoisted(() => ({ getRoleMatrix: vi.fn() }));

vi.mock("@/services/role-service", () => mocks);
vi.mock("./platform-access", () => ({ usePlatformPermission: () => true }));

describe("RoleMatrix", () => {
  it("hiện quyền theo từng vai, nhãn tiếng Việt và giữ cả quyền chưa có nhãn", async () => {
    mocks.getRoleMatrix.mockResolvedValue({
      roles: [
        { code: "ACCOUNTANT", scope: "TENANT", dataScope: "ORGANIZATION", permissions: ["payment.record"] },
        { code: "TEACHER", scope: "TENANT", dataScope: "ASSIGNED_CLASSES", permissions: ["attendance.write"] },
        { code: "PLATFORM_ADMIN", scope: "PLATFORM", dataScope: "NONE", permissions: ["platform.audit.read"] },
      ],
      permissions: [
        { code: "attendance.write", scope: "TENANT" },
        { code: "payment.record", scope: "TENANT" },
        { code: "homework.manage", scope: "TENANT" },
        { code: "platform.audit.read", scope: "PLATFORM" },
      ],
    });
    render(<RoleMatrix />);

    const row = (await screen.findByRole("rowheader", { name: "Điểm danh" })).closest("tr")!;
    // Cột: Chủ, Quản lý, Giáo viên, Kế toán, Phụ huynh.
    expect(within(row).getAllByRole("cell").map((cell) => cell.textContent)).toEqual(["Không", "Không", "✓Có", "Không", "Không"]);
    expect(screen.getByText("Lớp được giao")).toBeInTheDocument();
    expect(screen.getByRole("rowheader", { name: "homework.manage" })).toBeInTheDocument();
    expect(screen.getByRole("listitem")).toHaveTextContent("Xem nhật ký");
    expect(screen.queryByRole("rowheader", { name: "platform.audit.read" })).not.toBeInTheDocument();
  });
});
