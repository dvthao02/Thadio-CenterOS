import type { SubscriptionState } from "./tenant";

export interface FeeReminder {
  tenantId: string;
  tenantName: string;
  planCode: string;
  planName: string;
  months: number;
  amount: string;
  state: SubscriptionState;
  endsOn: string | null;
  contactName: string | null;
  contactPhone: string | null;
  message: string;
  /** null khi ClassOS chưa khai tài khoản nhận tiền. */
  qrSvg: string | null;
}

export interface Revenue {
  totalAmount: string;
  payments: number;
  months: { month: string; amount: string; payments: number }[];
  plans: { planCode: string; planName: string; amount: string; payments: number }[];
}
