export type RegistrationStatus = "PENDING" | "APPROVED" | "REJECTED";
export type RejectReason = "DUPLICATE" | "UNREACHABLE" | "SPAM" | "NOT_SUITABLE" | "OTHER";

export interface RegistrationSubmission {
  centerName: string;
  contactName: string;
  phone: string;
  email?: string;
  note?: string;
}

export interface RegistrationRequest {
  id: string;
  centerName: string;
  contactName: string;
  phone: string;
  email: string | null;
  note: string | null;
  status: RegistrationStatus;
  reason: RejectReason | null;
  tenantId: string | null;
  createdAt: string;
  decidedAt: string | null;
  decidedByName: string | null;
  /** Chỉ có với đăng ký đang chờ: số hoặc email này đã thuộc tài khoản của người này. */
  existingAccountName: string | null;
}
