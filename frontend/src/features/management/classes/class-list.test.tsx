import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { ClassList } from "./class-list";

const mocks = vi.hoisted(() => ({ overview: vi.fn(), create: vi.fn() }));
vi.mock("@/services/class-service", () => ({ listClassOverview: mocks.overview, createClassroom: mocks.create }));
vi.mock("./class-detail", () => ({ ClassDetail: ({ classId }: { classId: string }) => <p>Chi tiết {classId}</p> }));
const membership = vi.hoisted(() => ({ current: { permissions: ["class.read", "class.manage"] } }));
vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: membership.current, isLoading: false }) }));

describe("Danh sách lớp", () => {
  it("tạo xong thì mở luôn lớp mới để phân công và ghi danh", async () => {
    const user = userEvent.setup();
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.overview.mockResolvedValue({ items: [], totalItems: 0 });
    mocks.create.mockResolvedValue({ id: "c9", name: "Lý 10" });
    render(<ClassList />);

    await user.click(await screen.findByRole("button", { name: "Tạo lớp" }));
    await user.type(screen.getByLabelText("Tên lớp"), "Lý 10");
    await user.click(screen.getAllByRole("button", { name: "Tạo lớp" })[1]);

    expect(await screen.findByText("Chi tiết c9")).toBeInTheDocument();
  });
});
