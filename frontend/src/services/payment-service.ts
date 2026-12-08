import { apiRequest, apiRequestBlob } from "@/lib/api-client";
import type { PaymentVoidReason, RecordSaasPaymentRequest, SaasPayment, SaasPaymentPage, SaasPaymentPreview } from "@/types/payment";

export function listSaasPayments(options: { tenantId?: string; month?: string; page?: number; size?: number } = {}): Promise<SaasPaymentPage> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 20) });
  if (options.tenantId) search.set("tenantId", options.tenantId);
  if (options.month) search.set("month", options.month);
  return apiRequest(`/api/v1/platform/payments?${search.toString()}`);
}

export function getSaasPayment(id: string): Promise<SaasPayment> {
  return apiRequest(`/api/v1/platform/payments/${encodeURIComponent(id)}`);
}

export function downloadPaymentsCsv(options: { tenantId?: string; month?: string } = {}): Promise<Blob> {
  const search = new URLSearchParams();
  if (options.tenantId) search.set("tenantId", options.tenantId);
  if (options.month) search.set("month", options.month);
  return apiRequestBlob(`/api/v1/platform/payments.csv?${search.toString()}`, { headers: { Accept: "text/csv" } });
}

export function previewSaasPayment(tenantId: string, planCode: string, months: number, discountPercent = 0): Promise<SaasPaymentPreview> {
  const search = new URLSearchParams({ planCode, months: String(months), discountPercent: String(discountPercent) });
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/payments/preview?${search.toString()}`);
}

export function recordSaasPayment(tenantId: string, idempotencyKey: string, request: RecordSaasPaymentRequest): Promise<SaasPayment> {
  return apiRequest(`/api/v1/platform/tenants/${encodeURIComponent(tenantId)}/payments`, {
    method: "POST",
    headers: { "Idempotency-Key": idempotencyKey },
    body: request,
  });
}

export function voidSaasPayment(id: string, reason: PaymentVoidReason): Promise<{ payment: SaasPayment; subscriptionRestored: boolean }> {
  return apiRequest(`/api/v1/platform/payments/${encodeURIComponent(id)}/void`, { method: "POST", body: { reason } });
}
