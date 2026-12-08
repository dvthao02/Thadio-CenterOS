import type { Metadata } from "next";

import { Backups } from "@/features/platform/backups";

export const metadata: Metadata = { title: "Backup" };

export default function BackupPage() {
  return <Backups />;
}
