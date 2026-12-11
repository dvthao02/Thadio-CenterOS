"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect, useRef, useState, type ReactNode } from "react";

import { Brand } from "./brand";
import { useGuardedUser } from "./current-user-context";
import { LogoutButton } from "./logout-button";
import { IconButton, IconLink } from "./ui/button";
import { Icon, type IconName } from "./ui/icon";

export interface PortalNavItem {
  href: string;
  label: string;
  icon: IconName;
  /** Tên nhóm trên thanh bên; các mục cùng nhóm phải đứng liền nhau. */
  group?: string;
}

/** Mục khớp dài nhất thắng: /manage/students/import không làm sáng cả "Học viên". */
export function activeHref(pathname: string, items: Array<{ href: string }>): string | undefined {
  return items
    .map((item) => item.href)
    .filter((href) => pathname === href || pathname.startsWith(`${href}/`))
    .sort((a, b) => b.length - a.length)[0];
}

function initials(name: string): string {
  const words = name.trim().split(/\s+/);
  return `${words[0]?.[0] ?? ""}${words.length > 1 ? words[words.length - 1][0] : ""}`.toUpperCase();
}

function groupItems(items: PortalNavItem[]): Array<{ name: string; items: PortalNavItem[] }> {
  const groups: Array<{ name: string; items: PortalNavItem[] }> = [];
  for (const item of items) {
    const name = item.group ?? "";
    const last = groups[groups.length - 1];
    if (last?.name === name) last.items.push(item);
    else groups.push({ name, items: [item] });
  }
  return groups;
}

function AccountMenu({ roleLabel }: { roleLabel: string }) {
  const user = useGuardedUser();
  const pathname = usePathname();
  const name = user?.displayName || "Tài khoản";
  return (
    // key theo đường dẫn: chuyển trang thì menu đóng lại.
    <details className="ui-account" key={pathname}>
      <summary aria-label={`Tài khoản: ${name}`}>
        <span className="ui-avatar" aria-hidden="true">{initials(name)}</span>
        <span className="ui-account__name"><strong>{name}</strong><small>{roleLabel}</small></span>
        <Icon name="chevron" />
      </summary>
      <div className="ui-account__menu">
        <Link href="/account/security"><Icon name="shield" />Bảo mật tài khoản</Link>
        <LogoutButton />
      </div>
    </details>
  );
}

export function PortalShell({
  portalName,
  navItems,
  children,
  mobileFirst = false,
  roleLabel = portalName,
  context,
  banner,
}: {
  portalName: string;
  navItems: PortalNavItem[];
  children: ReactNode;
  mobileFirst?: boolean;
  roleLabel?: string;
  context?: ReactNode;
  banner?: ReactNode;
}) {
  const pathname = usePathname() ?? "";
  const current = activeHref(pathname, navItems);
  const currentGroup = navItems.find((item) => item.href === current)?.group;
  const [isCollapsed, setIsCollapsed] = useState(false);
  const [isOpen, setIsOpen] = useState(false);
  const [closedGroups, setClosedGroups] = useState<string[]>(["Báo cáo", "Cài đặt"]);
  const menuButtonRef = useRef<HTMLButtonElement>(null);
  const sidebarRef = useRef<HTMLElement>(null);
  const columnRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!isOpen) return;
    const sidebar = sidebarRef.current;
    const column = columnRef.current;
    const opener = menuButtonRef.current;
    if (!sidebar || !column) return;
    column.inert = true;
    const focusable = () => [...sidebar.querySelectorAll<HTMLElement>('button:not(:disabled), a[href], [tabindex]:not([tabindex="-1"])')]
      .filter((element) => !element.hidden && window.getComputedStyle(element).display !== "none");
    (sidebar.querySelector<HTMLElement>(".ui-sidebar__close") ?? focusable()[0])?.focus();
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        setIsOpen(false);
        return;
      }
      if (event.key !== "Tab") return;
      const items = focusable();
      if (items.length === 0) return;
      const first = items[0];
      const last = items[items.length - 1];
      if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
      else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("keydown", handleKeyDown);
      column.inert = false;
      opener?.focus();
    };
  }, [isOpen]);

  if (mobileFirst) {
    return (
      <div className="ui-mobile">
        <header className="ui-mobile__header">
          <Brand compact inverse />
          <span className="text-sm font-semibold">{portalName}</span>
          <div className="flex items-center gap-1">
            <IconLink icon="shield" label="Bảo mật tài khoản" href="/account/security" />
            <LogoutButton iconOnly />
          </div>
        </header>
        <main className="ui-mobile__main">{children}</main>
        <nav className="ui-mobile__nav" aria-label={`Điều hướng ${portalName}`}>
          {navItems.map((item) => (
            <Link key={item.href} href={item.href} aria-current={item.href === current ? "page" : undefined}>
              <Icon name={item.icon} />
              {item.label}
            </Link>
          ))}
        </nav>
      </div>
    );
  }

  return (
    <div className={`ui-shell${isCollapsed ? " ui-shell--collapsed" : ""}${isOpen ? " ui-shell--open" : ""}`}>
      <aside ref={sidebarRef} className="ui-sidebar" role={isOpen ? "dialog" : undefined} aria-modal={isOpen || undefined} aria-label={isOpen ? `Menu ${portalName}` : undefined}>
        <div className="ui-sidebar__brand"><Brand inverse /><IconButton className="ui-sidebar__close" icon="close" label="Đóng menu" onClick={() => setIsOpen(false)} /></div>
        <div className="ui-sidebar__scroll">
          <nav className="ui-nav" aria-label={`Điều hướng ${portalName}`}>
            {groupItems(navItems).map((group) => {
              // Khi thu gọn thanh bên không còn nút mở nhóm nên mọi nhóm đều hiện biểu tượng.
              const isExpanded = isCollapsed || group.name === currentGroup || !closedGroups.includes(group.name);
              return (
                <div className="ui-nav__group" key={group.name}>
                  {group.name ? (
                    <button
                      type="button"
                      className="ui-nav__group-toggle"
                      aria-expanded={isExpanded}
                      onClick={() => setClosedGroups((value) => value.includes(group.name) ? value.filter((name) => name !== group.name) : [...value, group.name])}
                    >
                      {group.name}
                      <Icon name="chevron" />
                    </button>
                  ) : null}
                  {isExpanded
                    ? group.items.map((item) => (
                        <Link key={item.href} href={item.href} className="ui-nav__link" title={item.label} aria-current={item.href === current ? "page" : undefined} onClick={() => setIsOpen(false)}>
                          <Icon name={item.icon} />
                          <span>{item.label}</span>
                        </Link>
                      ))
                    : null}
                </div>
              );
            })}
          </nav>
        </div>
      </aside>
      <button type="button" className="ui-sidebar-toggle" aria-label={isCollapsed ? "Mở rộng thanh bên" : "Thu gọn thanh bên"} onClick={() => setIsCollapsed((value) => !value)}>
        <Icon name="chevron" />
      </button>
      {isOpen ? <button type="button" tabIndex={-1} className="ui-backdrop" aria-label="Đóng menu khi bấm ra ngoài" onClick={() => setIsOpen(false)} /> : null}
      <div ref={columnRef} className="ui-shell__column">
        <header className="ui-topbar">
          <div className="ui-topbar__start">
            <button ref={menuButtonRef} type="button" className="ui-menu-button" aria-label="Mở menu" aria-expanded={isOpen} onClick={() => setIsOpen(true)}>
              <Icon name="menu" />
            </button>
            {context}
          </div>
          <AccountMenu roleLabel={roleLabel} />
        </header>
        <div className="ui-shell__banner">{banner}</div>
        <main className="ui-shell__content">{children}</main>
      </div>
    </div>
  );
}
