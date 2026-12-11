import { beforeEach, describe, expect, it, vi } from "vitest";

import { checkIn, completeAttendance, generateClassSessions, listSessionCalendar, saveAttendance, updateClassSession } from "./class-service";

const mocks = vi.hoisted(() => ({ apiRequest: vi.fn() }));
vi.mock("@/lib/api-client", () => ({ apiRequest: mocks.apiRequest }));

describe("class-service", () => {
  beforeEach(() => mocks.apiRequest.mockReset().mockResolvedValue({}));

  it("gửi bảng điểm danh và chốt đúng endpoint", async () => {
    const marks = [{ enrollmentId: "enrollment-fake-1", status: "PRESENT" as const, note: "Đến đúng giờ" }];
    await saveAttendance("tenant-fake", "class-fake", "session-fake", marks);
    expect(mocks.apiRequest).toHaveBeenCalledWith("/api/v1/tenants/tenant-fake/classes/class-fake/sessions/session-fake/attendance", { method: "PUT", body: { marks } });
    await completeAttendance("tenant-fake", "class-fake", "session-fake");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant-fake/classes/class-fake/sessions/session-fake/complete", { method: "POST" });
  });

  it("gửi mã QR hoặc payload tới check-in", async () => {
    await checkIn("tenant-fake", "class-fake", "session-fake", "classos:checkin:abcdef", "LATE");
    expect(mocks.apiRequest).toHaveBeenCalledWith("/api/v1/tenants/tenant-fake/classes/class-fake/sessions/session-fake/check-in", { method: "POST", body: { code: "classos:checkin:abcdef", status: "LATE" } });
  });

  it("đọc lịch có bộ lọc và phân trang, không cắt ngầm sau 100 buổi", async () => {
    await listSessionCalendar("tenant/fake", { from: "2026-12-07", to: "2026-12-13", classId: "class/fake", status: "SCHEDULED", page: 2, size: 50 });
    expect(mocks.apiRequest).toHaveBeenCalledWith("/api/v1/tenants/tenant%2Ffake/sessions?from=2026-12-07&to=2026-12-13&page=2&size=50&classId=class%2Ffake&status=SCHEDULED");
  });

  it("gửi đúng payload tạo lịch lặp và sửa buổi có version", async () => {
    const generated = { fromDate: "2026-12-07", toDate: "2026-12-31", weekdays: ["MONDAY", "WEDNESDAY"], startTime: "18:00", endTime: "19:30" };
    await generateClassSessions("tenant-1", "class-1", generated);
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant-1/classes/class-1/sessions/generate", { method: "POST", body: generated });

    const updated = { date: "2026-12-09", startTime: "18:30", endTime: "20:00", note: "Đổi phòng", version: 4 };
    await updateClassSession("tenant-1", "class-1", "session-1", updated);
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant-1/classes/class-1/sessions/session-1", { method: "PATCH", body: updated });
  });
});
