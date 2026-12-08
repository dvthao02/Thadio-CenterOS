import { PortalGuard } from "@/components/portal-guard";
import { PortalShell, type PortalNavItem } from "@/components/portal-shell";
import { ToastProvider } from "@/components/ui/toast";
import { CommandPalette } from "@/features/platform/command-palette";
import { PlatformAccessGate } from "@/features/platform/platform-access";

const NAV: PortalNavItem[] = [
  { href: "/platform", label: "Tổng quan", icon: "grid" },
  { href: "/platform/tenants", label: "Trung tâm", icon: "building", group: "Kinh doanh" },
  { href: "/platform/plans", label: "Gói dịch vụ", icon: "box", group: "Kinh doanh" },
  { href: "/platform/subscriptions", label: "Đăng ký gói", icon: "wallet", group: "Kinh doanh" },
  { href: "/platform/payments", label: "Thanh toán", icon: "invoice", group: "Kinh doanh" },
  { href: "/platform/revenue", label: "Doanh thu", icon: "chart", group: "Kinh doanh" },
  { href: "/platform/accounts", label: "Tài khoản", icon: "users", group: "Quản trị" },
  { href: "/platform/roles", label: "Phân quyền", icon: "shield", group: "Quản trị" },
  { href: "/platform/support", label: "Hỗ trợ", icon: "help", group: "Quản trị" },
  { href: "/platform/announcements", label: "Thông báo", icon: "bell", group: "Quản trị" },
  { href: "/platform/system", label: "System Health", icon: "pulse", group: "Hệ thống" },
  { href: "/platform/errors", label: "Developer Console", icon: "bug", group: "Hệ thống" },
  { href: "/platform/database", label: "Database", icon: "database", group: "Hệ thống" },
  { href: "/platform/backup", label: "Backup", icon: "archive", group: "Hệ thống" },
  { href: "/platform/audit", label: "Audit Logs", icon: "log", group: "Hệ thống" },
  { href: "/platform/settings", label: "Cài đặt", icon: "gear", group: "Hệ thống" },
];

export default function PlatformLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PlatformAccessGate>
        <PortalShell
          portalName="Admin Portal"
          roleLabel="Quản trị platform"
          context={<CommandPalette pages={NAV.map(({ href, label }) => ({ href, label }))} />}
          navItems={NAV}
          collapsedGroups={["Hệ thống"]}
        >
          <ToastProvider>{children}</ToastProvider>
        </PortalShell>
      </PlatformAccessGate>
    </PortalGuard>
  );
}
