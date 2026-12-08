import { describe, expect, it } from "vitest";

import { ApiError, getFriendlyErrorMessage } from "./api-error";

const error = (code: string, detail: string, title: string) => new ApiError({ message: detail, code, problem: { code, detail, title } });

describe("getFriendlyErrorMessage", () => {
  it("giữ lý do cụ thể của máy chủ", () => {
    expect(getFriendlyErrorMessage(error("RESOURCE_CONFLICT", "Học viên đang được ghi danh vào lớp này.", "Dữ liệu xung đột với dữ liệu đã có")))
      .toBe("Học viên đang được ghi danh vào lớp này.");
  });

  it("dùng câu hướng dẫn khi máy chủ chỉ trả tên loại lỗi", () => {
    const title = "Dữ liệu gửi lên không hợp lệ";
    expect(getFriendlyErrorMessage(error("VALIDATION_FAILED", title, title))).toBe("Thông tin chưa hợp lệ. Vui lòng kiểm tra các trường đã nhập.");
  });

  it("không lộ chi tiết của máy chủ cho lỗi đăng nhập", () => {
    expect(getFriendlyErrorMessage(error("INVALID_CREDENTIALS", "chi tiết", "tiêu đề"))).toContain("Thông tin đăng nhập chưa đúng");
  });
});
