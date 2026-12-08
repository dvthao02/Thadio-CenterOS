import type { Metadata } from "next";

import { SubscriptionList } from "@/features/platform/subscription-list";
import { SUBSCRIPTION_FILTERS } from "@/types/tenant";

export const metadata: Metadata = { title: "Đăng ký gói" };

export default async function SubscriptionsPage({ searchParams }: { searchParams: Promise<{ state?: string }> }) {
  const { state } = await searchParams;
  const initialState = SUBSCRIPTION_FILTERS.find((value) => value === state);
  return <SubscriptionList key={initialState ?? ""} initialState={initialState} />;
}
