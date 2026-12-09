import type { Metadata } from "next";

import { RenewalList } from "@/features/platform/renewal-list";

export const metadata: Metadata = { title: "Thu gia hạn" };

export default function RenewalsPage() {
  return <RenewalList />;
}
