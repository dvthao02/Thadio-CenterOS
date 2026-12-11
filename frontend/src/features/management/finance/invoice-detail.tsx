"use client";

/* eslint-disable @next/next/no-img-element -- VietQR là SVG xác thực cùng origin, cần tải trực tiếp bằng cookie. */

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { ActionLayer } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount, isIntegerVndAmount } from "@/lib/utils";
import { adjustInvoice, discardInvoice, getInvoice, getInvoiceRecalculation, issueInvoice, voidInvoice } from "@/services/finance-service";
import { getInvoicePaymentQr, invoicePaymentQrImageUrl } from "@/services/settings-service";
import type { InvoiceDetail as InvoiceDetailType, PaymentQr } from "@/types/management";

import { INVOICE_ITEM_TYPE_LABELS, INVOICE_STATUS_LABELS, INVOICE_STATUS_TONES, invoiceWarningExplanation, invoiceWarningLabel, PAYMENT_STATUS_LABELS, PAYMENT_STATUS_TONES } from "./finance-presenter";

function PaymentQrPanel({ tenantId, invoiceId }: { tenantId: string; invoiceId: string }) {
  const [qr, setQr] = useState<PaymentQr>(); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(false);
  async function load() { setIsLoading(true); setError(undefined); try { setQr(await getInvoicePaymentQr(tenantId, invoiceId)); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }
  return <Card className="p-4"><div className="flex flex-wrap items-center justify-between gap-3"><div><h2>VietQR thanh toán</h2><p className="mt-1 text-sm text-muted">Mở lại mã sau khi có thu thêm để cập nhật số tiền còn nợ.</p></div><Button variant="secondary" size="sm" icon={qr ? "refresh" : "eye"} disabled={isLoading} onClick={() => void load()}>{isLoading ? "Đang tải…" : qr ? "Cập nhật mã" : "Hiện mã QR"}</Button></div>{qr ? <div className="mt-4 grid gap-4 sm:grid-cols-[14rem_1fr]"><img className="aspect-square w-full rounded-control border border-line bg-surface p-2" src={invoicePaymentQrImageUrl(tenantId, invoiceId)} alt={`Mã QR thanh toán hóa đơn ${qr.invoiceNumber}`} /><dl className="space-y-2 text-sm"><div><dt className="text-muted">Số tiền</dt><dd className="text-xl font-semibold text-primary-strong">{formatVndAmount(qr.amount)}</dd></div><div><dt className="text-muted">Người nhận</dt><dd className="font-semibold">{qr.accountName}</dd></div><div><dt className="text-muted">Ngân hàng / số tài khoản</dt><dd>{qr.bankName} · {qr.accountNumber}</dd></div><div><dt className="text-muted">Nội dung chuyển khoản</dt><dd className="font-mono font-semibold">{qr.transferNote}</dd></div></dl></div> : null}{error ? <div className="mt-3">{error instanceof ApiError && error.status === 409 ? <Alert>Chưa thể tạo VietQR: trung tâm chưa cấu hình tài khoản ngân hàng, hóa đơn đã thu đủ hoặc không còn hiệu lực.</Alert> : <ErrorNotice error={error} />}</div> : null}</Card>;
}

/** Hóa đơn mở ngay trên danh sách đang xem. */
export function InvoiceDrawer({ invoiceId, title, onClose }: { invoiceId: string; title: string; onClose: () => void }) {
  return (
    <Dialog size="wide" title={title} fullHref={`/manage/invoices/${invoiceId}`} onClose={onClose}>
      <InvoiceDetail invoiceId={invoiceId} />
    </Dialog>
  );
}

export function InvoiceDetail({ invoiceId }: { invoiceId: string }) {
  const [tenantId, setTenantId] = useState(""); const [invoice, setInvoice] = useState<InvoiceDetailType>(); const [adjustment, setAdjustment] = useState(""); const [adjustReason, setAdjustReason] = useState(""); const [error, setError] = useState<unknown>(); const [validation, setValidation] = useState(""); const [message, setMessage] = useState(""); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);
  const [confirming, setConfirming] = useState<"issue" | "cancel">(); const [cancelReason, setCancelReason] = useState(""); const [adjustError, setAdjustError] = useState<unknown>();
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; setError(undefined); try { const detail = await getInvoice(active, invoiceId); if (detail.status === "DRAFT") { const recalculation = await getInvoiceRecalculation(active, invoiceId); detail.warnings = recalculation.warnings; } setInvoice(detail); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [invoiceId, tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  async function issue() { if (!invoice) return; setInvoice(await issueInvoice(tenantId, invoice.id, invoice.version, invoice.warnings.length > 0)); setMessage("Đã phát hành hóa đơn."); setConfirming(undefined); }
  async function adjust(close: () => void) { if (!invoice) return; setValidation(""); setAdjustError(undefined); if (!isIntegerVndAmount(adjustment, { allowNegative: true }) || adjustment === "0" || !adjustReason.trim()) { setValidation("Số điều chỉnh phải là chuỗi số nguyên VND có dấu (nếu giảm) và cần nhập lý do."); return; } setIsSubmitting(true); try { setInvoice(await adjustInvoice(tenantId, invoice.id, adjustment.trim(), adjustReason.trim())); setAdjustment(""); setAdjustReason(""); setMessage("Đã thêm điều chỉnh."); close(); } catch (reason) { setAdjustError(reason); } finally { setIsSubmitting(false); } }
  async function cancel() { if (!invoice) return; setInvoice(invoice.status === "DRAFT" ? await discardInvoice(tenantId, invoice.id, cancelReason) : await voidInvoice(tenantId, invoice.id, cancelReason.trim())); setMessage("Đã hủy hóa đơn."); setConfirming(undefined); }
  if (isLoading) return <Spinner label="Đang tải hóa đơn" />; if (!invoice || error) return error ? <ErrorNotice error={error} /> : null;
  const outstanding = invoice.outstandingTotal;
  return <div><PageHeader back={{ href: "/manage/invoices", label: "Danh sách hóa đơn" }} title={invoice.invoiceNumber || `Nháp kỳ ${invoice.period}`} meta={invoice.studentName} actions={<><Badge tone={INVOICE_STATUS_TONES[invoice.status]}>{INVOICE_STATUS_LABELS[invoice.status]}</Badge>{invoice.status === "ISSUED" && invoice.paymentStatus ? <Badge tone={PAYMENT_STATUS_TONES[invoice.paymentStatus]}>{PAYMENT_STATUS_LABELS[invoice.paymentStatus]}</Badge> : null}{invoice.status === "DRAFT" ? <Button size="sm" icon="done" onClick={() => setConfirming("issue")}>Phát hành hóa đơn</Button> : null}{invoice.status === "ISSUED" ? <ActionLayer label="Thêm điều chỉnh" icon="edit">{(close) => <div className="grid gap-3"><label className="grid gap-1 text-sm font-semibold">Số tiền điều chỉnh<Input inputMode="numeric" placeholder="-50000 hoặc 50000" value={adjustment} onChange={(event) => setAdjustment(event.target.value)} /></label><label className="grid gap-1 text-sm font-semibold">Lý do điều chỉnh<Input placeholder="Lý do bắt buộc" value={adjustReason} onChange={(event) => setAdjustReason(event.target.value)} /></label>{validation ? <Alert tone="danger">{validation}</Alert> : null}{adjustError ? <ErrorNotice error={adjustError} /> : null}<div><Button icon="done" disabled={isSubmitting} onClick={() => void adjust(close)}>Thêm</Button></div></div>}</ActionLayer> : null}{invoice.status !== "VOID" ? <IconButton icon={invoice.status === "DRAFT" ? "trash" : "ban"} label={invoice.status === "DRAFT" ? "Bỏ hóa đơn nháp" : "Hủy hóa đơn"} variant="danger" onClick={() => { setCancelReason(""); setConfirming("cancel"); }} /> : null}</>} /><div className="ui-kpi-grid"><div className="ui-kpi"><span>Phải thu</span><strong>{formatVndAmount(invoice.payableTotal ?? invoice.total)}</strong></div><div className="ui-kpi"><span>Còn phải thu</span><strong className="text-danger">{formatVndAmount(outstanding ?? invoice.total)}</strong></div></div>
    {invoice.warnings.length ? <div className="mt-5 space-y-2">{invoice.warnings.map((warning, index) => <Alert key={`${warning.code}-${index}`} tone="danger"><strong>{invoiceWarningLabel(warning)}</strong>: {invoiceWarningExplanation(warning)}</Alert>)}</div> : null}
    <Card className="mt-3 overflow-hidden"><div className="divide-y divide-line">{invoice.items.map((item) => <div key={item.id} className="p-4"><div className="flex justify-between gap-3"><div><p className="font-semibold">{item.description}</p><p className="mt-1 text-sm text-muted">{INVOICE_ITEM_TYPE_LABELS[item.type]} · {item.className || "Điều chỉnh"} · {item.quantity} × {formatVndAmount(item.unitAmount)}</p></div><strong className="whitespace-nowrap">{formatVndAmount(item.amount)}</strong></div></div>)}{invoice.adjustments.map((entry) => <div key={entry.id} className="flex justify-between gap-3 p-4"><div><p className="font-semibold">Điều chỉnh</p><p className="mt-1 text-sm text-muted">{entry.reason}</p></div><strong className="whitespace-nowrap">{formatVndAmount(entry.amount)}</strong></div>)}</div></Card>
    {message ? <div className="mt-4"><Alert tone="success">{message}</Alert></div> : null}
    {invoice.status === "ISSUED" && outstanding && outstanding !== "0" ? <div className="mt-3"><PaymentQrPanel tenantId={tenantId} invoiceId={invoice.id} /></div> : null}
    {confirming === "issue" ? <ConfirmDialog title="Phát hành hóa đơn" confirmLabel="Phát hành" onConfirm={issue} onCancel={() => setConfirming(undefined)}>{invoice.warnings.length ? <p>Hóa đơn có {invoice.warnings.length} cảnh báo. Bạn xác nhận vẫn phát hành? Sau khi phát hành không thể sửa dòng phí.</p> : <p>Phát hành hóa đơn này? Sau khi phát hành không thể sửa dòng phí.</p>}</ConfirmDialog> : null}
    {confirming === "cancel" ? <ConfirmDialog title={invoice.status === "DRAFT" ? "Bỏ hóa đơn nháp" : "Hủy hóa đơn"} confirmLabel={invoice.status === "DRAFT" ? "Bỏ nháp" : "Xác nhận hủy"} tone="danger" isBlocked={invoice.status === "ISSUED" && !cancelReason.trim()} onConfirm={cancel} onCancel={() => setConfirming(undefined)}><label className="grid gap-1 font-semibold">{invoice.status === "DRAFT" ? "Lý do bỏ nháp (không bắt buộc)" : "Lý do hủy hóa đơn (bắt buộc)"}<Input value={cancelReason} onChange={(event) => setCancelReason(event.target.value)} /></label></ConfirmDialog> : null}
  </div>;
}
