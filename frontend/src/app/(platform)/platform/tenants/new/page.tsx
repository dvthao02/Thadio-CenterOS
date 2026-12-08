import type { Metadata } from "next";

import { PageHeader } from "@/components/ui/page-header";
import { CreateTenantForm } from "@/features/platform/create-tenant-form";

export const metadata: Metadata = { title: "Tạo tổ chức" };

export default function NewTenantPage() {
  return <div><PageHeader back={{ href: "/platform/tenants", label: "Danh sách tổ chức" }} title="Tạo tổ chức" meta="Chủ tổ chức phải là tài khoản đang hoạt động" /><CreateTenantForm /></div>;
}
