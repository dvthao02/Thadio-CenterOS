import type { PageResponse } from "./api";
import type { ProvisionErrorCode, TenantStatus } from "./tenant";

export interface SystemHealth {
  /** null khi worker chưa từng chạy. */
  worker: { startedAt: string; lastSeenAt: string; isAlive: boolean } | null;
  jobs: { pending: number; running: number; failed: number };
  /** Tiến trình API đang trả lời. */
  server: { appVersion: string; startedAt: string; memoryUsedBytes: number; memoryMaxBytes: number; diskFreeBytes: number; diskTotalBytes: number };
  requests: { total: number; clientErrors: number; serverErrors: number; slow: number; p95Millis: number | null };
  pools: { name: string; active: number; idle: number; max: number; waiting: number }[];
  openErrors: number;
  lastBackupAt: string | null;
}

export type ProvisionJobStatus = "PENDING" | "RUNNING" | "SUCCEEDED" | "FAILED";

export interface ProvisionJobItem {
  tenantId: string;
  tenantName: string;
  slug: string;
  tenantStatus: TenantStatus;
  status: ProvisionJobStatus;
  attempts: number;
  errorCode: ProvisionErrorCode | null;
  createdAt: string;
  finishedAt: string | null;
}

export type SchemaState = "CURRENT" | "MISMATCH" | "ERROR" | "UNKNOWN";

export interface SchemaItem {
  tenantId: string;
  tenantName: string;
  slug: string;
  tenantStatus: TenantStatus;
  version: string | null;
  errorCode: ProvisionErrorCode | null;
  checkedAt: string | null;
  state: SchemaState;
}

export interface SchemaOverview {
  latestVersion: string;
  problemCount: number;
  tenants: PageResponse<SchemaItem>;
}
