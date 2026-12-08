import type { Metadata } from "next";

import { TenantList } from "@/features/platform/tenant-list";

export const metadata: Metadata = { title: "Trung tâm" };

export default function TenantsPage() { return <TenantList />; }
