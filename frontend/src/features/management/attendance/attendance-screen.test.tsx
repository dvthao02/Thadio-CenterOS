import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import type { AttendanceSheet, AttendanceStatus } from "@/types/management";

import { AttendanceScreen } from "./attendance-screen";

const mocks = vi.hoisted(() => ({ get: vi.fn(), save: vi.fn(), complete: vi.fn(), checkIn: vi.fn(), adjust: vi.fn() }));
vi.mock("@/services/class-service", () => ({ getAttendance: mocks.get, saveAttendance: mocks.save, completeAttendance: mocks.complete, checkIn: mocks.checkIn, adjustAttendance: mocks.adjust }));
vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: { permissions: ["attendance.write"] }, isLoading: false }) }));

function sheet(first: AttendanceStatus | null, second: AttendanceStatus | null, sessionStatus = "SCHEDULED"): AttendanceSheet {
  return {
    classId: "c1", sessionId: "s1", sessionStatus, date: "2026-11-02", startTime: "18:00", endTime: "19:00", totalStudents: 2, markedCount: [first, second].filter(Boolean).length,
    items: [
      { enrollmentId: "e1", studentId: "st1", studentName: "An", status: first, note: null },
      { enrollmentId: "e2", studentId: "st2", studentName: "Bình", status: second, note: null },
    ],
  } as AttendanceSheet;
}

const card = (name: string) => within(screen.getByRole("heading", { name }).closest(".ui-card") as HTMLElement);

describe("AttendanceScreen", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
  });

  it("lưu lựa chọn đang hiển thị trước khi chốt buổi", async () => {
    const user = userEvent.setup();
    mocks.get.mockResolvedValue(sheet("PRESENT", "PRESENT"));
    mocks.save.mockResolvedValue(sheet("ABSENT_UNEXCUSED", "PRESENT"));
    mocks.complete.mockResolvedValue(sheet("ABSENT_UNEXCUSED", "PRESENT", "COMPLETED"));
    render(<AttendanceScreen classId="c1" sessionId="s1" />);
    await screen.findByRole("heading", { name: "An" });

    await user.click(card("An").getByRole("button", { name: "Vắng" }));
    await user.click(screen.getByRole("button", { name: "Chốt buổi" }));
    await user.click(screen.getByRole("button", { name: "Xác nhận chốt" }));

    expect(mocks.save).toHaveBeenCalledWith("tenant-1", "c1", "s1", [
      { enrollmentId: "e1", status: "ABSENT_UNEXCUSED", note: undefined },
      { enrollmentId: "e2", status: "PRESENT", note: undefined },
    ]);
    expect(mocks.save.mock.invocationCallOrder[0]).toBeLessThan(mocks.complete.mock.invocationCallOrder[0]);
    expect(card("An").getByRole("button", { name: "Vắng" })).toHaveAttribute("aria-pressed", "true");
  });

  it("không chốt khi lưu thất bại", async () => {
    const user = userEvent.setup();
    mocks.get.mockResolvedValue(sheet("PRESENT", "PRESENT"));
    mocks.save.mockRejectedValue(new Error("mất mạng"));
    render(<AttendanceScreen classId="c1" sessionId="s1" />);
    await screen.findByRole("heading", { name: "An" });

    await user.click(card("An").getByRole("button", { name: "Vắng" }));
    await user.click(screen.getByRole("button", { name: "Chốt buổi" }));
    await user.click(screen.getByRole("button", { name: "Xác nhận chốt" }));

    expect(mocks.complete).not.toHaveBeenCalled();
    expect(card("An").getByRole("button", { name: "Vắng" })).toHaveAttribute("aria-pressed", "true");
  });

  it("quét thẻ chỉ cập nhật học viên được quét, giữ lựa chọn chưa lưu của người khác", async () => {
    const user = userEvent.setup();
    mocks.get.mockResolvedValue(sheet(null, null));
    mocks.checkIn.mockResolvedValue({ studentId: "st2", studentName: "Bình", enrollmentId: "e2", status: "PRESENT", alreadyMarked: false, markedCount: 1, totalStudents: 2 });
    render(<AttendanceScreen classId="c1" sessionId="s1" />);
    await screen.findByRole("heading", { name: "An" });

    await user.click(card("An").getByRole("button", { name: "Vắng" }));
    await user.type(screen.getByLabelText("Mã thẻ điểm danh"), "abc123");
    await user.click(screen.getByRole("button", { name: "Ghi nhận" }));

    expect(card("An").getByRole("button", { name: "Vắng" })).toHaveAttribute("aria-pressed", "true");
    expect(card("Bình").getByRole("button", { name: "Có mặt" })).toHaveAttribute("aria-pressed", "true");
    expect(mocks.get).toHaveBeenCalledTimes(1);
    expect(screen.getByText("Có thay đổi chưa lưu.")).toBeInTheDocument();
  });
});
