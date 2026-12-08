import type { Metadata } from "next";

import { TenantDetailView } from "@/features/platform/tenant-detail-view";
import { toTenantTab } from "@/features/platform/tenant-tabs";

export const metadata: Metadata = { title: "Chi tiết trung tâm" };

export default async function TenantDetailPage({ params, searchParams }: { params: Promise<{ id: string }>; searchParams: Promise<{ tab?: string }> }) {
  const { id } = await params;
  const { tab } = await searchParams;
  return <TenantDetailView id={id} initialTab={toTenantTab(tab)} />;
}
