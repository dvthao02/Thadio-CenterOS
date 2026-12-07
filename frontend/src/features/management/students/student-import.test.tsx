import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { StudentImport } from "./student-import";

const previewResult = {
  committed: false,
  totalRows: 2,
  okRows: 1,
  duplicateRows: 0,
  errorRows: 1,
  counts: { students: 1, guardians: 0, guardianLinks: 0, enrollments: 0 },
  ignoredColumns: [],
  rows: [
    { row: 2, status: "OK", fullName: "Học viên mẫu", messages: [], guardian: null, className: null },
    { row: 3, status: "ERROR", fullName: "Dữ liệu lỗi", messages: ["Ngày sinh không hợp lệ"], guardian: null, className: null },
  ],
} as const;

const mocks = vi.hoisted(() => ({ preview: vi.fn(), commit: vi.fn(), download: vi.fn() }));
vi.mock("@/services/student-service", () => ({
  previewStudentImport: mocks.preview,
  commitStudentImport: mocks.commit,
  downloadStudentImportTemplate: mocks.download,
}));

describe("StudentImport", () => {
  beforeEach(() => {
    sessionStorage.setItem("classos.selectedTenantId", "tenant-1");
    mocks.preview.mockReset().mockResolvedValue(previewResult);
    mocks.commit.mockReset().mockResolvedValue({ ...previewResult, committed: true, counts: { ...previewResult.counts, students: 1 } });
    mocks.download.mockReset();
  });

  it("bắt buộc xem trước và xác nhận bỏ qua dòng lỗi trước khi nhập", async () => {
    const user = userEvent.setup();
    render(<StudentImport />);
    const file = new File(["Họ và tên\nHọc viên mẫu"], "hoc-vien.csv", { type: "text/csv" });
    Object.defineProperty(file, "text", { value: vi.fn().mockResolvedValue("Họ và tên\nHọc viên mẫu") });
    await user.upload(screen.getByLabelText("Tệp CSV UTF-8"), file);
    expect(screen.queryByRole("button", { name: "Nhập học viên" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Xem trước dữ liệu" }));
    expect(await screen.findByText("Ngày sinh không hợp lệ")).toBeInTheDocument();
    const commitButton = screen.getByRole("button", { name: "Nhập học viên" });
    expect(commitButton).toBeDisabled();

    await user.click(screen.getByRole("checkbox", { name: /Bỏ qua dòng lỗi/ }));
    expect(commitButton).toBeEnabled();
    await user.click(commitButton);
    expect(mocks.commit).toHaveBeenCalledWith("tenant-1", "Họ và tên\nHọc viên mẫu", true);
    expect(await screen.findByText(/Nhập hoàn tất/)).toBeInTheDocument();
  });
});
