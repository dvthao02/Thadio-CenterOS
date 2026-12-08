import type { Metadata } from "next";

import { BillingSettings } from "@/features/platform/billing-settings";

export const metadata: Metadata = { title: "Cài đặt" };

export default function SettingsPage() {
  return <BillingSettings />;
}
