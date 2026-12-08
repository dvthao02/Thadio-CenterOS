"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount } from "@/lib/utils";
import { listClasses } from "@/services/class-service";
import { createInvoiceDraftBatch, listInvoices } from "@/services/finance-service";
import type { Classroom, InvoiceSummary } from "@/types/management";

import { INVOICE_STATUS_LABELS, INVOICE_STATUS_TONES, PAYMENT_STATUS_LABELS, PAYMENT_STATUS_TONES } from "./finance-presenter";

export function InvoiceList() {
  const [tenantId, setTenantId] = useState(""); const [items, setItems] = useState<InvoiceSummary[]>([]); const [period, setPeriod] = useState(""); const [status, setStatus] = useState(""); const [paymentStatus, setPaymentStatus] = useState(""); const [batchPeriod, setBatchPeriod] = useState(""); const [batchClassId, setBatchClassId] = useState(""); const [classes, setClasses] = useState<Classroom[]>([]); const [isConfirming, setIsConfirming] = useState(false); const [result, setResult] = useState(""); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isSubmitting, setIsSubmitting] = useState(false);
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; setIsLoading(true); setError(undefined); try { setItems((await listInvoices(active, { period, status, paymentStatus })).items); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [paymentStatus, period, status, tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  // Đọc bộ lọc từ đường dẫn: "Lập hóa đơn cho lớp" và việc "hóa đơn nháp chờ phát hành" ở tổng quan.
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); const params = new URLSearchParams(window.location.search); const initialStatus = params.get("status"); const initialClass = params.get("classId"); if (initialStatus) setStatus(initialStatus); if (initialClass) setBatchClassId(initialClass); if (selected) listClasses(selected, { status: "ACTIVE", size: 100 }).then((value) => setClasses(value.items)).catch(() => undefined); }, 0); return () => clearTimeout(timer); }, []);
  const batchClassName = classes.find((item) => item.id === batchClassId)?.name;
  async function batch() { setIsConfirming(false); setIsSubmitting(true); setError(undefined); try { const value = await createInvoiceDraftBatch(tenantId, batchPeriod, batchClassId); setResult(`Đã tạo ${value.created}, làm mới ${value.refreshed}, bỏ qua ${value.skippedIssued} hóa đơn đã phát hành và ${value.skippedEmpty} học viên không có khoản tính.`); await load(); } catch (reason) { setError(reason); } finally { setIsSubmitting(false); } }
  return (
    <div>
      <PageHeader title="Hóa đơn" meta={isLoading ? undefined : `${items.length} hóa đơn`} />
      <Card className="p-4">
        <h2>Tạo nháp hàng loạt</h2>
        <form className="mt-3 flex flex-col gap-2 sm:flex-row" onSubmit={(event: FormEvent) => { event.preventDefault(); setIsConfirming(true); }}>
          <Input className="sm:max-w-xs" aria-label="Kỳ lập hóa đơn hàng loạt" required type="month" value={batchPeriod} onChange={(event) => setBatchPeriod(event.target.value)} />
          <select aria-label="Lập cho lớp" value={batchClassId} onChange={(event) => setBatchClassId(event.target.value)}>
            <option value="">Tất cả lớp</option>
            {classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select>
          <Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo nháp theo kỳ"}</Button>
        </form>
        {result ? <div className="mt-3"><Alert tone="success">{result}</Alert></div> : null}
      </Card>
      {isConfirming ? (
        <ConfirmDialog title="Tạo hóa đơn nháp" confirmLabel="Tạo nháp" onConfirm={() => void batch()} onCancel={() => setIsConfirming(false)}>
          <p>Tạo hoặc làm mới hóa đơn nháp kỳ {batchPeriod} cho {batchClassName ? `lớp ${batchClassName}` : "tất cả lớp"}. Hóa đơn đã phát hành được giữ nguyên.</p>
        </ConfirmDialog>
      ) : null}
      <div className="mt-3 grid gap-2 sm:max-w-2xl sm:grid-cols-3">
        <Input aria-label="Lọc kỳ hóa đơn" type="month" value={period} onChange={(event) => setPeriod(event.target.value)} />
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
                  <tr key={item.id}>
                    <td data-label="Số hóa đơn"><Link className="ui-link" href={`/manage/invoices/${item.id}`}>{item.invoiceNumber || `Nháp kỳ ${item.period}`}</Link></td>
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
    </div>
  );
}
