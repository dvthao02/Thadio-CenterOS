import type { Metadata } from "next";

import { SupportList } from "@/features/platform/support-list";

export const metadata: Metadata = { title: "Hỗ trợ" };

export default function SupportPage() {
  return <SupportList />;
}
