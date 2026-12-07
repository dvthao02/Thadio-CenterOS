import { beforeEach, describe, expect, it, vi } from "vitest";

import { PLATFORM_MFA_REQUIRED_EVENT, apiRequest } from "./api-client";

describe("apiRequest", () => {
  beforeEach(() => {
    vi.unstubAllGlobals();
  });

  it("lấy CSRF và gửi đúng header trước request ghi", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (input === "/api/v1/auth/csrf") {
        document.cookie = "XSRF-TOKEN=token%2Fgia; path=/";
        return new Response(null, { status: 204 });
      }
      const headers = new Headers(init?.headers);
      expect(headers.get("X-XSRF-TOKEN")).toBe("token/gia");
      expect(init?.credentials).toBe("include");
      expect(init?.body).toBe(JSON.stringify({ name: "Lớp minh họa" }));
      return Response.json({ id: "tenant-1" });
    });
    vi.stubGlobal("fetch", fetchMock);

    await expect(apiRequest("/api/v1/platform/tenants", { method: "POST", body: { name: "Lớp minh họa" } })).resolves.toEqual({ id: "tenant-1" });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("chuyển Problem Details thành ApiError có code và traceId", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        Response.json(
          { title: "Unauthorized", status: 401, code: "UNAUTHENTICATED", traceId: "trace-demo" },
          { status: 401, headers: { "content-type": "application/problem+json" } },
        ),
      ),
    );

    await expect(apiRequest("/api/v1/auth/me")).rejects.toMatchObject({
      status: 401,
      code: "UNAUTHENTICATED",
      traceId: "trace-demo",
    });
  });

  it("phân biệt lỗi mạng với phản hồi sạch", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("offline")));
    await expect(apiRequest("/api/v1/auth/me")).rejects.toMatchObject({ code: "NETWORK_ERROR" });
  });

  it("gửi nguyên văn nội dung CSV nhưng vẫn kèm CSRF", async () => {
    const csv = "Họ và tên;Ngày sinh\nHọc viên mẫu;2015-05-01";
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (input === "/api/v1/auth/csrf") {
        document.cookie = "XSRF-TOKEN=csv-token; path=/";
        return new Response(null, { status: 204 });
      }
      const headers = new Headers(init?.headers);
      expect(headers.get("Content-Type")).toBe("text/csv; charset=UTF-8");
      expect(headers.get("X-XSRF-TOKEN")).toBe("csv-token");
      expect(init?.body).toBe(csv);
      return Response.json({ committed: false, totalRows: 1 });
    });
    vi.stubGlobal("fetch", fetchMock);

    await apiRequest("/api/v1/tenants/tenant-1/imports/students/preview", {
      method: "POST",
      headers: { "Content-Type": "text/csv; charset=UTF-8" },
      body: csv,
      bodyType: "text",
    });

    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("phát tín hiệu chuyển tới thiết lập MFA khi request platform bị chặn", async () => {
    const listener = vi.fn();
    window.addEventListener(PLATFORM_MFA_REQUIRED_EVENT, listener);
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        Response.json(
          { title: "Forbidden", status: 403, code: "MFA_ENROLLMENT_REQUIRED" },
          { status: 403, headers: { "content-type": "application/problem+json" } },
        ),
      ),
    );

    await expect(apiRequest("/api/v1/platform/tenants")).rejects.toMatchObject({ code: "MFA_ENROLLMENT_REQUIRED" });
    expect(listener).toHaveBeenCalledTimes(1);
    window.removeEventListener(PLATFORM_MFA_REQUIRED_EVENT, listener);
  });
});
