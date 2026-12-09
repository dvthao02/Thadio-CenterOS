"use client";

/* eslint-disable @next/next/no-img-element -- VietQR là SVG xác thực cùng origin, cần tải trực tiếp bằng cookie. */

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Badge, type BadgeTone } from "@/components/ui/badge";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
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

function sessionTone(status: ClassSessionStatus): BadgeTone {
  if (status === "CANCELLED") return "danger";
  if (status === "COMPLETED") return "success";
  return "info";
}

function paymentTone(status: PaymentStatus): BadgeTone {
  if (status === "PAID") return "success";
  if (status === "PARTIAL") return "warning";
  return "danger";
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
      <div className="flex items-center justify-between gap-3"><h2 id="schedule-heading">Lịch học</h2><span className="text-xs text-muted">30 ngày tới</span></div>
      <div className="mt-3 grid grid-cols-2 gap-3">
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="schedule-from">Từ ngày</label><Input id="schedule-from" type="date" value={from} onChange={(event) => setFrom(event.target.value)} /></div>
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="schedule-to">Đến ngày</label><Input id="schedule-to" type="date" value={to} onChange={(event) => setTo(event.target.value)} /></div>
      </div>
      <div className="mt-4" aria-live="polite">{isLoading ? <Spinner label="Đang tải lịch học" /> : null}{error ? <ErrorNotice error={error} /> : null}</div>
      {!isLoading && !error && data?.items.length === 0 ? <Alert>Không có buổi học trong khoảng ngày đã chọn.</Alert> : null}
      {!isLoading && !error ? <div className="grid gap-3">{data?.items.map((item) => (
        <Card key={item.sessionId} className="p-4">
          <div className="flex items-start justify-between gap-3"><div><p className="font-semibold">{item.className}</p><p className="mt-1 text-sm text-muted">{formatDateTime(item.startsAt)} – {new Intl.DateTimeFormat("vi-VN", { timeStyle: "short" }).format(new Date(item.endsAt))}</p></div><Badge tone={sessionTone(item.status)}>{SESSION_LABELS[item.status]}</Badge></div>
          {item.status === "CANCELLED" ? <p className="mt-3 rounded-control bg-danger-soft p-3 text-sm text-danger"><span className="font-semibold">Lý do hủy:</span> {item.cancelReason || "Chưa có lý do"}</p> : null}
          {item.note ? <p className="mt-2 text-sm text-muted">{item.note}</p> : null}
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
      <h2 id="attendance-heading">Chuyên cần</h2>
      <div className="mt-3 grid grid-cols-2 gap-3">
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="attendance-from">Từ ngày</label><Input id="attendance-from" type="date" value={from} onChange={(event) => setFrom(event.target.value)} /></div>
        <div><label className="mb-1 block text-xs font-semibold" htmlFor="attendance-to">Đến ngày</label><Input id="attendance-to" type="date" value={to} onChange={(event) => setTo(event.target.value)} /></div>
      </div>
      <div className="mt-4" aria-live="polite">{isLoading ? <Spinner label="Đang tải chuyên cần" /> : null}{error ? <ErrorNotice error={error} /> : null}</div>
      {!isLoading && !error && data ? (
        <>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            {[["Có mặt", data.totals.present], ["Đi muộn", data.totals.late], ["Vắng có phép", data.totals.absentExcused], ["Vắng không phép", data.totals.absentUnexcused]].map(([label, value]) => <Card key={String(label)} className="p-3 text-center"><p className="text-2xl font-semibold text-primary-strong">{value}</p><p className="mt-1 text-xs text-muted">{label}</p></Card>)}
          </div>
          {data.items.length === 0 ? <Alert className="mt-3">Chưa có buổi đã chốt trong khoảng ngày này.</Alert> : <div className="mt-3 divide-y divide-line overflow-hidden rounded-card border border-line bg-surface">{data.items.map((item) => <div key={item.sessionId} className="flex items-start justify-between gap-3 p-4"><div><p className="font-semibold">{item.className}</p><p className="mt-1 text-sm text-muted">{formatDateTime(item.startsAt)}</p></div><span className="text-right text-sm font-semibold text-ink">{ATTENDANCE_LABELS[item.status]}</span></div>)}</div>}
        </>
      ) : null}
    </section>
  );
}

function InvoiceDetail({ detail }: { detail: LearningInvoiceDetail }) {
  return (
    <div className="mt-3 rounded-control bg-subtle p-3">
      <h4 className="font-semibold">Dòng học phí và điều chỉnh</h4>
      <div className="mt-2 divide-y divide-line">{detail.items.map((item, index) => <div key={`${item.description}-${index}`} className="py-2 text-sm"><div className="flex justify-between gap-3"><span>{item.description}</span><strong>{formatVndAmount(item.amount)}</strong></div><p className="mt-1 text-xs text-muted">{item.className} · {item.quantity} × {formatVndAmount(item.unitAmount)}</p></div>)}</div>
      {detail.adjustments.length ? <div className="mt-3 border-t border-line-strong pt-2">{detail.adjustments.map((item, index) => <div key={`${item.createdAt}-${index}`} className="flex justify-between gap-3 py-1 text-sm"><span>Điều chỉnh: {item.reason}</span><strong>{formatVndAmount(item.amount)}</strong></div>)}</div> : null}
    </div>
  );
}

function InvoiceCard({ tenantId, studentId, invoice }: { tenantId: string; studentId: string; invoice: LearningInvoice }) {
  const [detail, setDetail] = useState<LearningInvoiceDetail>();
  const [paymentQr, setPaymentQr] = useState<LearningPaymentQr>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(false);
  async function showDetail() {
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
      <div className="flex items-start justify-between gap-3"><div><p className="font-semibold">{invoice.invoiceNumber}</p><p className="mt-1 text-sm text-muted">Kỳ từ {formatDate(invoice.periodStart)}</p></div><Badge tone={paymentTone(invoice.paymentStatus)}>{PAYMENT_LABELS[invoice.paymentStatus]}</Badge></div>
      <dl className="mt-4 grid grid-cols-2 gap-2 text-sm"><div><dt className="text-muted">Phải thu</dt><dd className="font-semibold">{formatVndAmount(invoice.payableTotal)}</dd></div><div><dt className="text-muted">Còn lại</dt><dd className="font-semibold text-danger">{formatVndAmount(invoice.outstandingTotal)}</dd></div></dl>
      <div className="mt-4 grid gap-2">
        {invoice.paymentStatus !== "PAID" ? <Button icon="wallet" className="w-full" onClick={() => void showPaymentQr()} disabled={isLoading}>Thanh toán bằng VietQR</Button> : null}
        <Button variant="secondary" icon="eye" className="w-full" onClick={() => void showDetail()} disabled={isLoading}>{isLoading ? "Đang tải…" : "Xem chi tiết"}</Button>
      </div>
      {error ? <div className="mt-3">{error instanceof ApiError && error.status === 409 ? <Alert>Trung tâm chưa cấu hình tài khoản nhận tiền hoặc hóa đơn không còn khoản phải thu.</Alert> : <ErrorNotice error={error} />}</div> : null}
      {detail ? <Dialog title={`Hóa đơn ${invoice.invoiceNumber}`} onClose={() => setDetail(undefined)}><InvoiceDetail detail={detail} /></Dialog> : null}
      {paymentQr ? (
        <Dialog title={`Thanh toán ${paymentQr.invoiceNumber}`} onClose={() => setPaymentQr(undefined)}>
          <img className="mx-auto aspect-square w-56 rounded-control border border-line bg-surface p-2" src={learningPaymentQrImageUrl(tenantId, studentId, invoice.id)} alt={`Mã QR thanh toán ${paymentQr.invoiceNumber}`} />
          <dl className="mt-3 space-y-1 text-sm"><div className="flex justify-between gap-3"><dt>Số tiền</dt><dd className="font-semibold">{formatVndAmount(paymentQr.amount)}</dd></div><div className="flex justify-between gap-3"><dt>Người nhận</dt><dd className="text-right font-semibold">{paymentQr.accountName}</dd></div><div className="flex justify-between gap-3"><dt>Số tài khoản</dt><dd>{paymentQr.accountNumber}</dd></div><div className="flex justify-between gap-3"><dt>Nội dung</dt><dd className="font-mono font-semibold">{paymentQr.transferNote}</dd></div></dl>
          <p className="mt-3 text-xs text-warning">Hãy mở lại mã để cập nhật số tiền nếu đã thanh toán một phần.</p>
        </Dialog>
      ) : null}
    </Card>
  );
}

function InvoicePanel({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const [items, setItems] = useState<LearningInvoice[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { let mounted = true; listLearningInvoices(tenantId, studentId).then((value) => { if (mounted) setItems(value.items); }).catch((reason: unknown) => { if (mounted) setError(reason); }).finally(() => { if (mounted) setIsLoading(false); }); return () => { mounted = false; }; }, [studentId, tenantId]);
  return <section aria-labelledby="invoice-heading"><h2 id="invoice-heading">Hóa đơn</h2><div className="mt-4">{isLoading ? <Spinner label="Đang tải hóa đơn" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Chưa có hóa đơn đã phát hành.</Alert> : null}<div className="grid gap-3">{items.map((invoice) => <InvoiceCard key={invoice.id} tenantId={tenantId} studentId={studentId} invoice={invoice} />)}</div></div></section>;
}

function PaymentPanel({ tenantId, studentId }: { tenantId: string; studentId: string }) {
  const [items, setItems] = useState<LearningPayment[]>([]); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true);
  useEffect(() => { let mounted = true; listLearningPayments(tenantId, studentId).then((value) => { if (mounted) setItems(value.items); }).catch((reason: unknown) => { if (mounted) setError(reason); }).finally(() => { if (mounted) setIsLoading(false); }); return () => { mounted = false; }; }, [studentId, tenantId]);
  return <section aria-labelledby="payment-heading"><h2 id="payment-heading">Thanh toán</h2><div className="mt-4">{isLoading ? <Spinner label="Đang tải thanh toán" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && items.length === 0 ? <Alert>Chưa có khoản thanh toán.</Alert> : null}<div className="grid gap-3">{items.map((payment) => <Card key={payment.id} className="p-4"><div className="flex items-start justify-between gap-3"><div><p className="font-semibold">{formatVndAmount(payment.amount)}</p><p className="mt-1 text-sm text-muted">Ngày thu {formatDate(payment.receivedOn)}</p></div><Badge>{payment.method === "CASH" ? "Tiền mặt" : "Chuyển khoản"}</Badge></div><div className="mt-3 border-t border-line pt-3"><p className="text-xs font-semibold uppercase tracking-wide text-muted">Phân bổ</p>{payment.allocations.map((allocation) => <div key={allocation.invoiceId} className="mt-2 flex justify-between gap-3 text-sm"><span>{allocation.invoiceNumber}</span><strong>{formatVndAmount(allocation.amount)}</strong></div>)}</div></Card>)}</div></div></section>;
}

const SECTIONS = [
  { id: "schedule", label: "Lịch học" },
  { id: "attendance", label: "Chuyên cần" },
  { id: "invoices", label: "Hóa đơn" },
  { id: "payments", label: "Thanh toán" },
] as const;

export function LearningChildPanels({ tenantId, child }: { tenantId: string; child: LearningChild }) {
  const [section, setSection] = useState<(typeof SECTIONS)[number]["id"]>("schedule");
  const props = { tenantId, studentId: child.studentId };
  return (
    <div className="space-y-3">
      {child.classes.length ? <p className="text-sm text-muted">{child.classes.map((item) => item.className).join(" · ")}</p> : null}
      <Tabs label="Thông tin học viên" items={[...SECTIONS]} active={section} onChange={setSection} />
      {section === "schedule" ? <SchedulePanel {...props} /> : null}
      {section === "attendance" ? <AttendancePanel {...props} /> : null}
      {section === "invoices" ? <InvoicePanel {...props} /> : null}
      {section === "payments" ? <PaymentPanel {...props} /> : null}
    </div>
  );
}
