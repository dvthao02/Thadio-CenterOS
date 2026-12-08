export type ErrorSource = "API" | "WORKER" | "WEB";
export type ErrorStatus = "OPEN" | "RESOLVED" | "IGNORED";

export interface ErrorItem {
  id: string;
  source: ErrorSource;
  severity: "ERROR" | "FATAL";
  errorType: string;
  message: string | null;
  location: string | null;
  appVersion: string;
  occurrences: number;
  firstSeenAt: string;
  lastSeenAt: string;
  status: ErrorStatus;
}

export interface ErrorOccurrence {
  occurredAt: string;
  traceId: string | null;
  requestMethod: string | null;
  requestPath: string | null;
  userId: string | null;
  tenantId: string | null;
  tenantName: string | null;
  appVersion: string;
}

export interface ErrorEventDetail {
  item: ErrorItem;
  stackTrace: string | null;
  statusChangedAt: string | null;
  statusChangedByName: string | null;
  recent: ErrorOccurrence[];
}
