"use client";

/* eslint-disable @next/next/no-img-element -- VietQR là SVG xác thực cùng origin, cần tải trực tiếp bằng cookie. */

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { formatDate, formatDateTime, formatVndAmount, toLocalDateInput } from "@/lib/utils";
import { ApiError } from "@/lib/api-error";
import {
  getLearningAttendance,
  getLearningInvoice,
  getLearningSchedule,
  getLearningPaymentQr,
  learningPaymentQrImageUrl,
  listLearningInvoices,
  listLearningPayments,
} from "@/services/learning-service";
import type {
  AttendanceStatus,
  ClassSessionStatus,
  LearningAttendanceResponse,
  LearningChild,
  LearningInvoice,
  LearningInvoiceDetail,
  LearningPayment,
  LearningScheduleResponse,
  PaymentStatus,
  LearningPaymentQr,
} from "@/types/learning";

const SESSION_LABELS: Record<ClassSessionStatus, string> = { SCHEDULED: "Sắp học", COMPLETED: "Đã hoàn thành", CANCELLED: "Đã hủy" };
const ATTENDANCE_LABELS: Record<AttendanceStatus, string> = { PRESENT: "Có mặt", LATE: "Đi muộn", ABSENT_EXCUSED: "Vắng có phép", ABSENT_UNEXCUSED: "Vắng không phép" };
const PAYMENT_LABELS: Record<PaymentStatus, string> = { UNPAID: "Chưa thanh toán", PARTIAL: "Đã thanh toán một phần", PAID: "Đã thanh toán" };

function sessionTone(status: ClassSessionStatus): string {
  if (status === "CANCELLED") return "bg-red-50 text-red-800";
  if (status === "COMPLETED") return "bg-emerald-50 text-emerald-800";
  return "bg-cyan-50 text-cyan-800";
}

function paymentTone(status: PaymentStatus): string {
  if (status === "PAID") return "bg-emerald-50 text-emerald-800";
  if (status === "PARTIAL") return "bg-amber-50 text-amber-800";
  return "bg-red-50 text-red-800";
}

function defaultScheduleRange(): { from: string; to: string } {
  const from = new Date();
  const to = new Date(from);
  to.setDate(to.getDate() + 30);
  return { from: toLocalDateInput(from), to: toLocalDateInput(to) };
}

function defaultAttendanceRange(): { from: string; to: string } {
  const to = new Date();
  const from = new Date(to);
  from.setDate(from.getDate() - 30);
  return { from: toLocalDateInput(from), to: toLocalDateInput(to) };
}

function SchedulePanel({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const initial = defaultScheduleRange();
  const [from, setFrom] = useState(initial.from);
  const [to, setTo] = useState(initial.to);
  const [data, setData] = useState<LearningScheduleResponse>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try { setData(await getLearningSchedule(tenantId, studentId, from, to)); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [from, studentId, tenantId, to]);

  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  return (
    <section aria-labelledby="schedule-heading">
      <div className="flex items-center justify-between gap-3"><h2 id="schedule-heading" className="text-xl font-black">Lịch học</h2><span className="text-xs text-slate-500">30 ngày tới</span></div>
      <div className="mt-3 grid grid-cols-2 gap-3">
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="schedule-from">Từ ngày</label><Input id="schedule-from" type="date" value={from} onChange={(event) => setFrom(event.target.value)} /></div>
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="schedule-to">Đến ngày</label><Input id="schedule-to" type="date" value={to} onChange={(event) => setTo(event.target.value)} /></div>
      </div>
      <div className="mt-4" aria-live="polite">{isLoading ? <Spinner label="Đang tải lịch học" /> : null}{error ? <ErrorNotice error={error} /> : null}</div>
      {!isLoading && !error && data?.items.length === 0 ? <Alert>Không có buổi học trong khoảng ngày đã chọn.</Alert> : null}
      {!isLoading && !error ? <div className="grid gap-3">{data?.items.map((item) => (
        <Card key={item.sessionId} className="p-4">
          <div className="flex items-start justify-between gap-3"><div><p className="font-bold">{item.className}</p><p className="mt-1 text-sm text-slate-600">{formatDateTime(item.startsAt)} – {new Intl.DateTimeFormat("vi-VN", { timeStyle: "short" }).format(new Date(item.endsAt))}</p></div><span className={`shrink-0 rounded-full px-2 py-1 text-xs font-bold ${sessionTone(item.status)}`}>{SESSION_LABELS[item.status]}</span></div>
          {item.status === "CANCELLED" ? <p className="mt-3 rounded-lg bg-red-50 p-3 text-sm text-red-900"><span className="font-semibold">Lý do hủy:</span> {item.cancelReason || "Chưa có lý do"}</p> : null}
          {item.note ? <p className="mt-2 text-sm text-slate-600">{item.note}</p> : null}
        </Card>
      ))}</div> : null}
    </section>
  );
}

function AttendancePanel({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const initial = defaultAttendanceRange();
  const [from, setFrom] = useState(initial.from);
  const [to, setTo] = useState(initial.to);
  const [data, setData] = useState<LearningAttendanceResponse>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const load = useCallback(async () => {
    setIsLoading(true); setError(undefined);
    try { setData(await getLearningAttendance(tenantId, studentId, from, to)); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [from, studentId, tenantId, to]);
  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  return (
    <section aria-labelledby="attendance-heading">
      <h2 id="attendance-heading" className="text-xl font-black">Chuyên cần</h2>
      <div className="mt-3 grid grid-cols-2 gap-3">
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="attendance-from">Từ ngày</label><Input id="attendance-from" type="date" value={from} onChange={(event) => setFrom(event.target.value)} /></div>
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="attendance-to">Đến ngày</label><Input id="attendance-to" type="date" value={to} onChange={(event) => setTo(event.target.value)} /></div>
      </div>
      <div className="mt-4" aria-live="polite">{isLoading ? <Spinner label="Đang tải chuyên cần" /> : null}{error ? <ErrorNotice error={error} /> : null}</div>
      {!isLoading && !error && data ? (
        <>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            {[["Có mặt", data.totals.present], ["Đi muộn", data.totals.late], ["Vắng có phép", data.totals.absentExcused], ["Vắng không phép", data.totals.absentUnexcused]].map(([label, value]) => <Card key={String(label)} className="p-3 text-center"><p className="text-2xl font-black text-cyan-900">{value}</p><p className="mt-1 text-xs text-slate-600">{label}</p></Card>)}
          </div>
          {data.items.length === 0 ? <Alert className="mt-3">Chưa có buổi đã chốt trong khoảng ngày này.</Alert> : <div className="mt-3 divide-y divide-slate-200 overflow-hidden rounded-2xl border border-slate-200 bg-white">{data.items.map((item) => <div key={item.sessionId} className="flex items-start justify-between gap-3 p-4"><div><p className="font-semibold">{item.className}</p><p className="mt-1 text-sm text-slate-500">{formatDateTime(item.startsAt)}</p></div><span className="text-right text-sm font-bold text-slate-700">{ATTENDANCE_LABELS[item.status]}</span></div>)}</div>}
        </>
      ) : null}
    </section>
  );
}

function InvoiceDetail({ detail }: { detail: LearningInvoiceDetail }) {
  return (
    <div className="mt-3 rounded-xl bg-slate-50 p-3">
      <h4 className="font-bold">Dòng học phí và điều chỉnh</h4>
      <div className="mt-2 divide-y divide-slate-200">{detail.items.map((item, index) => <div key={`${item.description}-${index}`} className="py-2 text-sm"><div className="flex justify-between gap-3"><span>{item.description}</span><strong>{formatVndAmount(item.amount)}</strong></div><p className="mt-1 text-xs text-slate-500">{item.className} · {item.quantity} × {formatVndAmount(item.unitAmount)}</p></div>)}</div>
      {detail.adjustments.length ? <div className="mt-3 border-t border-slate-300 pt-2">{detail.adjustments.map((item, index) => <div key={`${item.createdAt}-${index}`} className="flex justify-between gap-3 py-1 text-sm"><span>Điều chỉnh: {item.reason}</span><strong>{formatVndAmount(item.amount)}</strong></div>)}</div> : null}
    </div>
  );
}

function InvoiceCard({ tenantId, studentId, invoice }: { tenantId: string; studentId: string; invoice: LearningInvoice }) {
  const [detail, setDetail] = useState<LearningInvoiceDetail>();
  const [paymentQr, setPaymentQr] = useState<LearningPaymentQr>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(false);
  async function toggleDetail() {
    if (detail) { setDetail(undefined); return; }
    setIsLoading(true); setError(undefined);
    try { setDetail(await getLearningInvoice(tenantId, studentId, invoice.id)); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }
  async function showPaymentQr() {
    setIsLoading(true); setError(undefined);
    try { setPaymentQr(await getLearningPaymentQr(tenantId, studentId, invoice.id)); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }
  return (
    <Card className="p-4">
      <div className="flex items-start justify-between gap-3"><div><p className="font-bold">{invoice.invoiceNumber}</p><p className="mt-1 text-sm text-slate-500">Kỳ từ {formatDate(invoice.periodStart)}</p></div><span className={`rounded-full px-2 py-1 text-xs font-bold ${paymentTone(invoice.paymentStatus)}`}>{PAYMENT_LABELS[invoice.paymentStatus]}</span></div>
      <dl className="mt-4 grid grid-cols-2 gap-2 text-sm"><div><dt className="text-slate-500">Phải thu</dt><dd className="font-bold">{formatVndAmount(invoice.payableTotal)}</dd></div><div><dt className="text-slate-500">Còn lại</dt><dd className="font-bold text-red-800">{formatVndAmount(invoice.outstandingTotal)}</dd></div></dl>
      <Button variant="secondary" className="mt-4 w-full" onClick={() => void toggleDetail()} disabled={isLoading}>{isLoading ? "Đang tải…" : detail ? "Ẩn chi tiết" : "Xem chi tiết"}</Button>
      {invoice.paymentStatus !== "PAID" ? <Button className="mt-2 w-full" onClick={() => void showPaymentQr()} disabled={isLoading}>{paymentQr ? "Cập nhật VietQR" : "Thanh toán bằng VietQR"}</Button> : null}
      {error ? <div className="mt-3">{error instanceof ApiError && error.status === 409 ? <Alert>Trung tâm chưa cấu hình tài khoản nhận tiền hoặc hóa đơn không còn khoản phải thu.</Alert> : <ErrorNotice error={error} />}</div> : null}{detail ? <InvoiceDetail detail={detail} /> : null}
      {paymentQr ? <div className="mt-3 rounded-xl border border-cyan-200 bg-cyan-50 p-3"><img className="mx-auto aspect-square w-56 rounded-lg bg-white p-2" src={learningPaymentQrImageUrl(tenantId, studentId, invoice.id)} alt={`Mã QR thanh toán ${paymentQr.invoiceNumber}`} /><dl className="mt-3 space-y-1 text-sm"><div className="flex justify-between gap-3"><dt>Số tiền</dt><dd className="font-bold">{formatVndAmount(paymentQr.amount)}</dd></div><div className="flex justify-between gap-3"><dt>Người nhận</dt><dd className="font-bold text-right">{paymentQr.accountName}</dd></div><div className="flex justify-between gap-3"><dt>Số tài khoản</dt><dd>{paymentQr.accountNumber}</dd></div><div className="flex justify-between gap-3"><dt>Nội dung</dt><dd className="font-mono font-bold">{paymentQr.transferNote}</dd></div></dl><p className="mt-3 text-xs text-amber-900">Hãy mở lại mã để cập nhật số tiền nếu đã thanh toán một phần.</p></div> : null}
    </Card>
  );
}

function InvoicePanel({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const [items, setItems] = useState<LearningInvoice[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { let mounted = true; listLearningInvoices(tenantId, studentId).then((value) => { if (mounted) setItems(value.items); }).catch((reason: unknown) => { if (mounted) setError(reason); }).finally(() => { if (mounted) setIsLoading(false); }); return () => { mounted = false; }; }, [studentId, tenantId]);
  return <section aria-labelledby="invoice-heading"><h2 id="invoice-heading" className="text-xl font-black">Hóa đơn</h2><div className="mt-4">{isLoading ? <Spinner label="Đang tải hóa đơn" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Chưa có hóa đơn đã phát hành.</Alert> : null}<div className="grid gap-3">{items.map((invoice) => <InvoiceCard key={invoice.id} tenantId={tenantId} studentId={studentId} invoice={invoice} />)}</div></div></section>;
}

function PaymentPanel({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const [items, setItems] = useState<LearningPayment[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { let mounted = true; listLearningPayments(tenantId, studentId).then((value) => { if (mounted) setItems(value.items); }).catch((reason: unknown) => { if (mounted) setError(reason); }).finally(() => { if (mounted) setIsLoading(false); }); return () => { mounted = false; }; }, [studentId, tenantId]);
  return <section aria-labelledby="payment-heading"><h2 id="payment-heading" className="text-xl font-black">Thanh toán</h2><div className="mt-4">{isLoading ? <Spinner label="Đang tải thanh toán" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Chưa có khoản thanh toán.</Alert> : null}<div className="grid gap-3">{items.map((payment) => <Card key={payment.id} className="p-4"><div className="flex items-start justify-between gap-3"><div><p className="font-bold">{formatVndAmount(payment.amount)}</p><p className="mt-1 text-sm text-slate-500">Ngày thu {formatDate(payment.receivedOn)}</p></div><span className="rounded-full bg-slate-100 px-2 py-1 text-xs font-bold">{payment.method === "CASH" ? "Tiền mặt" : "Chuyển khoản"}</span></div><div className="mt-3 border-t border-slate-200 pt-3"><p className="text-xs font-bold uppercase tracking-wide text-slate-500">Phân bổ</p>{payment.allocations.map((allocation) => <div key={allocation.invoiceId} className="mt-2 flex justify-between gap-3 text-sm"><span>{allocation.invoiceNumber}</span><strong>{formatVndAmount(allocation.amount)}</strong></div>)}</div></Card>)}</div></div></section>;
}

export function LearningChildPanels({ tenantId, child }: { tenantId: string; child: LearningChild }) {
  return (
    <div className="mt-6 space-y-8 border-t border-slate-200 pt-6">
      <div><p className="text-xs font-bold uppercase tracking-widest text-slate-500">Đang xem</p><h2 className="mt-1 text-2xl font-black">{child.fullName}</h2>{child.classes.length ? <p className="mt-2 text-sm text-slate-600">{child.classes.map((item) => item.className).join(" · ")}</p> : null}</div>
      <SchedulePanel tenantId={tenantId} studentId={child.studentId} />
      <AttendancePanel tenantId={tenantId} studentId={child.studentId} />
      <InvoicePanel tenantId={tenantId} studentId={child.studentId} />
      <PaymentPanel tenantId={tenantId} studentId={child.studentId} />
    </div>
  );
}
