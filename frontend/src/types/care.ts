export interface CareNote {
  id: string;
  tenantId: string;
  tenantName: string;
  contactName: string | null;
  contactPhone: string | null;
  body: string;
  followUpOn: string | null;
  doneAt: string | null;
  createdByName: string | null;
  createdAt: string;
}

export interface DueCareNotes {
  items: CareNote[];
  total: number;
}

/** Thứ tự là thứ tự ưu tiên gọi hỏi thăm, trùng với backend. */
export type CustomerStage = "UNREADABLE" | "NOT_SIGNED_IN" | "NO_DATA" | "DORMANT" | "NO_ATTENDANCE" | "NO_INVOICE" | "HEALTHY";

export interface Customer {
  tenantId: string;
  name: string;
  createdAt: string;
  contactName: string | null;
  contactPhone: string | null;
  lastStaffSignInAt: string | null;
  /** Các số đếm null khi không đọc được dữ liệu của trung tâm. */
  activeStudents: number | null;
  activeClasses: number | null;
  completedSessions: number | null;
  issuedInvoices: number | null;
  stage: CustomerStage;
}

export interface Customers {
  items: Customer[];
  isTruncated: boolean;
}

export interface TenantUsage {
  /** null khi trung tâm không hoạt động hoặc không đọc được dữ liệu. */
  activeStudents: number | null;
  studentLimit: number | null;
  planName: string;
  activeMembers: number;
  lastSignInAt: string | null;
}
