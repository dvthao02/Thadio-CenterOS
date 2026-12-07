import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { LearningPortal } from "./learning-portal";

const mocks = vi.hoisted(() => ({ listMemberships: vi.fn(), listLearningChildren: vi.fn() }));
vi.mock("@/services/auth-service", () => ({ listMemberships: mocks.listMemberships }));
vi.mock("@/services/learning-service", () => ({ listLearningChildren: mocks.listLearningChildren }));

describe("LearningPortal", () => {
  beforeEach(() => {
    mocks.listMemberships.mockReset();
    mocks.listLearningChildren.mockReset();
  });

  it("chỉ tự chọn tổ chức có role GUARDIAN", async () => {
    mocks.listMemberships.mockResolvedValue([
      { tenantId: "staff-tenant", slug: "noi-bo", roles: ["OWNER"], permissions: [] },
      { tenantId: "guardian-tenant", slug: "lop-gia-dinh", roles: ["GUARDIAN"], permissions: ["parent.read"] },
    ]);
    mocks.listLearningChildren.mockResolvedValue({ items: [] });
    render(<LearningPortal />);

    expect(await screen.findByText(/Chưa có học viên/)).toBeInTheDocument();
    expect(mocks.listLearningChildren).toHaveBeenCalledWith("guardian-tenant");
    expect(sessionStorage.getItem("classos.selectedTenantId")).toBe("guardian-tenant");
  });
});
