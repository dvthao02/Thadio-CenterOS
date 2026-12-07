import { describe, expect, it } from "vitest";

import { formatReportMonth, validateReportDateRange } from "./report-presenter";

describe("report-presenter", () => {
  it("chấp nhận khoảng hợp lệ, kể cả đúng 366 ngày", () => {
    expect(validateReportDateRange("2026-01-01", "2026-01-31")).toBeUndefined();
    expect(validateReportDateRange("2026-03-05", "2026-03-05")).toBeUndefined();
    expect(validateReportDateRange("2025-12-01", "2026-12-01")).toBeUndefined();
  });

  it("từ chối ngày thiếu, sai định dạng, không tồn tại, ngược và quá 366 ngày", () => {
    expect(validateReportDateRange("", "2026-01-31")).toMatch(/đầy đủ/);
    expect(validateReportDateRange("2026-02-30", "2026-03-01")).toMatch(/đầy đủ/);
    expect(validateReportDateRange("2026-02-01", "2026-01-31")).toMatch(/trước hoặc bằng/);
    expect(validateReportDateRange("2025-12-01", "2026-12-02")).toMatch(/366/);
  });

  it("đổi YYYY-MM thành nhãn tiếng Việt và giữ nguyên giá trị lạ", () => {
    expect(formatReportMonth("2026-03")).toBe("Tháng 3/2026");
    expect(formatReportMonth("TOTAL")).toBe("TOTAL");
  });
});
