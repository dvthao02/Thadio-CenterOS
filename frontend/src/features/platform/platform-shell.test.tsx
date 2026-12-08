import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { PlatformShell } from "./platform-shell";

const mocks = vi.hoisted(() => ({ usePlatformPermissions: vi.fn() }));

vi.mock("./platform-access", () => mocks);
vi.mock("./command-palette", () => ({ CommandPalette: ({ pages }: { pages: { label: string }[] }) => <p>Tìm nhanh: {pages.map((page) => page.label).join(", ")}</p> }));
vi.mock("@/components/portal-shell", () => ({
  PortalShell: ({ navItems, context }: { navItems: { href: string; label: string }[]; context: React.ReactNode }) => (
    <nav>{context}{navItems.map((item) => <a key={item.href} href={item.href}>{item.label}</a>)}</nav>
  ),
}));

describe("PlatformShell", () => {
  it("menu và tìm nhanh chỉ có trang tài khoản được dùng", () => {
    mocks.usePlatformPermissions.mockReturnValue(["platform.tenant.read", "platform.billing.read"]);
    render(<PlatformShell>nội dung</PlatformShell>);

    expect(screen.getByRole("link", { name: "Thanh toán" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Tài khoản" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Phân quyền" })).not.toBeInTheDocument();
    expect(screen.getByText(/Tìm nhanh:/)).not.toHaveTextContent("Audit Logs");
  });
});
