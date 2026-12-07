import { describe, expect, it } from "vitest";

import { calculateSubscriptionDaysLeft, studentLimitLabel } from "./subscription-presenter";

describe("subscription-presenter", () => {
  it("tính cả ngày hết hạn là một ngày còn hiệu lực", () => {
    expect(calculateSubscriptionDaysLeft("2026-12-10", "2026-12-07")).toBe(4);
    expect(calculateSubscriptionDaysLeft("2026-12-07", "2026-12-07")).toBe(1);
    expect(calculateSubscriptionDaysLeft("2026-12-06", "2026-12-07")).toBe(0);
  });

  it("hiển thị null là không giới hạn", () => {
    expect(studentLimitLabel(null)).toBe("Không giới hạn");
    expect(studentLimitLabel(300)).toBe("300 học viên");
  });
});
