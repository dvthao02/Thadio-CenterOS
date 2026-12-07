import type { Metadata } from "next";

import { CreateTenantForm } from "@/features/platform/create-tenant-form";

export const metadata: Metadata = { title: "Tạo tổ chức" };

export default function NewTenantPage() {
  return <div className="mx-auto max-w-6xl"><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Platform</p><h1 className="mt-2 text-3xl font-black tracking-tight">Tạo tổ chức</h1><p className="mt-2 text-slate-600">Chủ tổ chức phải là tài khoản đang hoạt động.</p><CreateTenantForm /></div>;
}
