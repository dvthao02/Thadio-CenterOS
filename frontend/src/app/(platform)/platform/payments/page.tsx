import type { Metadata } from "next";

import { PaymentList } from "@/features/platform/payment-list";

export const metadata: Metadata = { title: "Thanh toán" };

export default async function PaymentsPage({ searchParams }: { searchParams: Promise<{ tenant?: string }> }) {
  const { tenant } = await searchParams;
  return <PaymentList key={tenant ?? ""} tenantId={tenant} />;
}
