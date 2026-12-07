import { render } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { PLATFORM_MFA_REQUIRED_EVENT } from "@/lib/api-client";

import { PlatformMfaRedirect } from "./platform-mfa-redirect";

const replace = vi.hoisted(() => vi.fn());
vi.mock("next/navigation", () => ({ useRouter: () => ({ replace }) }));

describe("PlatformMfaRedirect", () => {
  it("chuyển tới trang bảo mật kèm lý do bắt buộc MFA", () => {
    render(<PlatformMfaRedirect />);
    window.dispatchEvent(new CustomEvent(PLATFORM_MFA_REQUIRED_EVENT));
    expect(replace).toHaveBeenCalledWith("/account/security?reason=platform-mfa");
  });
});
