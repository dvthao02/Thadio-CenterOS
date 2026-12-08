import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { toLocalDateInput } from "@/lib/utils";

import { ClassList } from "./classes/class-list";
import { Dashboard } from "./dashboard";
import { Payments } from "./finance/payments";
import { Receivables } from "./finance/receivables";
import { StudentList } from "./students/student-list";

const mocks = vi.hoisted(() => ({
  membership: { current: undefined as undefined | { tenantId: string; slug: string; permissions: string[]; roles: string[] } },
  classOverview: vi.fn(), classes: vi.fn(), sessions: vi.fn(), studentOverview: vi.fn(), students: vi.fn(), student: vi.fn(), guardians: vi.fn(),
  receivables: vi.fn(), invoices: vi.fn(), collections: vi.fn(),
}));

vi.mock("@/hooks/use-selected-membership", () => ({ useSelectedMembership: () => ({ membership: mocks.membership.current, isLoading: false }) }));
vi.mock("@/services/class-service", () => ({ listClassOverview: mocks.classOverview, listClasses: mocks.classes, listSessions: mocks.sessions, createClassroom: vi.fn() }));
vi.mock("@/services/student-service", () => ({ listStudentOverview: mocks.studentOverview, listStudents: mocks.students, getStudent: mocks.student, listStudentGuardians: mocks.guardians }));
vi.mock("@/services/finance-service", () => ({ getReceivables: mocks.receivables, listInvoices: mocks.invoices, listPayments: vi.fn().mockResolvedValue({ items: [] }), recordPayment: vi.fn(), voidPayment: vi.fn(), downloadReceivablesCsv: vi.fn() }));
vi.mock("@/services/report-service", () => ({ getCollectionsReport: mocks.collections }));

function as(...permissions: string[]) {
  mocks.membership.current = { tenantId: "tenant-1", slug: "trung-tam-mau", roles: [], permissions };
}

const today = toLocalDateInput(new Date());

describe("Các màn của trung tâm", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.history.replaceState(null, "", "/");
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.classes.mockResolvedValue({ items: [], totalItems: 3 });
    mocks.students.mockResolvedValue({ items: [], totalItems: 12 });
    mocks.sessions.mockResolvedValue({ items: [], totalItems: 0 });
    mocks.invoices.mockResolvedValue({ items: [], totalItems: 0 });
    mocks.collections.mockResolvedValue({ items: [] });
    mocks.receivables.mockResolvedValue({
      items: [{ studentId: "st1", studentName: "Học viên Một", invoiceCount: 1, outstandingTotal: "300000", oldestPeriod: "2026-10" }],
      totalItems: 1, totals: { studentCount: 1, payableTotal: "600000", paidTotal: "300000", outstandingTotal: "300000" },
    });
    mocks.guardians.mockResolvedValue([{ id: "g1", fullName: "Phụ huynh Một", phone: "0903000003", relationship: "MOTHER", isPrimary: true }]);
  });

  it("danh sách lớp cho thấy sĩ số, buổi chưa chốt và nút điểm danh của buổi hôm nay", async () => {
    as("class.read", "attendance.write");
    mocks.classOverview.mockResolvedValue({ totalItems: 1, items: [{
      id: "c1", name: "Toán 6", subject: "Toán", status: "ACTIVE", studentCount: 14, teacherNames: null,
      nextSession: { id: "s1", date: today, startTime: "18:00:00", endTime: "19:30:00" },
      pendingSessionCount: 2, oldestPendingSession: { id: "s0", date: "2026-01-05", startTime: "18:00:00", endTime: "19:30:00" },
    }] });
    render(<ClassList />);

    expect(await screen.findByRole("link", { name: "2 buổi đã qua chưa chốt" })).toHaveAttribute("href", "/manage/classes/c1/sessions/s0/attendance");
    expect(screen.getByRole("link", { name: "Điểm danh" })).toHaveAttribute("href", "/manage/classes/c1/sessions/s1/attendance");
    expect(screen.getByRole("cell", { name: "14" })).toBeInTheDocument();
    expect(screen.getByText(/18:00–19:30/)).toBeInTheDocument();
    expect(screen.queryByRole("columnheader", { name: "Giáo viên" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Tạo lớp" })).not.toBeInTheDocument();
  });

  it("người không có quyền học phí không thấy cột nợ, thẻ còn nợ và nút thu tiền", async () => {
    as("student.read");
    mocks.studentOverview.mockResolvedValue({ page: 0, size: 20, totalItems: 1, items: [
      { id: "st1", fullName: "Học viên Một", birthDate: null, phone: null, status: "ACTIVE", classes: [{ id: "c1", name: "Toán 6" }], guardian: null, outstandingAmount: null },
    ] });
    render(<StudentList />);

    expect(await screen.findByRole("link", { name: "Toán 6" })).toBeInTheDocument();
    expect(screen.queryByRole("tab", { name: "Còn nợ học phí" })).not.toBeInTheDocument();
    expect(screen.queryByRole("columnheader", { name: "Còn nợ" })).not.toBeInTheDocument();
    expect(screen.queryByRole("columnheader", { name: "Phụ huynh" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Thêm học viên" })).not.toBeInTheDocument();
  });

  it("chủ trung tâm lọc được học viên còn nợ và đi thẳng tới thu tiền", async () => {
    const user = userEvent.setup();
    as("student.read", "tuition.read", "guardian.manage", "payment.record");
    mocks.studentOverview.mockResolvedValue({ page: 0, size: 20, totalItems: 1, items: [
      { id: "st1", fullName: "Học viên Một", birthDate: null, phone: null, status: "ACTIVE", classes: [], guardian: { fullName: "Phụ huynh Một", phone: "0903000003", relationship: "MOTHER" }, outstandingAmount: "300000" },
    ] });
    render(<StudentList />);

    expect(await screen.findByRole("link", { name: "Thu tiền" })).toHaveAttribute("href", "/manage/payments?studentId=st1");
    expect(screen.getByRole("link", { name: "0903000003" })).toHaveAttribute("href", "tel:0903000003");
    await user.click(screen.getByRole("tab", { name: "Còn nợ học phí" }));
    await vi.waitFor(() => expect(mocks.studentOverview).toHaveBeenLastCalledWith("tenant-1", expect.objectContaining({ hasDebt: true, status: "" })));
  });

  it("tổng quan nêu việc cần làm và công nợ cho người được xem", async () => {
    as("student.read", "class.read", "attendance.write", "tuition.finalize", "report.read", "payment.record");
    mocks.sessions.mockImplementation((_tenant: string, _from: string, _to: string, status?: string) => Promise.resolve(status
      ? { totalItems: 4, items: [{ id: "s0", classId: "c1", className: "Toán 6", date: "2026-01-05", startTime: "18:00:00", endTime: "19:30:00", status: "SCHEDULED" }] }
      : { totalItems: 0, items: [] }));
    mocks.invoices.mockResolvedValue({ items: [], totalItems: 2 });
    render(<Dashboard />);

    expect(await screen.findByRole("link", { name: /4 buổi đã qua chưa chốt điểm danh/ })).toHaveAttribute("href", "/manage/classes/c1/sessions/s0/attendance");
    expect(screen.getByRole("link", { name: /2 hóa đơn nháp chờ phát hành/ })).toHaveAttribute("href", "/manage/invoices?status=DRAFT");
    expect(screen.getByRole("link", { name: /1 học viên còn nợ học phí/ })).toBeInTheDocument();
    expect(screen.getByText("Chưa ghi nhận khoản thu nào. Biểu đồ sẽ hiện khi có phiếu thu đầu tiên.")).toBeInTheDocument();
  });

  it("tổng quan của giáo viên không gọi và không hiện số liệu tiền", async () => {
    as("student.read", "class.read", "attendance.read", "attendance.write");
    render(<Dashboard />);

    expect(await screen.findByText("Không còn việc tồn đọng.")).toBeInTheDocument();
    expect(mocks.receivables).not.toHaveBeenCalled();
    expect(mocks.collections).not.toHaveBeenCalled();
    expect(screen.queryByText("Còn phải thu")).not.toBeInTheDocument();
  });

  it("nhắc phí hiện phụ huynh, hóa đơn còn nợ và tin nhắn soạn từ số của máy chủ", async () => {
    const user = userEvent.setup();
    as("report.read", "tuition.read", "guardian.manage");
    mocks.invoices.mockResolvedValue({ items: [
      { id: "i1", period: "2026-10", invoiceNumber: "HD-1", total: "600000", outstandingTotal: "300000", paymentStatus: "PARTIAL" },
      { id: "i0", period: "2026-09", invoiceNumber: "HD-0", total: "600000", outstandingTotal: "0", paymentStatus: "PAID" },
    ] });
    render(<Receivables />);

    await user.click(await screen.findByRole("button", { name: "Nhắc phí" }));
    const dialog = await screen.findByRole("dialog");
    const message = await within(dialog).findByLabelText("Tin nhắn soạn sẵn");
    expect((message as HTMLTextAreaElement).value).toContain("- Kỳ 2026-10 (HD-1): 300.000 ₫");
    expect((message as HTMLTextAreaElement).value).toContain("Tổng còn lại: 300.000 ₫.");
    expect((message as HTMLTextAreaElement).value).not.toContain("HD-0");
    expect(within(dialog).getByRole("link", { name: "0903000003" })).toBeInTheDocument();
  });

  it("mở phiếu thu từ nút Thu tiền thì học viên được chọn sẵn", async () => {
    window.history.replaceState(null, "", "/manage/payments?studentId=st1");
    mocks.student.mockResolvedValue({ id: "st1", fullName: "Học viên Một", status: "ACTIVE" });
    render(<Payments />);

    expect(await screen.findByText("Học viên Một")).toBeInTheDocument();
    expect(mocks.invoices).toHaveBeenCalledWith("tenant-1", { studentId: "st1", status: "ISSUED" });
  });
});
