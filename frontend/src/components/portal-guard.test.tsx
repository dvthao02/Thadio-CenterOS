import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "@/lib/api-error";

import { PortalGuard } from "./portal-guard";

const mocks = vi.hoisted(() => ({
  useCurrentUser: vi.fn(),
  replace: vi.fn(),
}));

vi.mock("@/hooks/use-current-user", () => ({ useCurrentUser: mocks.useCurrentUser }));
vi.mock("next/navigation", () => ({
  usePathname: () => "/manage",
  useRouter: () => ({ replace: mocks.replace }),
}));

describe("PortalGuard", () => {
  beforeEach(() => {
    mocks.replace.mockReset();
    mocks.useCurrentUser.mockReset();
  });

  it("chỉ hiển thị nội dung khi phiên hợp lệ", () => {
    mocks.useCurrentUser.mockReturnValue({ user: { id: "user-1" }, error: undefined, isLoading: false });
    render(<PortalGuard><p>Nội dung riêng tư</p></PortalGuard>);
    expect(screen.getByText("Nội dung riêng tư")).toBeInTheDocument();
  });

  it("đưa người chưa đăng nhập về login và giữ returnTo", async () => {
    mocks.useCurrentUser.mockReturnValue({
      user: null,
      error: new ApiError({ message: "unauthenticated", status: 401, code: "UNAUTHENTICATED" }),
      isLoading: false,
    });
    render(<PortalGuard><p>Không được thấy</p></PortalGuard>);

    await waitFor(() => expect(mocks.replace).toHaveBeenCalledWith("/login?returnTo=%2Fmanage"));
    expect(screen.queryByText("Không được thấy")).not.toBeInTheDocument();
  });
});
