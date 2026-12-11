import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ScheduleScreen } from "./schedule-screen";

const mocks = vi.hoisted(() => ({
  membership: { tenantId: "tenant-1", permissions: ["class.read", "schedule.manage", "attendance.read", "attendance.write"] as string[] },
  classes: vi.fn(),
  calendar: vi.fn(),
  create: vi.fn(),
  generate: vi.fn(),
  update: vi.fn(),
  cancel: vi.fn(),
  toast: vi.fn(),
}));

vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: mocks.membership, isLoading: false }) }));
vi.mock("@/components/ui/toast", () => ({ useToast: () => mocks.toast }));
vi.mock("@/services/class-service", () => ({
  listClasses: mocks.classes,
  listSessionCalendar: mocks.calendar,
  createClassSession: mocks.create,
  generateClassSessions: mocks.generate,
  updateClassSession: mocks.update,
  cancelClassSession: mocks.cancel,
}));

const classroom = { id: "class-1", branchId: "branch-1", name: "Toán 8", subject: "Toán", status: "ACTIVE", startsOn: null, endsOn: null, createdAt: "", updatedAt: "", version: 0 };
const session = { id: "session-1", classId: "class-1", className: "Toán 8", date: "2026-12-09", startTime: "08:00:00", endTime: "09:30:00", startsAt: "2026-12-09T08:00:00+07:00", endsAt: "2026-12-09T09:30:00+07:00", status: "SCHEDULED", note: "Phòng 2", cancelReason: null, createdAt: "", version: 2 };

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((done) => { resolve = done; });
  return { promise, resolve };
}

describe("ScheduleScreen", () => {
  beforeEach(() => {
    mocks.membership.permissions = ["class.read", "schedule.manage", "attendance.read", "attendance.write"];
    mocks.classes.mockReset().mockResolvedValue({ items: [classroom], page: 0, size: 100, totalItems: 1 });
    mocks.calendar.mockReset().mockResolvedValue({ items: [session], page: 0, size: 50, totalItems: 1 });
    mocks.create.mockReset().mockResolvedValue(session);
    mocks.generate.mockReset().mockResolvedValue({ created: 6, skipped: 2 });
    mocks.update.mockReset().mockResolvedValue(session);
    mocks.cancel.mockReset().mockResolvedValue({ ...session, status: "CANCELLED" });
    mocks.toast.mockReset();
  });

  it("hiện lịch tuần, trạng thái và lối vào điểm danh", async () => {
    render(<ScheduleScreen />);
    expect(await screen.findByRole("link", { name: "Điểm danh" })).toBeInTheDocument();
    expect(screen.getByText("08:00–09:30")).toBeInTheDocument();
    expect(screen.getAllByText("Chờ điểm danh")).toHaveLength(2);
    expect(screen.getByRole("link", { name: "Điểm danh" })).toHaveAttribute("href", "/manage/classes/class-1/sessions/session-1/attendance");
    expect(mocks.calendar).toHaveBeenCalledWith("tenant-1", expect.objectContaining({ page: 0, size: 50 }));
  });

  it("tạo lịch lặp và báo rõ số buổi tạo/bỏ qua", async () => {
    const user = userEvent.setup();
    render(<ScheduleScreen />);
    await screen.findByRole("option", { name: "Toán 8" });
    await user.click(screen.getByRole("button", { name: "Tạo lịch lặp" }));
    const dialog = screen.getByRole("dialog", { name: "Tạo lịch học lặp" });
    expect(within(dialog).getByLabelText("Lớp")).toHaveValue("class-1");
    await user.click(within(dialog).getByRole("button", { name: "Tạo lịch" }));
    await waitFor(() => expect(mocks.generate).toHaveBeenCalledWith("tenant-1", "class-1", expect.objectContaining({ weekdays: ["MONDAY", "WEDNESDAY", "FRIDAY"] })));
    expect(mocks.generate.mock.calls[0][2]).not.toHaveProperty("classId");
    expect(mocks.toast).toHaveBeenCalledWith("Đã tạo 6 buổi, bỏ qua 2 buổi trùng.");
  });

  it("ẩn thao tác ghi với người chỉ được xem", async () => {
    mocks.membership.permissions = ["class.read", "attendance.read"];
    render(<ScheduleScreen />);
    await screen.findByRole("link", { name: "Xem điểm danh" });
    expect(screen.queryByRole("button", { name: "Tạo buổi" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Sửa buổi/ })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Xem điểm danh" })).toBeInTheDocument();
  });

  it("phân trang thật thay vì bỏ các buổi phía sau", async () => {
    const user = userEvent.setup();
    mocks.calendar.mockResolvedValue({ items: [session], page: 0, size: 50, totalItems: 51 });
    render(<ScheduleScreen />);
    await screen.findByRole("link", { name: "Điểm danh" });
    await user.click(screen.getByRole("button", { name: "Trang sau" }));
    await waitFor(() => expect(mocks.calendar).toHaveBeenLastCalledWith("tenant-1", expect.objectContaining({ page: 1, size: 50 })));
  });

  it("không để response cũ ghi đè khi đổi bộ lọc nhanh", async () => {
    const user = userEvent.setup();
    const older = deferred<{ items: Array<typeof session>; page: number; size: number; totalItems: number }>();
    const cancelled = { ...session, id: "session-cancelled", status: "CANCELLED" as const, cancelReason: "Mưa lớn" };
    const newer = deferred<{ items: Array<typeof cancelled>; page: number; size: number; totalItems: number }>();
    mocks.calendar.mockReset().mockReturnValueOnce(older.promise).mockReturnValueOnce(newer.promise);

    render(<ScheduleScreen />);
    await waitFor(() => expect(mocks.calendar).toHaveBeenCalledTimes(1));
    await user.selectOptions(screen.getByLabelText("Lọc theo trạng thái"), "CANCELLED");
    await waitFor(() => expect(mocks.calendar).toHaveBeenCalledTimes(2));
    await act(async () => newer.resolve({ items: [cancelled], page: 0, size: 50, totalItems: 1 }));
    expect(await screen.findByText(/Mưa lớn/)).toBeInTheDocument();
    await act(async () => older.resolve({ items: [session], page: 0, size: 50, totalItems: 1 }));
    expect(screen.getByText(/Mưa lớn/)).toBeInTheDocument();
    expect(screen.queryByText("Phòng 2")).not.toBeInTheDocument();
  });
});
