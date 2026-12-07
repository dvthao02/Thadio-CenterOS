import { PortalGuard } from "@/components/portal-guard";
import { PortalShell } from "@/components/portal-shell";

export default function PlatformLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PortalShell portalName="Admin Portal" navItems={[{ href: "/platform/tenants", label: "Tổ chức" }]}>
        {children}
      </PortalShell>
    </PortalGuard>
  );
}
