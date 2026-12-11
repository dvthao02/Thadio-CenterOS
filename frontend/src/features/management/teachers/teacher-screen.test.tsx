import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { TeacherScreen } from "./teacher-screen";

const mocks = vi.hoisted(() => ({
  membership: { tenantId: "tenant-1", permissions: ["teacher.read", "teacher.manage"] as string[] },
  list: vi.fn(),
  create: vi.fn(),
  update: vi.fn(),
  status: vi.fn(),
  toast: vi.fn(),
}));

vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: mocks.membership, isLoading: false }) }));
vi.mock("@/components/ui/toast", () => ({ useToast: () => mocks.toast }));
vi.mock("@/services/staff-service", () => ({
  listTeacherProfiles: mocks.list,
  createTeacherProfile: mocks.create,
  updateTeacherProfile: mocks.update,
  changeTeacherProfileStatus: mocks.status,
}));

const teacher = { id: "teacher-1", fullName: "Cô Lan", phone: "0901234567", email: "lan@example.com", status: "ACTIVE", version: 3 };

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((done) => { resolve = done; });
  return { promise, resolve };
}

describe("TeacherScreen", () => {
  beforeEach(() => {
    mocks.membership.permissions = ["teacher.read", "teacher.manage"];
    mocks.list.mockReset().mockResolvedValue({ items: [teacher], page: 0, size: 20, totalItems: 1 });
    mocks.create.mockReset().mockResolvedValue(teacher);
    mocks.update.mockReset().mockResolvedValue(teacher);
    mocks.status.mockReset().mockResolvedValue({ ...teacher, status: "ARCHIVED" });
    mocks.toast.mockReset();
  });

  it("đọc danh sách theo trạng thái và phân trang backend", async () => {
    const user = userEvent.setup();
    mocks.list.mockResolvedValue({ items: [teacher], page: 0, size: 20, totalItems: 21 });
    render(<TeacherScreen />);
    expect(await screen.findByText("Cô Lan")).toBeInTheDocument();
    expect(mocks.list).toHaveBeenCalledWith("tenant-1", { status: "ACTIVE", page: 0, size: 20 });
    await user.selectOptions(screen.getByLabelText("Trạng thái"), "");
    await waitFor(() => expect(mocks.list).toHaveBeenCalledWith("tenant-1", { status: "", page: 0, size: 20 }));
    await user.click(screen.getByRole("button", { name: "Trang sau" }));
    await waitFor(() => expect(mocks.list).toHaveBeenLastCalledWith("tenant-1", { status: "", page: 1, size: 20 }));
  });

  it("tạo hồ sơ mới và chuẩn hóa dữ liệu rỗng", async () => {
    const user = userEvent.setup();
    render(<TeacherScreen />);
    await screen.findByText("Cô Lan");
    await user.click(screen.getByRole("button", { name: "Thêm giáo viên" }));
    const dialog = screen.getByRole("dialog", { name: "Thêm giáo viên" });
    await user.type(within(dialog).getByLabelText("Họ tên"), "  Thầy Minh  ");
    await user.type(within(dialog).getByLabelText("Điện thoại"), "0911222333");
    await user.click(within(dialog).getByRole("button", { name: "Lưu hồ sơ" }));
    await waitFor(() => expect(mocks.create).toHaveBeenCalledWith("tenant-1", { fullName: "Thầy Minh", phone: "0911222333", email: undefined }));
  });

  it("sửa hồ sơ luôn gửi optimistic-lock version", async () => {
    const user = userEvent.setup();
    render(<TeacherScreen />);
    await screen.findByText("Cô Lan");
    await user.click(screen.getByRole("button", { name: "Sửa Cô Lan" }));
    const dialog = screen.getByRole("dialog", { name: "Sửa Cô Lan" });
    await user.clear(within(dialog).getByLabelText("Điện thoại"));
    await user.click(within(dialog).getByRole("button", { name: "Lưu hồ sơ" }));
    await waitFor(() => expect(mocks.update).toHaveBeenCalledWith("tenant-1", "teacher-1", { fullName: "Cô Lan", phone: undefined, email: "lan@example.com", version: 3 }));
  });

  it("người chỉ có quyền xem không thấy thao tác ghi", async () => {
    mocks.membership.permissions = ["teacher.read"];
    render(<TeacherScreen />);
    await screen.findByText("Cô Lan");
    expect(screen.queryByRole("button", { name: "Thêm giáo viên" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Sửa Cô Lan" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Lưu trữ Cô Lan" })).not.toBeInTheDocument();
  });

  it("không để response cũ ghi đè khi đổi trạng thái nhanh", async () => {
    const user = userEvent.setup();
    const older = deferred<{ items: Array<typeof teacher>; page: number; size: number; totalItems: number }>();
    const archived = { ...teacher, id: "teacher-2", fullName: "Thầy Minh", status: "ARCHIVED" as const };
    const newer = deferred<{ items: Array<typeof archived>; page: number; size: number; totalItems: number }>();
    mocks.list.mockReset().mockReturnValueOnce(older.promise).mockReturnValueOnce(newer.promise);

    render(<TeacherScreen />);
    await waitFor(() => expect(mocks.list).toHaveBeenCalledTimes(1));
    await user.selectOptions(screen.getByLabelText("Trạng thái"), "ARCHIVED");
    await waitFor(() => expect(mocks.list).toHaveBeenCalledTimes(2));
    await act(async () => newer.resolve({ items: [archived], page: 0, size: 20, totalItems: 1 }));
    expect(await screen.findByText("Thầy Minh")).toBeInTheDocument();
    await act(async () => older.resolve({ items: [teacher], page: 0, size: 20, totalItems: 1 }));
    expect(screen.getByText("Thầy Minh")).toBeInTheDocument();
    expect(screen.queryByText("Cô Lan")).not.toBeInTheDocument();
  });
});
