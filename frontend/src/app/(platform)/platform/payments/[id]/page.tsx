import type { Metadata } from "next";

import { PaymentReceipt } from "@/features/platform/payment-receipt";

export const metadata: Metadata = { title: "Phiếu thu" };

export default async function PaymentReceiptPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <PaymentReceipt id={id} />;
}
