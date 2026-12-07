import type { Metadata } from "next";

import { PortalGuard } from "@/components/portal-guard";
import { OrganizationPicker } from "@/features/auth/organization-picker";

export const metadata: Metadata = { title: "Chọn tổ chức" };

export default function SelectOrganizationPage() {
  return (
    <PortalGuard>
      <h1 className="text-3xl font-black tracking-tight">Chọn tổ chức</h1>
      <p className="mt-2 text-slate-600">Chọn nơi bạn muốn làm việc trong phiên này.</p>
      <div className="mt-6">
        <OrganizationPicker />
      </div>
    </PortalGuard>
  );
}
