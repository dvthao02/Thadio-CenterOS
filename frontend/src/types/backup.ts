export interface BackupRun {
  id: string;
  source: "WEB" | "SCRIPT";
  status: "REQUESTED" | "RUNNING" | "SUCCEEDED" | "FAILED";
  requestedByName: string | null;
  requestedAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  fileName: string | null;
  sizeBytes: number | null;
  errorCode: "NOT_CONFIGURED" | "DUMP_FAILED" | "TIMEOUT" | "INTERRUPTED" | null;
  restoreCheckedAt: string | null;
}

export interface BackupOverview {
  items: BackupRun[];
  page: number;
  size: number;
  totalItems: number;
  lastSuccessAt: string | null;
  stale: boolean;
  workerAlive: boolean;
}
