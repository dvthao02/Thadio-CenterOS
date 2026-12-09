"use client";

import type { ReactNode } from "react";

import { PortalShell, type PortalNavItem } from "@/components/portal-shell";
import { ToastProvider } from "@/components/ui/toast";
import {
  PLATFORM_ACCESS_MANAGE,
  PLATFORM_AUDIT_READ,
  PLATFORM_BACKUP_READ,
  PLATFORM_BILLING_READ,
  PLATFORM_DIAGNOSTICS_READ,
  PLATFORM_SETTINGS_MANAGE,
  PLATFORM_SUPPORT_READ,
  PLATFORM_SYSTEM_READ,
  PLATFORM_TENANT_READ,
  PLATFORM_USER_READ,
} from "@/types/auth";

import { CommandPalette } from "./command-palette";
import { usePlatformPermissions } from "./platform-access";

const NAV: Array<PortalNavItem & { permission: string }> = [
  { href: "/platform", label: "Tổng quan", icon: "grid", permission: PLATFORM_TENANT_READ },
  { href: "/platform/tenants", label: "Trung tâm", icon: "building", group: "Kinh doanh", permission: PLATFORM_TENANT_READ },
  { href: "/platform/registrations", label: "Đăng ký chờ duyệt", icon: "check", group: "Kinh doanh", permission: PLATFORM_TENANT_READ },
  { href: "/platform/customers", label: "Sức khỏe khách hàng", icon: "pulse", group: "Kinh doanh", permission: PLATFORM_TENANT_READ },
  { href: "/platform/plans", label: "Gói dịch vụ", icon: "box", group: "Kinh doanh", permission: PLATFORM_TENANT_READ },
  { href: "/platform/subscriptions", label: "Đăng ký gói", icon: "wallet", group: "Kinh doanh", permission: PLATFORM_TENANT_READ },
  { href: "/platform/renewals", label: "Thu gia hạn", icon: "bank", group: "Kinh doanh", permission: PLATFORM_BILLING_READ },
  { href: "/platform/payments", label: "Thanh toán", icon: "invoice", group: "Kinh doanh", permission: PLATFORM_BILLING_READ },
  { href: "/platform/revenue", label: "Doanh thu", icon: "chart", group: "Kinh doanh", permission: PLATFORM_BILLING_READ },
  { href: "/platform/accounts", label: "Tài khoản", icon: "users", group: "Quản trị", permission: PLATFORM_USER_READ },
  { href: "/platform/roles", label: "Phân quyền", icon: "shield", group: "Quản trị", permission: PLATFORM_ACCESS_MANAGE },
  { href: "/platform/support", label: "Hỗ trợ", icon: "help", group: "Quản trị", permission: PLATFORM_SUPPORT_READ },
  { href: "/platform/announcements", label: "Thông báo", icon: "bell", group: "Quản trị", permission: PLATFORM_SUPPORT_READ },
  { href: "/platform/system", label: "System Health", icon: "pulse", group: "Hệ thống", permission: PLATFORM_SYSTEM_READ },
  { href: "/platform/errors", label: "Developer Console", icon: "bug", group: "Hệ thống", permission: PLATFORM_DIAGNOSTICS_READ },
  { href: "/platform/database", label: "Database", icon: "database", group: "Hệ thống", permission: PLATFORM_SYSTEM_READ },
  { href: "/platform/backup", label: "Backup", icon: "archive", group: "Hệ thống", permission: PLATFORM_BACKUP_READ },
  { href: "/platform/audit", label: "Audit Logs", icon: "log", group: "Hệ thống", permission: PLATFORM_AUDIT_READ },
  { href: "/platform/settings", label: "Cài đặt", icon: "gear", group: "Hệ thống", permission: PLATFORM_SETTINGS_MANAGE },
];

/** Menu và ô tìm nhanh chỉ liệt kê trang mà tài khoản dùng được; backend vẫn kiểm quyền ở mọi request. */
export function PlatformShell({ children }: { children: ReactNode }) {
  const permissions = usePlatformPermissions();
  const items = NAV.filter((item) => permissions.includes(item.permission));
  return (
    <PortalShell
      portalName="Admin Portal"
      roleLabel={permissions.includes(PLATFORM_ACCESS_MANAGE) ? "Quản trị platform" : "Nhân viên ClassOS"}
      context={<CommandPalette pages={items.map(({ href, label }) => ({ href, label }))} />}
      navItems={items}
    >
      <ToastProvider>{children}</ToastProvider>
    </PortalShell>
  );
}
