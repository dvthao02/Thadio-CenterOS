import { beforeEach, describe, expect, it, vi } from "vitest";

import { commitStudentImport, linkGuardian, previewStudentImport } from "./student-service";

const mocks = vi.hoisted(() => ({ apiRequest: vi.fn(), apiRequestBlob: vi.fn() }));
vi.mock("@/lib/api-client", () => ({ apiRequest: mocks.apiRequest, apiRequestBlob: mocks.apiRequestBlob }));

describe("student-service", () => {
  beforeEach(() => mocks.apiRequest.mockReset().mockResolvedValue({}));

  it("gửi preview/import bằng text/csv và đúng skipInvalid", async () => {
    await previewStudentImport("tenant-1", "csv-content");
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant-1/imports/students/preview", expect.objectContaining({ method: "POST", body: "csv-content", bodyType: "text" }));
    await commitStudentImport("tenant-1", "csv-content", true);
    expect(mocks.apiRequest).toHaveBeenLastCalledWith("/api/v1/tenants/tenant-1/imports/students?skipInvalid=true", expect.objectContaining({ body: "csv-content", bodyType: "text" }));
  });

  it("gửi quan hệ và cờ người giám hộ chính khi liên kết", async () => {
    await linkGuardian("tenant-1", "student-1", "guardian-1", "MOTHER", true);
    expect(mocks.apiRequest).toHaveBeenCalledWith(
      "/api/v1/tenants/tenant-1/students/student-1/guardians/guardian-1",
      { method: "PUT", body: { relationship: "MOTHER", isPrimary: true } },
    );
  });
});
