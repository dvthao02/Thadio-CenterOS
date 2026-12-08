export type AuditCategory = "CHANGES" | "SIGN_IN";

export interface AuditEntry {
  id: string;
  occurredAt: string;
  action: string;
  actorUserId: string | null;
  actorName: string | null;
  subjectUserId: string | null;
  subjectName: string | null;
  tenantId: string | null;
  tenantName: string | null;
  oldValue: string | null;
  newValue: string | null;
  reason: string | null;
  traceId: string | null;
}

export interface AuditQuery {
  category?: AuditCategory | "";
  action?: string;
  userId?: string;
  tenantId?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}
