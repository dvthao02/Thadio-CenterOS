import type { Metadata } from "next";

import { TenantDetailView } from "@/features/platform/tenant-detail-view";

export const metadata: Metadata = { title: "Chi tiết trung tâm" };

export default async function TenantDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <TenantDetailView id={id} />;
}
