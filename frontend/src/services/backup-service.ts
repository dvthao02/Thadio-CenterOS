import { apiRequest } from "@/lib/api-client";
import type { BackupOverview, BackupRun } from "@/types/backup";

export function listBackups(page = 0, size = 20): Promise<BackupOverview> {
  return apiRequest(`/api/v1/platform/backups?page=${page}&size=${size}`);
}

export function requestBackup(): Promise<BackupRun> {
  return apiRequest("/api/v1/platform/backups", { method: "POST" });
}
