import type { Metadata } from "next";

import { PortalGuard } from "@/components/portal-guard";
import { OrganizationPicker } from "@/features/auth/organization-picker";

export const metadata: Metadata = { title: "Chọn tổ chức" };

export default function SelectOrganizationPage() {
  return (
    <PortalGuard>
      <h1 className="text-2xl">Chọn tổ chức</h1>
      <p className="mt-2 text-muted">Chọn nơi bạn muốn làm việc trong phiên này.</p>
      <div className="mt-6">
        <OrganizationPicker />
      </div>
    </PortalGuard>
  );
}
