import type { Metadata } from "next";

import { AuditLog } from "@/features/platform/audit-log";

export const metadata: Metadata = { title: "Audit Logs" };

export default async function AuditPage({ searchParams }: { searchParams: Promise<{ userId?: string; tenantId?: string }> }) {
  const { userId, tenantId } = await searchParams;
  return <AuditLog key={`${userId ?? ""}:${tenantId ?? ""}`} userId={userId} tenantId={tenantId} />;
}
