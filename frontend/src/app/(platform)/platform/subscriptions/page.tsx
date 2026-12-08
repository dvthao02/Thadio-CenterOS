import type { Metadata } from "next";

import { SubscriptionList } from "@/features/platform/subscription-list";

export const metadata: Metadata = { title: "Đăng ký gói" };

export default function SubscriptionsPage() { return <SubscriptionList />; }
