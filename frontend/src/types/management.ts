import type { PageResponse } from "@/types/api";

export type ClassroomStatus = "DRAFT" | "ACTIVE" | "COMPLETED" | "ARCHIVED";
export interface Classroom {
  id: string;
  branchId: string;
  name: string;
  subject: string | null;
  status: ClassroomStatus;
  startsOn: string | null;
  endsOn: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface TeacherAssignment {
  teacherId: string;
  fullName: string;
  status: string;
  assignedAt: string;
  removedAt: string | null;
}

export interface TeacherSummary {
  id: string;
  fullName: string;
  status: string;
}

export type EnrollmentStatus = "ACTIVE" | "ENDED";
export interface Enrollment {
  id: string;
  studentId: string;
  studentName: string;
  classId: string;
  effectiveFrom: string;
  effectiveTo: string | null;
  status: EnrollmentStatus;
  createdAt: string;
  version: number;
}

export type ClassSessionStatus = "SCHEDULED" | "COMPLETED" | "CANCELLED";
export interface ClassSession {
  id: string;
  classId: string;
  className: string;
  date: string;
  startTime: string;
  endTime: string;
  startsAt: string;
  endsAt: string;
  status: ClassSessionStatus;
  note: string | null;
  cancelReason: string | null;
  createdAt: string;
  version: number;
}

export type AttendanceStatus = "PRESENT" | "LATE" | "ABSENT_EXCUSED" | "ABSENT_UNEXCUSED";
export interface AttendanceItem {
  enrollmentId: string;
  studentId: string;
  studentName: string;
  status: AttendanceStatus | null;
  note: string | null;
  markedAt: string | null;
  markedBy: string | null;
}
export interface AttendanceSheet {
  classId: string;
  sessionId: string;
  sessionStatus: ClassSessionStatus;
  date: string;
  startTime: string;
  endTime: string;
  totalStudents: number;
  markedCount: number;
  items: AttendanceItem[];
}
export interface CheckInResult {
  studentId: string;
  studentName: string;
  enrollmentId: string;
  status: "PRESENT" | "LATE";
  alreadyMarked: boolean;
  markedCount: number;
  totalStudents: number;
}

export type FeePolicyType = "PER_SESSION" | "MONTHLY" | "COURSE" | "PACKAGE";
export interface FeePolicy {
  id: string;
  name: string;
  type: FeePolicyType;
  amount: string;
  currency: "VND";
  note: string | null;
  sessionsCount: number | null;
  status: "ACTIVE" | "ARCHIVED";
  createdAt: string;
  updatedAt: string;
  version: number;
}
export interface EnrollmentFeePolicy {
  id: string;
  feePolicyId: string;
  policyName: string;
  policyType: FeePolicyType;
  amount: string;
  currency: "VND";
  effectiveFrom: string;
  effectiveTo: string | null;
}

export type InvoiceStatus = "DRAFT" | "ISSUED" | "VOID";
export type PaymentStatus = "UNPAID" | "PARTIAL" | "PAID";
export interface InvoiceSummary {
  id: string;
  studentId: string;
  studentName: string;
  period: string;
  status: InvoiceStatus;
  currency: "VND";
  total: string;
  invoiceNumber: string | null;
  createdAt: string;
  version: number;
  adjustmentsTotal?: string;
  payableTotal?: string;
  paidTotal?: string;
  outstandingTotal?: string;
  paymentStatus?: PaymentStatus | null;
}
export interface CollectionItem {
  id: string;
  studentId: string;
  studentName: string;
  status: InvoiceStatus;
  version: number;
  invoiceNumber: string | null;
  payableTotal: string;
  outstandingTotal: string;
  paymentStatus: PaymentStatus | null;
  lastNotifiedAt: string | null;
}
export interface Collection {
  period: string;
  periodEnded: boolean;
  items: CollectionItem[];
}
export interface IssueBatchResult {
  issued: number;
  skipped: Array<{ invoiceId: string; studentName: string; reason: string; needsConfirmation: boolean }>;
}
export interface InvoiceWarning {
  code: string;
  enrollmentId?: string;
  className?: string;
  count?: number;
  message: string;
}
export interface InvoiceDetail extends InvoiceSummary {
  issuedAt: string | null;
  updatedAt: string;
  items: Array<{
    id: string;
    type: "SESSION_FEE" | "MONTHLY_FEE" | "COURSE_FEE" | "PACKAGE_FEE" | "ADJUSTMENT";
    enrollmentId: string | null;
    classId: string | null;
    className: string | null;
    feePolicyId: string | null;
    policyName: string | null;
    description: string;
    quantity: string;
    unitAmount: string;
    amount: string;
  }>;
  adjustments: Array<{ id: string; amount: string; reason: string; createdAt: string; createdBy: string }>;
  warnings: InvoiceWarning[];
}

export interface PaymentSummary {
  id: string;
  studentId: string;
  studentName: string;
  amount: string;
  currency: "VND";
  method: "CASH" | "BANK_TRANSFER";
  receivedOn: string;
  status: "RECORDED" | "VOID";
  recordedAt: string;
  version: number;
}
export interface PaymentDetail extends PaymentSummary {
  note: string | null;
  recordedBy: string;
  voidedAt: string | null;
  voidReason: string | null;
  allocations: Array<{ invoiceId: string; invoiceNumber: string; period: string; amount: string }>;
}

export interface ReceivablesReport {
  items: Array<{
    studentId: string;
    studentName: string;
    invoiceCount: number;
    payableTotal: string;
    paidTotal: string;
    outstandingTotal: string;
    oldestPeriod: string;
  }>;
  page: number;
  size: number;
  totalItems: number;
  totals: { studentCount: number; payableTotal: string; paidTotal: string; outstandingTotal: string };
}

export interface CollectionsReportItem {
  month: string;
  paymentCount: number;
  cashAmount: string;
  bankTransferAmount: string;
  totalAmount: string;
}

export interface CollectionsReport {
  from: string;
  to: string;
  items: CollectionsReportItem[];
  totals: CollectionsReportItem;
}

export interface AttendanceReportItem {
  studentId: string;
  studentName: string;
  classId: string;
  className: string;
  present: number;
  late: number;
  absentExcused: number;
  absentUnexcused: number;
  total: number;
}

export type AttendanceReport = PageResponse<AttendanceReportItem>;

export interface BankAccount {
  bankBin: string;
  bankName: string | null;
  accountNumber: string;
  accountName: string;
  updatedAt: string;
}
export interface PaymentQr {
  invoiceId: string;
  invoiceNumber: string;
  amount: string;
  bankBin?: string;
  bankName: string;
  accountNumber: string;
  accountName: string;
  transferNote: string;
  payload: string;
}

export type ClassroomPage = PageResponse<Classroom>;

export interface SessionSlot {
  id: string;
  date: string;
  startTime: string;
  endTime: string;
}

/** Lớp kèm số liệu gộp. `teacherNames` là null khi không có quyền xem giáo viên. */
export interface ClassCard {
  id: string;
  name: string;
  subject: string | null;
  status: ClassroomStatus;
  studentCount: number;
  teacherNames: string[] | null;
  nextSession: SessionSlot | null;
  pendingSessionCount: number;
  oldestPendingSession: SessionSlot | null;
}
