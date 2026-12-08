import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";
import { reportClientError, resetReportedClientErrors } from "@/lib/report-client-error";

import { ErrorDetail } from "./error-detail";
import { ErrorList } from "./error-list";

const mocks = vi.hoisted(() => ({
  listErrors: vi.fn(),
  getErrorDetail: vi.fn(),
  changeErrorStatus: vi.fn(),
  apiRequest: vi.fn(),
  usePlatformPermission: vi.fn(),
}));

vi.mock("@/services/diagnostics-service", () => mocks);
vi.mock("@/lib/api-client", () => ({ apiRequest: mocks.apiRequest }));
vi.mock("./platform-access", () => ({ usePlatformPermission: mocks.usePlatformPermission }));

const item = { id: "e-1", source: "API", severity: "ERROR", errorType: "java.lang.IllegalStateException", message: "mất kết nối", location: "com.classos.Probe.run(Probe.java:12)", appVersion: "1.0", occurrences: 3, firstSeenAt: "2030-01-01T00:00:00Z", lastSeenAt: "2030-01-02T00:00:00Z", status: "OPEN" };
const detail = { item, stackTrace: "java.lang.IllegalStateException\n    at com.classos.Probe.run(Probe.java:12)", statusChangedAt: null, statusChangedByName: null, recent: [{ occurredAt: "2030-01-02T00:00:00Z", traceId: "abc", requestMethod: "GET", requestPath: "/api/v1/x", userId: null, tenantId: null, tenantName: null, appVersion: "1.0" }] };

beforeEach(() => {
  vi.clearAllMocks();
  resetReportedClientErrors();
  mocks.usePlatformPermission.mockReturnValue(true);
  mocks.apiRequest.mockResolvedValue(undefined);
});

describe("Developer Console", () => {
  it("mặc định xem lỗi đang mở; dán mã hỗ trợ thì tìm trong mọi trạng thái", async () => {
    mocks.listErrors.mockResolvedValue({ items: [item], page: 0, size: 20, totalItems: 1 });
    const user = userEvent.setup();
    render(<ErrorList />);

    expect(await screen.findByRole("link", { name: "IllegalStateException" })).toHaveAttribute("href", "/platform/errors/e-1");
    expect(mocks.listErrors).toHaveBeenLastCalledWith({ status: "OPEN", source: "", query: "", page: 0 });
    await user.type(screen.getByLabelText(/Tìm \(mã hỗ trợ/), "be0aac6da72c46e6b0685b2804c75435");
    await user.click(screen.getByRole("button", { name: "Tìm" }));

    await waitFor(() => expect(mocks.listErrors).toHaveBeenLastCalledWith({ status: "", source: "", query: "be0aac6da72c46e6b0685b2804c75435", page: 0 }));
  });

  it("chép báo cáo có vị trí mã, chuỗi gọi hàm, mã hỗ trợ và đổi được trạng thái", async () => {
    mocks.getErrorDetail.mockResolvedValue(detail);
    mocks.changeErrorStatus.mockResolvedValue({ ...detail, item: { ...item, status: "RESOLVED" } });
    const user = userEvent.setup();
    const writeText = vi.spyOn(navigator.clipboard, "writeText").mockResolvedValue();
    render(<ErrorDetail id="e-1" />);

    await user.click(await screen.findByRole("button", { name: "Sao chép báo cáo lỗi" }));
    const report = writeText.mock.calls[0][0];
    expect(report).toContain("com.classos.Probe.run(Probe.java:12)");
    expect(report).toContain("## Chuỗi gọi hàm");
    expect(report).toContain("traceId=abc");

    await user.click(screen.getByRole("button", { name: "Đánh dấu đã sửa" }));
    expect(mocks.changeErrorStatus).toHaveBeenCalledWith("e-1", "RESOLVED");
    expect(await screen.findByRole("button", { name: "Mở lại" })).toBeInTheDocument();
  });

  it("không có quyền thì không gọi API", () => {
    mocks.usePlatformPermission.mockReturnValue(false);
    render(<ErrorList />);

    expect(screen.getByText("Tài khoản không có quyền xem lỗi kỹ thuật.")).toBeInTheDocument();
    expect(mocks.listErrors).not.toHaveBeenCalled();
  });
});

describe("báo lỗi giao diện", () => {
  it("gửi một lần cho mỗi lỗi, không gửi lỗi API", () => {
    const failure = new TypeError("x is undefined");
    reportClientError(failure);
    reportClientError(failure);
    reportClientError(new ApiError({ message: "hỏng", status: 500 }));

    expect(mocks.apiRequest).toHaveBeenCalledTimes(1);
    expect(mocks.apiRequest.mock.calls[0][1].body).toMatchObject({ type: "TypeError", message: "x is undefined", path: "/" });
  });
});
