import { describe, expect, it } from "vitest";

import { formatVndAmount, isIntegerVndAmount } from "./utils";

describe("formatVndAmount", () => {
  it("định dạng chuỗi số nguyên VND mà không chuyển qua number", () => {
    expect(formatVndAmount("12345678901234567890")).toBe("12.345.678.901.234.567.890 ₫");
    expect(formatVndAmount("-150000.00")).toBe("-150.000 ₫");
  });
});

describe("isIntegerVndAmount", () => {
  it("chỉ nhận chuỗi số nguyên VND và cho phép dấu khi được yêu cầu", () => {
    expect(isIntegerVndAmount("150000")).toBe(true);
    expect(isIntegerVndAmount("150000.5")).toBe(false);
    expect(isIntegerVndAmount("1e5")).toBe(false);
    expect(isIntegerVndAmount("-50000", { allowNegative: true })).toBe(true);
    expect(isIntegerVndAmount("-50000")).toBe(false);
  });
});
