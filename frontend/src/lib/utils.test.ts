import { describe, expect, it } from "vitest";

import { formatVndAmount } from "./utils";

describe("formatVndAmount", () => {
  it("định dạng chuỗi số nguyên VND mà không chuyển qua number", () => {
    expect(formatVndAmount("12345678901234567890")).toBe("12.345.678.901.234.567.890 ₫");
    expect(formatVndAmount("-150000.00")).toBe("-150.000 ₫");
  });
});
