import type { Metadata } from "next";

import { SupportDetail } from "@/features/platform/support-detail";

export const metadata: Metadata = { title: "Yêu cầu hỗ trợ" };

export default async function SupportCasePage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <SupportDetail key={id} id={id} />;
}
