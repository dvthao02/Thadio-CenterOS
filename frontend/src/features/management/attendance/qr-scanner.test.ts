import { describe, expect, it, vi } from "vitest";

import { createBarcodeDetector, createScanDeduplicator } from "./qr-scanner";

describe("qr-scanner", () => {
  it("chặn cùng mã trong ba giây nhưng nhận mã khác", () => {
    const now = vi.fn().mockReturnValueOnce(1_000).mockReturnValueOnce(2_000).mockReturnValueOnce(2_100).mockReturnValueOnce(5_200);
    const accept = createScanDeduplicator(3_000, now);
    expect(accept("classos:checkin:a")).toBe(true);
    expect(accept("classos:checkin:a")).toBe(false);
    expect(accept("classos:checkin:b")).toBe(true);
    expect(accept("classos:checkin:b")).toBe(true);
  });

  it("khởi tạo BarcodeDetector cho QR khi trình duyệt hỗ trợ", async () => {
    const detect = vi.fn().mockResolvedValue([{ rawValue: "classos:checkin:demo" }]);
    const BarcodeDetector = vi.fn(function MockBarcodeDetector() { return { detect }; });
    const detector = createBarcodeDetector({ BarcodeDetector } as unknown as typeof globalThis);
    expect(BarcodeDetector).toHaveBeenCalledWith({ formats: ["qr_code"] });
    await expect(detector?.detect({})).resolves.toEqual([{ rawValue: "classos:checkin:demo" }]);
  });
});
