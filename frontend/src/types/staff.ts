export type StaffRole = "OWNER" | "MANAGER" | "TEACHER" | "ACCOUNTANT";
export type StaffStatus = "ACTIVE" | "REVOKED";
export type TeacherStatus = "ACTIVE" | "ARCHIVED";

export interface StaffMember {
  userId: string;
  displayName: string;
  email: string | null;
  phone: string | null;
  status: StaffStatus;
  roles: StaffRole[];
  teacherId: string | null;
  teacherName: string | null;
}

export interface Teacher {
  id: string;
  fullName: string;
  phone: string | null;
  email: string | null;
  status: TeacherStatus;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface TeacherInput {
  fullName: string;
  phone?: string;
  email?: string;
}

export interface AddStaffMemberInput {
  identifier: string;
  roles: StaffRole[];
  teacherId?: string;
  displayName?: string;
  initialPassword?: string;
}
