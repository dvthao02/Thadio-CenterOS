export type PaymentMethod = "CASH" | "BANK_TRANSFER";
export type PaymentVoidReason = "WRONG_AMOUNT" | "WRONG_CENTER" | "DUPLICATE" | "REFUNDED" | "OTHER";

export interface SaasPayment {
  id: string;
  tenantId: string;
  tenantName: string;
  planName: string;
  months: number;
  /** Chuỗi số nguyên đồng. */
  amount: string;
  method: PaymentMethod;
  receivedOn: string;
  note: string | null;
  endsOn: string | null;
  status: "RECORDED" | "VOIDED";
  voidReason: PaymentVoidReason | null;
  voidedAt: string | null;
  recordedByName: string | null;
  recordedAt: string;
}

export interface SaasPaymentPage {
  items: SaasPayment[];
  page: number;
  size: number;
  totalItems: number;
  totalAmount: string;
}

export interface SaasPaymentPreview {
  currentPlanName: string | null;
  currentState: "TRIAL" | "ACTIVE" | "EXPIRED" | "NONE";
  currentEndsOn: string | null;
  newEndsOn: string;
  suggestedAmount: string;
  keepsRemainingDays: boolean;
}

export interface RecordSaasPaymentRequest {
  planCode: string;
  months: number;
  amount: string;
  method: PaymentMethod;
  receivedOn?: string;
  note?: string;
}
