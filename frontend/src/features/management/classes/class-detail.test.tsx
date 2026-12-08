import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ClassDetail } from "./class-detail";

const mocks = vi.hoisted(() => ({
  permissions: [] as string[],
  get: vi.fn(), teachers: vi.fn(), enrollments: vi.fn(), sessions: vi.fn(), policies: vi.fn(), allTeachers: vi.fn(), status: vi.fn(),
}));
vi.mock("@/services/class-service", () => ({
  getClassroom: mocks.get, listClassTeachers: mocks.teachers, listClassEnrollments: mocks.enrollments, listClassSessions: mocks.sessions,
  listActiveFeePolicies: mocks.policies, listTeachers: mocks.allTeachers, changeClassroomStatus: mocks.status,
  assignEnrollmentFeePolicy: vi.fn(), assignTeacher: vi.fn(), cancelClassSession: vi.fn(), createClassSession: vi.fn(),
  createEnrollment: vi.fn(), endEnrollment: vi.fn(), removeTeacher: vi.fn(),
}));
vi.mock("@/services/student-service", () => ({ listStudents: vi.fn() }));
// Cùng một đối tượng cho mọi lần vẽ, như hook thật giữ trong state.
const membership = vi.hoisted(() => ({ current: { permissions: [] as string[] } }));
vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: membership.current, isLoading: false }) }));

const classroom = { id: "c1", name: "Toán 9", subject: "Toán", status: "ACTIVE" };

describe("ClassDetail theo quyền", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.get.mockResolvedValue(classroom);
    mocks.teachers.mockResolvedValue([]);
    mocks.enrollments.mockResolvedValue([{ id: "e1", studentId: "st1", studentName: "An", status: "ACTIVE", effectiveFrom: "2026-09-01" }]);
    mocks.sessions.mockResolvedValue({ items: [] });
    mocks.policies.mockResolvedValue({ items: [] });
    mocks.allTeachers.mockResolvedValue({ items: [] });
  });

  it("giáo viên xem được lớp mà không gọi API học phí và danh sách giáo viên", async () => {
    membership.current = { permissions: ["class.read", "student.read", "attendance.read", "attendance.write"] };
    render(<ClassDetail classId="c1" />);

    expect(await screen.findByRole("link", { name: "An" })).toBeInTheDocument();
    expect(mocks.policies).not.toHaveBeenCalled();
    expect(mocks.allTeachers).not.toHaveBeenCalled();
    for (const name of ["Kết thúc ghi danh", "Tạo buổi", "Phân công", "Kết thúc lớp"]) {
      expect(screen.queryByRole("button", { name })).not.toBeInTheDocument();
    }
  });

  it("người quản lý lớp kết thúc lớp với ngày học cuối đã chọn", async () => {
    const user = userEvent.setup();
    membership.current = { permissions: ["class.read", "class.manage", "teacher.read", "enrollment.manage", "schedule.manage"] };
    mocks.status.mockResolvedValue({ ...classroom, status: "COMPLETED" });
    render(<ClassDetail classId="c1" />);

    await user.click(await screen.findByRole("button", { name: "Kết thúc lớp" }));
    await user.type(screen.getByLabelText("Ngày học cuối (để trống là hôm nay)"), "2026-11-30");
    await user.click(screen.getByRole("button", { name: "Xác nhận kết thúc" }));

    expect(mocks.status).toHaveBeenCalledWith("tenant-1", "c1", "COMPLETED", "2026-11-30");
  });
});
