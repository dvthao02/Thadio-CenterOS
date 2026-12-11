import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { PortalShell } from "./portal-shell";

vi.mock("next/navigation", () => ({ usePathname: () => "/manage", useRouter: () => ({ replace: vi.fn() }) }));

describe("PortalShell mobile menu", () => {
  it("đưa focus vào menu, khóa nội dung và trả focus khi đóng", async () => {
    const user = userEvent.setup();
    const { container } = render(
      <PortalShell portalName="Trung tâm" navItems={[{ href: "/manage", label: "Tổng quan", icon: "home", group: "Công việc" }]}>
        <button type="button">Nút trong nội dung</button>
      </PortalShell>,
    );
    const opener = screen.getByRole("button", { name: "Mở menu" });
    await user.click(opener);

    const dialog = screen.getByRole("dialog", { name: "Menu Trung tâm" });
    const close = within(dialog).getByRole("button", { name: "Đóng menu" });
    await waitFor(() => expect(close).toHaveFocus());
    expect(dialog).toHaveAttribute("aria-modal", "true");
    expect((container.querySelector(".ui-shell__column") as HTMLElement).inert).toBe(true);

    await user.keyboard("{Escape}");
    expect(screen.queryByRole("dialog", { name: "Menu Trung tâm" })).not.toBeInTheDocument();
    expect((container.querySelector(".ui-shell__column") as HTMLElement).inert).toBe(false);
    expect(opener).toHaveFocus();
  });
});
