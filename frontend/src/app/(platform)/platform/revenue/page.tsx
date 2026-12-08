import type { Metadata } from "next";

import { RevenueReport } from "@/features/platform/revenue-report";

export const metadata: Metadata = { title: "Doanh thu" };

export default function RevenuePage() {
  return <RevenueReport />;
}
