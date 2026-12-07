import { PortalGuard } from "@/components/portal-guard";
import { ManagementShell } from "@/features/management/management-shell";

export default function ManagementLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <ManagementShell>
        {children}
      </ManagementShell>
    </PortalGuard>
  );
}
