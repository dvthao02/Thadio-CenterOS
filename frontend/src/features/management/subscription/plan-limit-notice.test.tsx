import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import { ApiError } from "@/lib/api-error";

import { isPlanLimitError, PlanLimitNotice } from "./plan-limit-notice";

describe("PlanLimitNotice", () => {
  it("nhận diện PLAN_LIMIT_REACHED và hướng dẫn cách xử lý", () => {
    const error = new ApiError({ message: "limit", status: 409, code: "PLAN_LIMIT_REACHED", traceId: "trace-fake" });
    expect(isPlanLimitError(error)).toBe(true);
    render(<PlanLimitNotice error={error} />);
    expect(screen.getByText("Đã đạt giới hạn gói")).toBeInTheDocument();
    expect(screen.getByText(/Lưu trữ bớt học viên hoặc liên hệ nâng cấp/)).toBeInTheDocument();
    expect(screen.getByText("trace-fake")).toBeInTheDocument();
  });
});
