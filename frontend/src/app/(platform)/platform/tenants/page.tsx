import type { Metadata } from "next";

import { TenantList } from "@/features/platform/tenant-list";
import { TENANT_STATUSES } from "@/types/tenant";

export const metadata: Metadata = { title: "Trung tâm" };

export default async function TenantsPage({ searchParams }: { searchParams: Promise<{ status?: string }> }) {
  const { status } = await searchParams;
  const initialStatus = TENANT_STATUSES.find((value) => value === status);
  return <TenantList key={initialStatus ?? ""} initialStatus={initialStatus} />;
}
