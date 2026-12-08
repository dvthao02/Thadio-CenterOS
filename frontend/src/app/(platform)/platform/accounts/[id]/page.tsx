import type { Metadata } from "next";

import { AccountDetailView } from "@/features/platform/account-detail-view";

export const metadata: Metadata = { title: "Chi tiết tài khoản" };

export default async function AccountDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <AccountDetailView id={id} />;
}
