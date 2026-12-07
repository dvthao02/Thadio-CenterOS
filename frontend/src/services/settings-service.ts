import { apiRequest } from "@/lib/api-client";
import type { BankAccount, PaymentQr } from "@/types/management";

function tenantPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}${path}`;
}
export function getBankAccount(tenantId: string): Promise<BankAccount> {
  return apiRequest(tenantPath(tenantId, "/settings/bank-account"));
}
export function saveBankAccount(tenantId: string, input: Pick<BankAccount, "bankBin" | "bankName" | "accountNumber" | "accountName">): Promise<BankAccount> {
  return apiRequest(tenantPath(tenantId, "/settings/bank-account"), { method: "PUT", body: input });
}
export function getInvoicePaymentQr(tenantId: string, invoiceId: string): Promise<PaymentQr> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/payment-qr`));
}
export function invoicePaymentQrImageUrl(tenantId: string, invoiceId: string): string {
  return tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/payment-qr.svg`);
}
