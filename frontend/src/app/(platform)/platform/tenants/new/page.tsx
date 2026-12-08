import type { Metadata } from "next";

import { PageHeader } from "@/components/ui/page-header";
import { CreateTenantForm } from "@/features/platform/create-tenant-form";

export const metadata: Metadata = { title: "Tạo trung tâm" };

export default function NewTenantPage() {
  return <div><PageHeader back={{ href: "/platform/tenants", label: "Danh sách trung tâm" }} title="Tạo trung tâm" meta="Chủ trung tâm phải là tài khoản đang hoạt động" /><CreateTenantForm /></div>;
}
