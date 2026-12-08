export type RecordStatus = "ACTIVE" | "ARCHIVED";

export interface Student {
  id: string;
  fullName: string;
  birthDate: string | null;
  phone: string | null;
  email: string | null;
  note: string | null;
  status: RecordStatus;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface StudentInput {
  fullName: string;
  birthDate?: string | null;
  phone?: string | null;
  email?: string | null;
  note?: string | null;
}

export type GuardianRelationship = "FATHER" | "MOTHER" | "GRANDPARENT" | "SIBLING" | "RELATIVE" | "OTHER";

export interface Guardian {
  id: string;
  fullName: string;
  phone: string | null;
  email: string | null;
  status: RecordStatus;
  version: number;
}

export interface StudentGuardian extends Guardian {
  guardianId?: string;
  relationship: GuardianRelationship;
  isPrimary: boolean;
  linkStatus?: "ACTIVE" | "REVOKED";
}

export interface GuardianAccount {
  guardianId: string;
  linked: boolean;
  userId: string | null;
  displayName: string | null;
  email: string | null;
  phone: string | null;
  createdAccount: boolean | null;
}

export type ImportRowStatus = "OK" | "DUPLICATE" | "ERROR";
export interface StudentImportResult {
  committed: boolean;
  totalRows: number;
  okRows: number;
  duplicateRows: number;
  errorRows: number;
  counts: { students: number; guardians: number; guardianLinks: number; enrollments: number };
  ignoredColumns: string[];
  rows: Array<{
    row: number;
    status: ImportRowStatus;
    fullName: string;
    messages: string[];
    guardian: "NEW" | "EXISTING" | null;
    className: string | null;
  }>;
}

export interface StudentCheckInCode {
  studentId: string;
  studentName: string;
  code: string;
  payload: string;
}

/** Học viên kèm lớp, người giám hộ chính và số còn phải thu; trường không có quyền xem là null. */
export interface StudentCard {
  id: string;
  fullName: string;
  birthDate: string | null;
  phone: string | null;
  status: RecordStatus;
  classes: Array<{ id: string; name: string }>;
  guardian: { fullName: string; phone: string | null; relationship: GuardianRelationship } | null;
  outstandingAmount: string | null;
}
