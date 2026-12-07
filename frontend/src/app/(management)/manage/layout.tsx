import { PortalGuard } from "@/components/portal-guard";
import { PortalShell } from "@/components/portal-shell";

const managementNav = [
  { href: "/manage/students", label: "Học viên" },
  { href: "/manage/students/import", label: "Nhập CSV" },
  { href: "/manage/classes", label: "Lớp", isComingSoon: true },
  { href: "/manage/attendance", label: "Điểm danh", isComingSoon: true },
  { href: "/manage/tuition", label: "Học phí", isComingSoon: true },
];

export default function ManagementLayout({ children }: { children: React.ReactNode }) {
  return (
    <PortalGuard>
      <PortalShell portalName="Management Portal" navItems={managementNav}>
        {children}
      </PortalShell>
    </PortalGuard>
  );
}
