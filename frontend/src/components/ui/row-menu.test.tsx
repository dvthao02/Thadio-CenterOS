import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import { formatPhone, formatTimeRange } from "@/lib/utils";

import { PortalShell } from "../portal-shell";
import { RowMenu } from "./row-menu";

const route = vi.hoisted(() => ({ pathname: "/platform" }));

vi.mock("next/navigation", () => ({ usePathname: () => route.pathname, useRouter: () => ({ replace: vi.fn() }) }));

describe("RowMenu", () => {
  it("mở menu, chọn việc rồi đóng; Esc cũng đóng", async () => {
    const user = userEvent.setup();
    const onSelect = vi.fn();
    render(<RowMenu label="Thao tác khác: Lớp mẫu" items={[{ label: "Nhắc phí", onSelect }, false, { label: "Xem chi tiết", href: "/x" }]} />);

    expect(screen.queryByRole("button", { name: "Nhắc phí" })).not.toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thao tác khác: Lớp mẫu" }));
    expect(screen.getByRole("link", { name: "Xem chi tiết" })).toHaveAttribute("href", "/x");
    await user.click(screen.getByRole("button", { name: "Nhắc phí" }));
    expect(onSelect).toHaveBeenCalledOnce();
    expect(screen.queryByRole("button", { name: "Nhắc phí" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Thao tác khác: Lớp mẫu" }));
    await user.keyboard("{Escape}");
    expect(screen.queryByRole("link", { name: "Xem chi tiết" })).not.toBeInTheDocument();
  });

  it("không có việc nào thì không hiện nút", () => {
    render(<RowMenu label="Thao tác khác" items={[false, null]} />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});

describe("thanh bên", () => {
  it("nhóm mở sẵn, chỉ đóng khi người dùng bấm và không tự đổi khi chuyển trang", async () => {
    const user = userEvent.setup();
    const shell = () => (
      <PortalShell portalName="Admin Portal" navItems={[
        { href: "/platform", label: "Tổng quan", icon: "grid" },
        { href: "/platform/backup", label: "Backup", icon: "archive", group: "Hệ thống" },
      ]}>
        <p>nội dung</p>
      </PortalShell>
    );
    const view = render(shell());
    const toggle = screen.getByRole("button", { name: "Hệ thống" });

    expect(screen.getByRole("link", { name: "Backup" })).toBeInTheDocument();
    route.pathname = "/platform/backup";
    view.rerender(shell());
    expect(screen.getByRole("link", { name: "Backup" })).toBeInTheDocument();

    await user.click(toggle);
    route.pathname = "/platform";
    view.rerender(shell());
    expect(screen.queryByRole("link", { name: "Backup" })).not.toBeInTheDocument();
    await user.click(toggle);
    expect(screen.getByRole("link", { name: "Backup" })).toBeInTheDocument();
  });
});

describe("định dạng", () => {
  it("giờ bỏ giây, số +84 hiện dạng trong nước", () => {
    expect(formatTimeRange("18:00:00", "19:30:00")).toBe("18:00–19:30");
    expect(formatPhone("+84901234567")).toBe("0901234567");
    expect(formatPhone("0905 111 222")).toBe("0905 111 222");
  });
});
