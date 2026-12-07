import Link from "next/link";
import type { ReactNode } from "react";

import { Brand } from "./brand";
import { LogoutButton } from "./logout-button";

export interface PortalNavItem {
  href: string;
  label: string;
  isComingSoon?: boolean;
}

export function PortalShell({
  portalName,
  navItems,
  children,
  mobileFirst = false,
}: {
  portalName: string;
  navItems: PortalNavItem[];
  children: ReactNode;
  mobileFirst?: boolean;
}) {
  if (mobileFirst) {
    return (
      <div className="min-h-screen pb-20">
        <header className="sticky top-0 z-10 flex items-center justify-between border-b border-slate-200 bg-white/95 px-4 py-3 backdrop-blur">
          <Brand compact />
          <span className="text-sm font-semibold text-slate-700">{portalName}</span>
          <div className="flex items-center gap-1">
            <Link href="/account/security" className="min-h-11 rounded-lg px-2 py-3 text-xs font-semibold text-slate-700 hover:bg-slate-100" aria-label="Bảo mật tài khoản">
              Bảo mật
            </Link>
            <LogoutButton />
          </div>
        </header>
        <main className="mx-auto max-w-2xl p-4">{children}</main>
        <nav className="fixed inset-x-0 bottom-0 z-10 flex justify-around border-t border-slate-200 bg-white p-2" aria-label={`Điều hướng ${portalName}`}>
          {navItems.map((item) => (
            <Link key={item.href} href={item.href} className="min-h-11 rounded-lg px-4 py-3 text-sm font-semibold text-slate-700 hover:bg-slate-100">
              {item.label}
            </Link>
          ))}
        </nav>
      </div>
    );
  }

  return (
    <div className="min-h-screen md:grid md:grid-cols-[17rem_1fr]">
      <aside className="border-b border-slate-200 bg-white p-4 md:min-h-screen md:border-b-0 md:border-r md:p-6">
        <Brand />
        <p className="mt-6 text-xs font-bold uppercase tracking-widest text-cyan-800">{portalName}</p>
        <nav className="mt-3 flex gap-2 overflow-x-auto md:flex-col" aria-label={`Điều hướng ${portalName}`}>
          {navItems.map((item) => (
            <Link key={item.href} href={item.href} className="flex min-h-11 shrink-0 items-center justify-between rounded-xl px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
              <span>{item.label}</span>
              {item.isComingSoon ? <span className="ml-3 text-[10px] font-bold uppercase text-amber-700">Sắp có</span> : null}
            </Link>
          ))}
        </nav>
        <div className="mt-4 border-t border-slate-200 pt-4 md:mt-8">
          <Link href="/account/security" className="mb-2 flex min-h-11 items-center rounded-xl px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100">
            Bảo mật tài khoản
          </Link>
          <LogoutButton />
        </div>
      </aside>
      <main className="min-w-0 p-4 sm:p-6 lg:p-8">{children}</main>
    </div>
  );
}
