import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { StudentDetail } from "./student-detail";

const mocks = vi.hoisted(() => ({ get: vi.fn(), guardians: vi.fn(), create: vi.fn(), link: vi.fn(), archive: vi.fn() }));
const membership = vi.hoisted(() => ({ current: { permissions: [] as string[] } }));
vi.mock("@/services/student-service", () => ({
  getStudent: mocks.get, listStudentGuardians: mocks.guardians, createGuardian: mocks.create, linkGuardian: mocks.link, changeStudentArchiveStatus: mocks.archive,
  getGuardian: vi.fn(), getGuardianAccount: vi.fn(), grantGuardianAccount: vi.fn(), listGuardians: vi.fn(), revokeGuardianAccount: vi.fn(),
  revokeGuardianLink: vi.fn(), updateGuardian: vi.fn(), updateStudent: vi.fn(),
}));
vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: membership.current, isLoading: false }) }));
vi.mock("./student-check-in-card", () => ({ StudentCheckInCard: () => null }));

const student = { id: "st1", fullName: "Nam", birthDate: null, phone: null, email: null, note: null, status: "ACTIVE", version: 0 };
const manager = { permissions: ["student.read", "student.update", "guardian.read", "guardian.manage"] };

describe("StudentDetail", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.get.mockResolvedValue(student);
    mocks.guardians.mockResolvedValue([]);
  });

  it("giáo viên xem được hồ sơ mà không gọi API người giám hộ", async () => {
    membership.current = { permissions: ["student.read"] };
    render(<StudentDetail studentId="st1" />);

    expect(await screen.findByRole("heading", { name: "Nam" })).toBeInTheDocument();
    expect(mocks.guardians).not.toHaveBeenCalled();
    expect(screen.queryByRole("button", { name: "Sửa hồ sơ" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Lưu trữ" })).not.toBeInTheDocument();
  });

  it("tạo người giám hộ mới rồi liên kết; liên kết lỗi thì bấm lại không tạo trùng", async () => {
    const user = userEvent.setup();
    membership.current = manager;
    mocks.create.mockResolvedValue({ id: "g1" });
    mocks.link.mockRejectedValueOnce(new Error("mất mạng")).mockResolvedValue({});
    render(<StudentDetail studentId="st1" />);

    await user.click(await screen.findByRole("button", { name: "Thêm người giám hộ mới" }));
    await user.type(screen.getByLabelText("Họ tên phụ huynh mới"), "Trần Thị Lan");
    await user.type(screen.getByLabelText("Số điện thoại phụ huynh mới"), "0912345678");
    await user.click(screen.getByRole("button", { name: "Thêm và liên kết" }));
    await user.click(screen.getByRole("button", { name: "Thêm và liên kết" }));

    expect(mocks.create).toHaveBeenCalledTimes(1);
    expect(mocks.create).toHaveBeenCalledWith("tenant-1", { fullName: "Trần Thị Lan", phone: "0912345678", email: undefined });
    expect(mocks.link).toHaveBeenLastCalledWith("tenant-1", "st1", "g1", "MOTHER", false);
  });

  it("lưu trữ hỏi ngày học cuối", async () => {
    const user = userEvent.setup();
    membership.current = manager;
    mocks.archive.mockResolvedValue({ ...student, status: "ARCHIVED" });
    render(<StudentDetail studentId="st1" />);

    await user.click(await screen.findByRole("button", { name: "Lưu trữ" }));
    expect(mocks.archive).not.toHaveBeenCalled();
    await user.type(screen.getByLabelText("Ngày học cuối (để trống là hôm nay)"), "2026-11-10");
    await user.click(screen.getByRole("button", { name: "Xác nhận lưu trữ" }));

    expect(mocks.archive).toHaveBeenCalledWith("tenant-1", "st1", "archive", "2026-11-10");
  });
});
