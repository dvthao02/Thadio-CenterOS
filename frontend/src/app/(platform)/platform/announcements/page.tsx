import type { Metadata } from "next";

import { Announcements } from "@/features/platform/announcements";

export const metadata: Metadata = { title: "Thông báo" };

export default async function AnnouncementsPage({ searchParams }: { searchParams: Promise<{ tenant?: string }> }) {
  const { tenant } = await searchParams;
  return <Announcements key={tenant ?? ""} tenantId={tenant} />;
}
