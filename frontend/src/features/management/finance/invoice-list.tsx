"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount } from "@/lib/utils";
import { listClasses } from "@/services/class-service";
import { createInvoiceDraftBatch, listInvoices } from "@/services/finance-service";
import type { Classroom, InvoiceSummary } from "@/types/management";

import { InvoiceDrawer } from "./invoice-detail";
import { INVOICE_STATUS_LABELS, INVOICE_STATUS_TONES, PAYMENT_STATUS_LABELS, PAYMENT_STATUS_TONES } from "./finance-presenter";

export function InvoiceList() {
  const [tenantId, setTenantId] = useState(""); const [items, setItems] = useState<InvoiceSummary[]>([]); const [period, setPeriod] = useState(""); const [status, setStatus] = useState(""); const [paymentStatus, setPaymentStatus] = useState(""); const [batchPeriod, setBatchPeriod] = useState(""); const [batchClassId, setBatchClassId] = useState(""); const [classes, setClasses] = useState<Classroom[]>([]); const [isConfirming, setIsConfirming] = useState(false); const [result, setResult] = useState(""); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);
  const [viewing, setViewing] = useState<InvoiceSummary>();
  const [isDrafting, setIsDrafting] = useState(false);
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; setIsLoading(true); setError(undefined); try { setItems((await listInvoices(active, { period, status, paymentStatus })).items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [paymentStatus, period, status, tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  // Đọc bộ lọc từ đường dẫn: "Lập hóa đơn cho lớp" và việc "hóa đơn nháp chờ phát hành" ở tổng quan.
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); const params = new URLSearchParams(window.location.search); const initialStatus = params.get("status"); const initialClass = params.get("classId"); if (initialStatus) setStatus(initialStatus); if (initialClass) { setBatchClassId(initialClass); setIsDrafting(true); } if (selected) listClasses(selected, { status: "ACTIVE", size: 100 }).then((value) => setClasses(value.items)).catch(() => undefined); }, 0); return () => clearTimeout(timer); }, []);
  const batchClassName = classes.find((item) => item.id === batchClassId)?.name;
  async function batch() { setIsConfirming(false); setIsSubmitting(true); setError(undefined); try { const value = await createInvoiceDraftBatch(tenantId, batchPeriod, batchClassId); setResult(`Đã tạo ${value.created}, làm mới ${value.refreshed}, bỏ qua ${value.skippedIssued} hóa đơn đã phát hành và ${value.skippedEmpty} học viên không có khoản tính.`); await load(); } catch (reason) { setError(reason); } finally { setIsSubmitting(false); } }
  return (
    <div>
      <PageHeader
        title="Hóa đơn"
        meta={isLoading ? undefined : `${items.length} hóa đơn`}
        actions={(
          <Button size="sm" icon="plus" onClick={() => setIsDrafting(true)}>Tạo nháp theo kỳ</Button>
        )}
      />
      {isDrafting ? (
        <Dialog title="Tạo nháp hàng loạt" onClose={() => setIsDrafting(false)}>
            <form className="grid gap-3" onSubmit={(event: FormEvent) => { event.preventDefault(); setIsConfirming(true); }}>
              <label className="grid gap-1 text-sm font-semibold">Kỳ lập hóa đơn<Input aria-label="Kỳ lập hóa đơn hàng loạt" required type="month" value={batchPeriod} onChange={(event) => setBatchPeriod(event.target.value)} /></label>
              <select aria-label="Lập cho lớp" value={batchClassId} onChange={(event) => setBatchClassId(event.target.value)}>
                <option value="">Tất cả lớp</option>
                {classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
              </select>
              <div><Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo nháp"}</Button></div>
              {result ? <Alert tone="success">{result}</Alert> : null}
              {error ? <ErrorNotice error={error} /> : null}
            </form>
        </Dialog>
      ) : null}
      {isConfirming ? (
        <ConfirmDialog title="Tạo hóa đơn nháp" confirmLabel="Tạo nháp" onConfirm={() => void batch()} onCancel={() => setIsConfirming(false)}>
          <p>Tạo hoặc làm mới hóa đơn nháp kỳ {batchPeriod} cho {batchClassName ? `lớp ${batchClassName}` : "tất cả lớp"}. Hóa đơn đã phát hành được giữ nguyên.</p>
        </ConfirmDialog>
      ) : null}
      <div className="grid gap-2 sm:max-w-2xl sm:grid-cols-3">
        <label className="flex items-center gap-2 text-sm font-semibold">Kỳ<Input className="min-w-0 flex-1" aria-label="Lọc kỳ hóa đơn" type="month" value={period} onChange={(event) => setPeriod(event.target.value)} /></label>
        <select aria-label="Lọc trạng thái hóa đơn" value={status} onChange={(event) => setStatus(event.target.value)}>
          <option value="">Tất cả hóa đơn</option><option value="DRAFT">Nháp</option><option value="ISSUED">Đã phát hành</option><option value="VOID">Đã hủy</option>
        </select>
        <select aria-label="Lọc trạng thái thanh toán" value={paymentStatus} onChange={(event) => setPaymentStatus(event.target.value)}>
          <option value="">Mọi thanh toán</option><option value="UNPAID">Chưa thu</option><option value="PARTIAL">Thu một phần</option><option value="PAID">Đã thu đủ</option>
        </select>
      </div>
      <div className="mt-3">
        {isLoading ? <Spinner label="Đang tải hóa đơn" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && items.length === 0 ? <Alert>Không có hóa đơn phù hợp.</Alert> : null}
        {items.length ? (
          <div className="ui-table-wrap">
            <table className="ui-table ui-table--stack">
              <thead><tr><th>Số hóa đơn</th><th>Học viên</th><th>Kỳ</th><th>Trạng thái</th><th>Thanh toán</th><th className="ui-num">Phải thu</th></tr></thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                    <td data-label="Số hóa đơn"><DrawerLink className="ui-link" href={`/manage/invoices/${item.id}`} onOpen={() => setViewing(item)}>{item.invoiceNumber || `Nháp kỳ ${item.period}`}</DrawerLink></td>
                    <td data-label="Học viên">{item.studentName}</td>
                    <td data-label="Kỳ">{item.period}</td>
                    <td data-label="Trạng thái"><Badge tone={INVOICE_STATUS_TONES[item.status]}>{INVOICE_STATUS_LABELS[item.status]}</Badge></td>
                    <td data-label="Thanh toán">{item.status === "ISSUED" && item.paymentStatus ? <Badge tone={PAYMENT_STATUS_TONES[item.paymentStatus]}>{PAYMENT_STATUS_LABELS[item.paymentStatus]}</Badge> : "—"}</td>
                    <td className="ui-num font-semibold" data-label="Phải thu">{formatVndAmount(item.payableTotal ?? item.total)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : null}
      </div>
      {viewing ? <InvoiceDrawer key={viewing.id} invoiceId={viewing.id} title={`${viewing.invoiceNumber || `Nháp kỳ ${viewing.period}`} · ${viewing.studentName}`} onClose={() => { setViewing(undefined); void load(); }} /> : null}
    </div>
  );
}
