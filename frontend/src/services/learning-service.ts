import { apiRequest } from "@/lib/api-client";
import type {
  LearningAttendanceResponse,
  LearningChildrenResponse,
  LearningInvoiceDetail,
  LearningPayment,
  LearningScheduleResponse,
  LearningInvoice,
  LearningPaymentQr,
} from "@/types/learning";

function learningPath(tenantId: string, path: string): string {
  return `/api/v1/tenants/${encodeURIComponent(tenantId)}/learning${path}`;
}

export function listLearningChildren(tenantId: string): Promise<LearningChildrenResponse> {
  return apiRequest(learningPath(tenantId, "/children"));
}

export function getLearningSchedule(tenantId: string, studentId: string, from: string, to: string): Promise<LearningScheduleResponse> {
  const search = new URLSearchParams({ from, to });
  return apiRequest(learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/schedule?${search}`));
}

export function getLearningAttendance(tenantId: string, studentId: string, from: string, to: string): Promise<LearningAttendanceResponse> {
  const search = new URLSearchParams({ from, to });
  return apiRequest(learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/attendance?${search}`));
}

export function listLearningInvoices(tenantId: string, studentId: string): Promise<{ items: LearningInvoice[] }> {
  return apiRequest(learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/invoices`));
}

export function getLearningInvoice(tenantId: string, studentId: string, invoiceId: string): Promise<LearningInvoiceDetail> {
  return apiRequest(learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/invoices/${encodeURIComponent(invoiceId)}`));
}

export function listLearningPayments(tenantId: string, studentId: string): Promise<{ items: LearningPayment[] }> {
  return apiRequest(learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/payments`));
}

export function getLearningPaymentQr(tenantId: string, studentId: string, invoiceId: string): Promise<LearningPaymentQr> {
  return apiRequest(learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/invoices/${encodeURIComponent(invoiceId)}/payment-qr`));
}

export function learningPaymentQrImageUrl(tenantId: string, studentId: string, invoiceId: string): string {
  return learningPath(tenantId, `/children/${encodeURIComponent(studentId)}/invoices/${encodeURIComponent(invoiceId)}/payment-qr.svg`);
}
