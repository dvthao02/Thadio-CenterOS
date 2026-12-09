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

export interface RenewalItem {
  tenantId: string;
  tenantName: string;
  slug: string;
  planName: string;
  state: SubscriptionState;
  endsOn: string;
  /** Âm là đã quá hạn. */
  daysLeft: number;
  /** null khi gói tính phí có giá 0. */
  amount: string | null;
  contactName: string | null;
  contactPhone: string | null;
  lastRemindedAt: string | null;
  lastRemindedByName: string | null;
}

export interface Renewals {
  months: number;
  expiringDays: number;
  totalAmount: string;
  isTruncated: boolean;
  items: RenewalItem[];
}

export interface Revenue {
  totalAmount: string;
  payments: number;
  months: { month: string; amount: string; payments: number }[];
  plans: { planCode: string; planName: string; amount: string; payments: number }[];
}
