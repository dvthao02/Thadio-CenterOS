import { PortalGuard } from "@/components/portal-guard";
import { PortalShell } from "@/components/portal-shell";

export default function LearningLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PortalShell
        portalName="Cổng gia đình"
        mobileFirst
        navItems={[
          { href: "/learning", label: "Con của tôi" },
          { href: "/learning/change-password", label: "Đổi mật khẩu" },
        ]}
      >
        {children}
      </PortalShell>
    </PortalGuard>
  );
}
