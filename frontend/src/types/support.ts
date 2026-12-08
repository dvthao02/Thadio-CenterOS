export type SupportStatus = "OPEN" | "IN_PROGRESS" | "DONE";

export interface SupportCase {
  id: string;
  tenantId: string;
  tenantName: string;
  title: string;
  status: SupportStatus;
  createdByName: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface SupportNote {
  id: string;
  body: string;
  createdByName: string | null;
  createdAt: string;
}

export interface SupportCaseDetail {
  item: SupportCase;
  notes: SupportNote[];
}
