import type { Metadata } from "next";

import { CustomerHealth } from "@/features/platform/customer-health";

export const metadata: Metadata = { title: "Sức khỏe khách hàng" };

export default function CustomersPage() {
  return <CustomerHealth />;
}
