import { PortalGuard } from "@/components/portal-guard";
import { ToastProvider } from "@/components/ui/toast";
import { ManagementShell } from "@/features/management/management-shell";

export default function ManagementLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <ManagementShell>
        <ToastProvider>{children}</ToastProvider>
      </ManagementShell>
    </PortalGuard>
  );
}
