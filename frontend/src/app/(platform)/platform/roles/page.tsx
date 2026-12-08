import type { Metadata } from "next";

import { RoleMatrix } from "@/features/platform/role-matrix";

export const metadata: Metadata = { title: "Phân quyền" };

export default function RolesPage() {
  return <RoleMatrix />;
}
