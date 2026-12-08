import { PortalGuard } from "@/components/portal-guard";
import { PlatformAccessGate } from "@/features/platform/platform-access";
import { PlatformShell } from "@/features/platform/platform-shell";

export default function PlatformLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PlatformAccessGate>
        <PlatformShell>{children}</PlatformShell>
      </PlatformAccessGate>
    </PortalGuard>
  );
}
