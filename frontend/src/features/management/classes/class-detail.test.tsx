import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ToastProvider } from "@/components/ui/toast";

import { ClassDetail } from "./class-detail";

const mocks = vi.hoisted(() => ({
  permissions: [] as string[],
  get: vi.fn(), teachers: vi.fn(), enrollments: vi.fn(), sessions: vi.fn(), policies: vi.fn(), allTeachers: vi.fn(), status: vi.fn(),
  students: vi.fn(), enroll: vi.fn(), assignments: vi.fn(), update: vi.fn(),
}));
vi.mock("@/services/class-service", () => ({
  getClassroom: mocks.get, listClassTeachers: mocks.teachers, listClassEnrollments: mocks.enrollments, listClassSessions: mocks.sessions,
  listActiveFeePolicies: mocks.policies, listTeachers: mocks.allTeachers, changeClassroomStatus: mocks.status,
  assignEnrollmentFeePolicy: vi.fn(), assignTeacher: vi.fn(), cancelClassSession: vi.fn(), createClassSession: vi.fn(),
  createEnrollment: mocks.enroll, endEnrollment: vi.fn(), removeTeacher: vi.fn(), listEnrollmentFeePolicies: mocks.assignments, updateClassroom: mocks.update,
}));
vi.mock("@/services/student-service", () => ({ listStudents: mocks.students }));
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

  it("mở ngăn học phí thì thấy chính sách đang áp dụng", async () => {
    const user = userEvent.setup();
    membership.current = { permissions: ["class.read", "tuition.read", "tuition.manage"] };
    mocks.assignments.mockResolvedValue([{ id: "a1", feePolicyId: "p1", policyName: "Theo buổi cơ bản", policyType: "PER_SESSION", amount: "100000", currency: "VND", effectiveFrom: "2026-09-01", effectiveTo: null }]);
    render(<ClassDetail classId="c1" />);

    await user.click(await screen.findByRole("button", { name: "Gán học phí" }));

    expect(await screen.findByText("Theo buổi cơ bản")).toBeInTheDocument();
    expect(mocks.assignments).toHaveBeenCalledWith("tenant-1", "c1", "e1");
  });

  it("lớp đã kết thúc không bày nút ghi danh, tạo buổi và tách người đã nghỉ ra riêng", async () => {
    membership.current = { permissions: ["class.read", "class.manage", "enrollment.manage", "schedule.manage"] };
    mocks.get.mockResolvedValue({ ...classroom, status: "COMPLETED" });
    mocks.enrollments.mockResolvedValue([{ id: "e1", studentId: "st1", studentName: "An", status: "ENDED", effectiveFrom: "2026-09-01", effectiveTo: "2026-11-30" }]);
    render(<ClassDetail classId="c1" />);

    expect(await screen.findByText("Chưa có học viên đang ghi danh.")).toBeInTheDocument();
    expect(screen.getByText("Đã kết thúc ghi danh (1)")).toBeInTheDocument();
    expect(screen.getByText("Từ 01/09/2026 đến 30/11/2026")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Ghi danh học viên" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Tạo buổi" })).not.toBeInTheDocument();
  });

  it("sửa tên lớp gửi kèm phiên bản đang xem", async () => {
    const user = userEvent.setup();
    const onRenamed = vi.fn();
    membership.current = { permissions: ["class.read", "class.manage"] };
    mocks.get.mockResolvedValue({ ...classroom, startsOn: "2026-09-01", endsOn: null, version: 3 });
    mocks.update.mockResolvedValue({ ...classroom, name: "Toán 9A", version: 4 });
    render(<ClassDetail classId="c1" onRenamed={onRenamed} />);

    await user.click(await screen.findByRole("button", { name: "Sửa lớp" }));
    await user.clear(screen.getByLabelText("Tên lớp"));
    await user.type(screen.getByLabelText("Tên lớp"), "Toán 9A");
    await user.click(screen.getByRole("button", { name: "Lưu lớp" }));

    expect(mocks.update).toHaveBeenCalledWith("tenant-1", "c1", { name: "Toán 9A", subject: "Toán", startsOn: "2026-09-01", endsOn: undefined, version: 3 });
    expect(onRenamed).toHaveBeenCalledWith("Toán 9A");
  });

  it("ghi danh xong thì báo đã ghi danh ai", async () => {
    const user = userEvent.setup();
    membership.current = { permissions: ["class.read", "enrollment.manage"] };
    mocks.students.mockResolvedValue({ items: [{ id: "st2", fullName: "Bình" }] });
    mocks.enroll.mockResolvedValue({});
    render(<ToastProvider><ClassDetail classId="c1" /></ToastProvider>);

    await user.click(await screen.findByRole("button", { name: "Ghi danh học viên" }));
    await user.type(screen.getByLabelText("Tìm học viên để ghi danh"), "Bình");
    await user.click(screen.getByRole("button", { name: "Tìm" }));
    await user.click(await screen.findByRole("button", { name: "Ghi danh" }));

    expect(await screen.findByText("Đã ghi danh Bình.")).toBeInTheDocument();
  });
});
