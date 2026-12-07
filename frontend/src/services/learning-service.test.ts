import { beforeEach, describe, expect, it, vi } from "vitest";

import { getLearningSchedule, listLearningChildren } from "./learning-service";

const mocks = vi.hoisted(() => ({ apiRequest: vi.fn() }));
vi.mock("@/lib/api-client", () => ({ apiRequest: mocks.apiRequest }));

describe("learning-service", () => {
  beforeEach(() => mocks.apiRequest.mockReset().mockResolvedValue({ items: [] }));

  it("gọi đúng tenant và học viên theo hợp đồng Learning API", async () => {
    await listLearningChildren("tenant 1");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant%201/learning/children");

    await getLearningSchedule("tenant-1", "student/1", "2026-12-07", "2027-01-06");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith(
      "/api/v1/tenants/tenant-1/learning/children/student%2F1/schedule?from=2026-12-07&to=2027-01-06",
    );
  });
});
