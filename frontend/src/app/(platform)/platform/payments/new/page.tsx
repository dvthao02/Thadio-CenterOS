import type { Metadata } from "next";

import { RecordPaymentForm } from "@/features/platform/record-payment-form";

export const metadata: Metadata = { title: "Ghi thu" };

export default async function NewPaymentPage({ searchParams }: { searchParams: Promise<{ tenant?: string }> }) {
  const { tenant } = await searchParams;
  return <RecordPaymentForm key={tenant ?? ""} tenantId={tenant} />;
}
