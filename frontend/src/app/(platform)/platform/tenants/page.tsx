import type { Metadata } from "next";

import { TenantList } from "@/features/platform/tenant-list";

export const metadata: Metadata = { title: "Tổ chức" };

export default function TenantsPage() { return <TenantList />; }
