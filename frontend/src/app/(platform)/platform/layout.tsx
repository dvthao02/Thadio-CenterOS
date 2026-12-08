import { PortalGuard } from "@/components/portal-guard";
import { PortalShell } from "@/components/portal-shell";

export default function PlatformLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PortalShell
        portalName="Admin Portal"
        roleLabel="Quản trị platform"
        context={<span className="ui-topbar__chip"><span>Admin Portal</span></span>}
        navItems={[
          { href: "/platform", label: "Tổng quan", icon: "home", group: "Vận hành" },
          { href: "/platform/tenants", label: "Tổ chức", icon: "building", group: "Vận hành" },
        ]}
      >
        {children}
      </PortalShell>
    </PortalGuard>
  );
}
