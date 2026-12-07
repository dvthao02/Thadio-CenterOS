export interface LearningClass {
  classId: string;
  className: string;
  subject: string | null;
  effectiveFrom: string;
  effectiveTo: string | null;
  status: string;
}

export interface LearningChild {
  studentId: string;
  fullName: string;
  birthDate: string | null;
  relationship: string;
  isPrimary: boolean;
  classes: LearningClass[];
}

export interface LearningChildrenResponse {
  items: LearningChild[];
}

export type ClassSessionStatus = "SCHEDULED" | "COMPLETED" | "CANCELLED";
export interface LearningScheduleItem {
  sessionId: string;
  classId: string;
  className: string;
  startsAt: string;
  endsAt: string;
  status: ClassSessionStatus;
  note: string | null;
  cancelReason: string | null;
}

export interface LearningScheduleResponse {
  from: string;
  to: string;
  items: LearningScheduleItem[];
}

export type AttendanceStatus = "PRESENT" | "LATE" | "ABSENT_EXCUSED" | "ABSENT_UNEXCUSED";
export interface LearningAttendanceResponse {
  from: string;
  to: string;
  totals: { present: number; late: number; absentExcused: number; absentUnexcused: number };
  items: Array<{ sessionId: string; classId: string; className: string; startsAt: string; status: AttendanceStatus }>;
}

export type PaymentStatus = "UNPAID" | "PARTIAL" | "PAID";
export interface LearningInvoice {
  id: string;
  invoiceNumber: string;
  periodStart: string;
  issuedAt: string;
  total: string;
  adjustmentsTotal: string;
  payableTotal: string;
  paidTotal: string;
  outstandingTotal: string;
  paymentStatus: PaymentStatus;
}

export interface LearningInvoiceDetail {
  invoice: LearningInvoice;
  items: Array<{ className: string; description: string; quantity: string; unitAmount: string; amount: string }>;
  adjustments: Array<{ amount: string; reason: string; createdAt: string }>;
}

export interface LearningPayment {
  id: string;
  amount: string;
  method: "CASH" | "BANK_TRANSFER";
  receivedOn: string;
  recordedAt: string;
  allocations: Array<{ invoiceId: string; invoiceNumber: string; amount: string }>;
}

export interface LearningPaymentQr {
  invoiceId: string;
  invoiceNumber: string;
  amount: string;
  bankName: string;
  accountNumber: string;
  accountName: string;
  transferNote: string;
  payload: string;
}
