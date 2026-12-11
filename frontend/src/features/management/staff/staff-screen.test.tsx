import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { StaffScreen } from "./staff-screen";

const mocks = vi.hoisted(() => ({
  members: vi.fn(), teachers: vi.fn(), add: vi.fn(), createTeacher: vi.fn(), revoke: vi.fn(), roles: vi.fn(), link: vi.fn(), status: vi.fn(), reset: vi.fn(),
}));
vi.mock("@/services/staff-service", () => ({
  listStaffMembers: mocks.members, listTeacherProfiles: mocks.teachers, addStaffMember: mocks.add, createTeacherProfile: mocks.createTeacher,
  revokeStaffMember: mocks.revoke, updateStaffMemberRoles: mocks.roles, updateStaffMemberTeacher: mocks.link, changeTeacherProfileStatus: mocks.status,
  issueMemberPasswordLink: mocks.reset,
}));
vi.mock("@/hooks/use-selected-membership", () => ({
  useSelectedMembership: () => ({ membership: { tenantId: "tenant-1", permissions: ["membership.manage", "teacher.read", "teacher.manage"] }, isLoading: false }),
}));

describe("StaffScreen", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    Object.values(mocks).forEach((mock) => mock.mockReset());
    mocks.members.mockResolvedValue([{ userId: "u1", displayName: "Cô Lan", email: "lan@example.com", phone: null, status: "ACTIVE", roles: ["OWNER"], customRoles: [], teacherId: null, teacherName: null }]);
    mocks.teachers.mockResolvedValue({ items: [], page: 0, size: 100, totalItems: 0 });
    mocks.add.mockResolvedValue({});
    mocks.createTeacher.mockResolvedValue({ id: "t-new" });
  });

  it("hiển thị thành viên với nhãn vai trò tiếng Việt", async () => {
    render(<StaffScreen />);
    expect(await screen.findByText("Cô Lan")).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Chủ sở hữu" })).toBeInTheDocument();
  });

  it("cấp lại mật khẩu cho nhân sự: nhập lại mật khẩu của mình rồi mới có link; chủ sở hữu không có nút này", async () => {
    const user = userEvent.setup();
    mocks.members.mockResolvedValue([
      { userId: "u1", displayName: "Cô Lan", email: "lan@example.com", phone: null, status: "ACTIVE", roles: ["OWNER"], customRoles: [], teacherId: null, teacherName: null },
      { userId: "u3", displayName: "Thầy Minh", email: "minh@example.com", phone: null, status: "ACTIVE", roles: ["TEACHER"], customRoles: [], teacherId: null, teacherName: null },
    ]);
    mocks.reset.mockResolvedValue({ token: "tok123", expiresAt: "2026-12-10T10:00:00+07:00" });
    render(<StaffScreen />);

    await screen.findByText("Thầy Minh");
    expect(screen.getAllByRole("button", { name: "Cấp lại mật khẩu" })).toHaveLength(1);
    await user.click(screen.getByRole("button", { name: "Cấp lại mật khẩu" }));
    expect(mocks.reset).not.toHaveBeenCalled();
    await user.type(screen.getByLabelText("Nhập lại mật khẩu của bạn"), "mat-khau-gia-lap");
    await user.click(screen.getByRole("button", { name: "Tạo link" }));

    expect(mocks.reset).toHaveBeenCalledWith("tenant-1", "u3", { password: "mat-khau-gia-lap" });
    expect(await screen.findByLabelText("Link đặt mật khẩu của Thầy Minh")).toHaveValue("http://localhost:3000/activate#token=tok123");
  });

  it("không liệt kê người giám hộ trong danh sách nhân sự", async () => {
    mocks.members.mockResolvedValue([
      { userId: "u1", displayName: "Cô Lan", email: "lan@example.com", phone: null, status: "ACTIVE", roles: ["OWNER"], customRoles: [], teacherId: null, teacherName: null },
      { userId: "u2", displayName: "Mẹ của An", email: "me@example.com", phone: null, status: "ACTIVE", roles: ["GUARDIAN"], customRoles: [], teacherId: null, teacherName: null },
    ]);
    render(<StaffScreen />);
    await screen.findByText("Cô Lan");
    expect(screen.queryByText("Mẹ của An")).not.toBeInTheDocument();
  });

  it("tạo hồ sơ giáo viên mới rồi thêm nhân sự với mật khẩu khởi tạo, và xóa mật khẩu khỏi form sau khi gửi", async () => {
    const user = userEvent.setup();
    render(<StaffScreen />);
    await screen.findByText("Cô Lan");
    await user.click(screen.getByRole("button", { name: "Thêm thành viên" }));
    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "thay.minh@example.com");
    await user.type(screen.getByLabelText("Hoặc tạo hồ sơ mới: họ tên giáo viên"), "Thầy Minh");
    await user.type(screen.getByLabelText("Mật khẩu khởi tạo"), "mat-khau-khoi-tao-1");
    await user.click(screen.getByRole("button", { name: "Thêm nhân sự" }));
    await waitFor(() => expect(mocks.add).toHaveBeenCalled());
    expect(mocks.createTeacher).toHaveBeenCalledWith("tenant-1", { fullName: "Thầy Minh", phone: undefined });
    expect(mocks.add).toHaveBeenCalledWith("tenant-1", {
      identifier: "thay.minh@example.com", roles: ["TEACHER"], teacherId: "t-new", displayName: undefined, initialPassword: "mat-khau-khoi-tao-1",
    });
    // Xong việc thì ngăn đóng; mở lại không còn mật khẩu cũ.
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    await user.click(screen.getByRole("button", { name: "Thêm thành viên" }));
    expect(screen.getByLabelText("Mật khẩu khởi tạo")).toHaveValue("");
  });

  it("báo lỗi thân thiện khi chưa có tài khoản và không gửi mật khẩu", async () => {
    mocks.add.mockRejectedValue(new ApiError({ message: "x", status: 404, code: "RESOURCE_NOT_FOUND" }));
    const user = userEvent.setup();
    render(<StaffScreen />);
    await screen.findByText("Cô Lan");
    await user.click(screen.getByRole("button", { name: "Thêm thành viên" }));
    await user.type(screen.getByLabelText("Email hoặc số điện thoại"), "chua.co@example.com");
    await user.click(screen.getByRole("button", { name: "Thêm nhân sự" }));
    expect(await screen.findByText(/Hãy nhập Mật khẩu khởi tạo/)).toBeInTheDocument();
  });

  it("tải đủ các trang hồ sơ giáo viên để liên kết tài khoản", async () => {
    const firstPage = Array.from({ length: 100 }, (_, index) => ({ id: `t-${index}`, fullName: `Giáo viên ${index}`, phone: null, email: null, status: "ACTIVE", version: 0 }));
    mocks.teachers
      .mockResolvedValueOnce({ items: firstPage, page: 0, size: 100, totalItems: 101 })
      .mockResolvedValueOnce({ items: [{ id: "t-100", fullName: "Giáo viên cuối", phone: null, email: null, status: "ACTIVE", version: 0 }], page: 1, size: 100, totalItems: 101 });

    render(<StaffScreen />);
    await screen.findByText("Cô Lan");
    await waitFor(() => expect(mocks.teachers).toHaveBeenNthCalledWith(1, "tenant-1", { status: "", page: 0, size: 100 }));
    expect(mocks.teachers).toHaveBeenNthCalledWith(2, "tenant-1", { status: "", page: 1, size: 100 });
  });
});
