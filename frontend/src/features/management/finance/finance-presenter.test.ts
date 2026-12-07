import { describe, expect, it } from "vitest";

import { feePolicyTypeDescription, INVOICE_ITEM_TYPE_LABELS, invoiceWarningExplanation, invoiceWarningLabel } from "./finance-presenter";

describe("finance-presenter", () => {
  it("hiển thị loại trọn khóa và gói kèm số buổi", () => {
    expect(feePolicyTypeDescription({ type: "COURSE", sessionsCount: null })).toBe("Trọn khóa");
    expect(feePolicyTypeDescription({ type: "PACKAGE", sessionsCount: 20 })).toBe("Gói/combo · 20 buổi");
  });

  it("đặt nhãn tiếng Việt cho dòng học phí mới", () => {
    expect(INVOICE_ITEM_TYPE_LABELS.COURSE_FEE).toBe("Phí trọn khóa");
    expect(INVOICE_ITEM_TYPE_LABELS.PACKAGE_FEE).toBe("Phí gói/combo");
  });

  it("giải thích cảnh báo vượt số buổi mà không tự suy ra tiền", () => {
    const warning = { code: "PACKAGE_SESSIONS_EXCEEDED", count: 2, message: "backend message" };
    expect(invoiceWarningLabel(warning)).toBe("Vượt số buổi của gói/combo");
    expect(invoiceWarningExplanation(warning)).toContain("không tự tính thêm tiền");
  });
});
