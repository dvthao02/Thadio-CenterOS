import { PortalGuard } from "@/components/portal-guard";
import { PortalShell } from "@/components/portal-shell";
import { PlatformAccessGate } from "@/features/platform/platform-access";

export default function PlatformLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PlatformAccessGate>
        <PortalShell
          portalName="Admin Portal"
          roleLabel="Quản trị platform"
          context={<span className="ui-topbar__chip"><span>Admin Portal</span></span>}
          navItems={[
            { href: "/platform", label: "Tổng quan", icon: "home", group: "Vận hành" },
            { href: "/platform/tenants", label: "Tổ chức", icon: "building", group: "Vận hành" },
            { href: "/platform/accounts", label: "Tài khoản", icon: "users", group: "Vận hành" },
            { href: "/platform/audit", label: "Nhật ký", icon: "book", group: "Vận hành" },
          ]}
        >
          {children}
        </PortalShell>
      </PlatformAccessGate>
    </PortalGuard>
  );
}
