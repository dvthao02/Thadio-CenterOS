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

export interface TenantUsage {
  /** null khi trung tâm không hoạt động hoặc không đọc được dữ liệu. */
  activeStudents: number | null;
  studentLimit: number | null;
  planName: string;
  activeMembers: number;
  lastSignInAt: string | null;
}
