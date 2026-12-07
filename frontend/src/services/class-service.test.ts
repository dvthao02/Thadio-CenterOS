import { beforeEach, describe, expect, it, vi } from "vitest";

import { checkIn, completeAttendance, saveAttendance } from "./class-service";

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
});
