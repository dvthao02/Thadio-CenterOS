import { apiRequest, apiRequestBlob } from "@/lib/api-client";
import type { PageResponse } from "@/types/api";
import type { Collection, IssueBatchResult, FeePolicy, FeePolicyType, InvoiceDetail, InvoiceSummary, InvoiceWarning, PaymentDetail, PaymentSummary, ReceivablesReport } from "@/types/management";

function tenantPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}${path}`;
}
export function listFeePolicies(tenantId: string, options: { status?: string; type?: string; q?: string } = {}): Promise<PageResponse<FeePolicy>> {
  const search = new URLSearchParams({ page: "0", size: "100" });
  Object.entries(options).forEach(([key, value]) => { if (value) search.set(key, value); });
  return apiRequest(tenantPath(tenantId, `/fee-policies?${search}`));
}
export function createFeePolicy(tenantId: string, input: { name: string; type: FeePolicyType; amount: string; note?: string; sessionsCount?: number }): Promise<FeePolicy> {
  return apiRequest(tenantPath(tenantId, "/fee-policies"), { method: "POST", body: input });
}
export function listInvoices(tenantId: string, options: { studentId?: string; period?: string; status?: string; paymentStatus?: string; page?: number } = {}): Promise<PageResponse<InvoiceSummary>> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: "50" });
  Object.entries(options).forEach(([key, value]) => { if (value !== undefined && value !== "" && key !== "page") search.set(key, String(value)); });
  return apiRequest(tenantPath(tenantId, `/invoices?${search}`));
}
export function updateFeePolicy(tenantId: string, feePolicyId: string, input: { name: string; note?: string; version: number }): Promise<FeePolicy> {
  return apiRequest(tenantPath(tenantId, `/fee-policies/${encodeURIComponent(feePolicyId)}`), { method: "PATCH", body: input });
}

export function changeFeePolicyStatus(tenantId: string, feePolicyId: string, action: "archive" | "restore"): Promise<FeePolicy> {
  return apiRequest(tenantPath(tenantId, `/fee-policies/${encodeURIComponent(feePolicyId)}/${action}`), { method: "POST" });
}

export function getInvoice(tenantId: string, invoiceId: string): Promise<InvoiceDetail> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}`));
}
export function getInvoiceRecalculation(tenantId: string, invoiceId: string): Promise<{ calculatedTotal: string; currentTotal: string; difference: string; warnings: InvoiceWarning[] }> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/recalculation`));
}
export function createInvoiceDraft(tenantId: string, studentId: string, period: string): Promise<InvoiceDetail> {
  return apiRequest(tenantPath(tenantId, "/invoices/drafts"), { method: "POST", body: { studentId, period } });
}
export function createInvoiceDraftBatch(tenantId: string, period: string, classId?: string): Promise<{ created: number; refreshed: number; skippedIssued: number; skippedEmpty: number }> {
  return apiRequest(tenantPath(tenantId, "/invoices/drafts/batch"), { method: "POST", body: { period, classId: classId || undefined } });
}
export function issueInvoice(tenantId: string, invoiceId: string, version: number, acceptWarnings: boolean): Promise<InvoiceDetail> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/issue`), { method: "POST", body: { version, acceptWarnings } });
}
export function getCollection(tenantId: string, period: string, classId?: string): Promise<Collection> {
  const search = new URLSearchParams({ period });
  if (classId) search.set("classId", classId);
  return apiRequest(tenantPath(tenantId, `/invoices/collection?${search}`));
}
export function issueInvoiceBatch(tenantId: string, invoices: Array<{ id: string; version: number }>, acceptWarnings: boolean): Promise<IssueBatchResult> {
  return apiRequest(tenantPath(tenantId, "/invoices/issue-batch"), { method: "POST", body: { invoices, acceptWarnings } });
}
export function recordInvoiceNotice(tenantId: string, invoiceId: string): Promise<{ notifiedAt: string }> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/notices`), { method: "POST", body: {} });
}
export function adjustInvoice(tenantId: string, invoiceId: string, amount: string, reason: string): Promise<InvoiceDetail> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/adjustments`), { method: "POST", body: { amount, reason } });
}
export function voidInvoice(tenantId: string, invoiceId: string, reason: string): Promise<InvoiceDetail> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/void`), { method: "POST", body: { reason } });
}
export function discardInvoice(tenantId: string, invoiceId: string, reason?: string): Promise<InvoiceDetail> {
  return apiRequest(tenantPath(tenantId, `/invoices/${encodeURIComponent(invoiceId)}/discard`), { method: "POST", body: { reason: reason || undefined } });
}
export function listPayments(tenantId: string): Promise<PageResponse<PaymentSummary>> {
  return apiRequest(tenantPath(tenantId, "/payments?page=0&size=100"));
}
export function getPayment(tenantId: string, paymentId: string): Promise<PaymentDetail> {
  return apiRequest(tenantPath(tenantId, `/payments/${encodeURIComponent(paymentId)}`));
}
export function recordPayment(tenantId: string, idempotencyKey: string, input: { studentId: string; amount: string; method: "CASH" | "BANK_TRANSFER"; receivedOn?: string; note?: string; allocations?: Array<{ invoiceId: string; amount: string }> }): Promise<PaymentDetail> {
  return apiRequest(tenantPath(tenantId, "/payments"), { method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body: input });
}
export function voidPayment(tenantId: string, paymentId: string, reason: string): Promise<PaymentDetail> {
  return apiRequest(tenantPath(tenantId, `/payments/${encodeURIComponent(paymentId)}/void`), { method: "POST", body: { reason } });
}
export function getReceivables(tenantId: string, options: { studentId?: string; periodFrom?: string; periodTo?: string; page?: number; size?: number } = {}): Promise<ReceivablesReport> {
  const search = new URLSearchParams({ page: String(options.page ?? 0), size: String(options.size ?? 100) });
  if (options.studentId) search.set("studentId", options.studentId);
  if (options.periodFrom) search.set("periodFrom", options.periodFrom);
  if (options.periodTo) search.set("periodTo", options.periodTo);
  return apiRequest(tenantPath(tenantId, `/reports/receivables?${search}`));
}
export function downloadReceivablesCsv(tenantId: string, options: { periodFrom?: string; periodTo?: string } = {}): Promise<Blob> {
  const search = new URLSearchParams();
  if (options.periodFrom) search.set("periodFrom", options.periodFrom);
  if (options.periodTo) search.set("periodTo", options.periodTo);
  return apiRequestBlob(tenantPath(tenantId, `/reports/receivables.csv?${search}`), { headers: { Accept: "text/csv" } });
}
