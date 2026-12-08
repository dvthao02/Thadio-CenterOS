import type { Metadata } from "next";

import { AccessControl } from "@/features/platform/access-control";

export const metadata: Metadata = { title: "Phân quyền" };

export default function RolesPage() {
  return <AccessControl />;
}
