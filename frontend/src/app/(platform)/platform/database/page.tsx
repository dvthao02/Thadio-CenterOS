import type { Metadata } from "next";

import { DatabaseStatus } from "@/features/platform/database-status";

export const metadata: Metadata = { title: "Database" };

export default function DatabaseStatusPage() {
  return <DatabaseStatus />;
}
