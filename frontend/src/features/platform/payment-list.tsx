"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, buttonClass, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog } from "@/components/ui/dialog";
import { Icon } from "@/components/ui/icon";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { useToast } from "@/components/ui/toast";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDate, formatDateTime, formatVndAmount } from "@/lib/utils";
import { downloadPaymentsCsv, listSaasPayments, voidSaasPayment } from "@/services/payment-service";
import { PLATFORM_BILLING_READ, PLATFORM_BILLING_VOID } from "@/types/auth";
import type { PaymentVoidReason, SaasPayment, SaasPaymentPage } from "@/types/payment";

import { ExportButton } from "./export-button";
import { PaymentReceipt } from "./payment-receipt";
import { usePlatformPermission } from "./platform-access";
import { RecordPaymentForm } from "./record-payment-form";

export const PAYMENT_METHOD_LABELS = { CASH: "Tiền mặt", BANK_TRANSFER: "Chuyển khoản" } as const;

const VOID_REASONS: Record<PaymentVoidReason, string> = {
  WRONG_AMOUNT: "Ghi sai số tiền hoặc gói",
  WRONG_CENTER: "Ghi nhầm trung tâm",
  DUPLICATE: "Ghi trùng",
  REFUNDED: "Đã hoàn tiền",
  OTHER: "Lý do khác",
};

/** `embedded` = nằm trong hồ sơ trung tâm: không có tiêu đề trang và liên kết "xem tất cả" riêng. */
export function PaymentList({ tenantId, embedded = false }: { tenantId?: string; embedded?: boolean }) {
  const canView = usePlatformPermission(PLATFORM_BILLING_READ);
  const canVoid = usePlatformPermission(PLATFORM_BILLING_VOID);
  const [month, setMonth] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<SaasPaymentPage>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [voiding, setVoiding] = useState<SaasPayment>();
  const [viewing, setViewing] = useState<SaasPayment>();
  const [isRecording, setIsRecording] = useState(false);
  const notify = useToast();
  const [reason, setReason] = useState<PaymentVoidReason>("WRONG_AMOUNT");
  const [voidError, setVoidError] = useState<unknown>();
  const [notice, setNotice] = useState<{ tone: "success" | "warning"; text: string }>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listSaasPayments({ tenantId, month, page, size: 20 }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsLoading(false);
    }
  }, [tenantId, month, page]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  async function confirmVoid(event: FormEvent) {
    event.preventDefault();
    if (!voiding) return;
    setIsSubmitting(true);
    setVoidError(undefined);
    try {
      const outcome = await voidSaasPayment(voiding.id, reason);
      setNotice(outcome.subscriptionRestored
        ? { tone: "success", text: `Đã hủy khoản thu của ${voiding.tenantName}. Gói đã trở về như trước khi ghi khoản này.` }
        : { tone: "warning", text: `Đã hủy khoản thu của ${voiding.tenantName}. Gói đã được đổi sau đó nên KHÔNG tự hoàn lại, hãy kiểm tra ngày hết hạn của trung tâm.` });
      setVoiding(undefined);
      await load();
    } catch (failure) {
      setVoidError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!canView) return <Alert>Tài khoản không có quyền xem thanh toán.</Alert>;

  const newHref = tenantId ? `/platform/payments/new?tenant=${tenantId}` : "/platform/payments/new";

  return (
    <div>
      {embedded ? (
        <h2 className="mb-2">Các khoản đã thu{result ? ` · còn hiệu lực ${formatVndAmount(result.totalAmount)}` : ""}</h2>
      ) : (
        <PageHeader
          title="Thanh toán"
          meta={result ? `${result.totalItems} khoản · còn hiệu lực ${formatVndAmount(result.totalAmount)}` : undefined}
          actions={(
            <>
              <ExportButton fileName={`thu-thue-bao${month ? `-${month}` : ""}.csv`} load={() => downloadPaymentsCsv({ tenantId, month })} />
              <DrawerLink className={buttonClass("primary", "sm")} href={newHref} onOpen={() => setIsRecording(true)}><Icon name="plus" />Ghi thu</DrawerLink>
            </>
          )}
        />
      )}

      <Card className="p-3">
        <label htmlFor="payment-month" className="block text-sm font-semibold">Tháng nhận tiền</label>
        <Input id="payment-month" type="month" className="mt-1 md:w-72" value={month} onChange={(event) => { setMonth(event.target.value); setPage(0); }} />
        <p className="mt-1 text-xs text-muted">Để trống để xem tất cả. Đây là tiền thuê bao ClassOS, không phải học phí của trung tâm.</p>
        {tenantId && !embedded ? <p className="mt-1 text-sm">Đang xem một trung tâm. <Link className="ui-link" href="/platform/payments">Xem tất cả</Link></p> : null}
      </Card>

      {notice ? <Alert className="mt-3" tone={notice.tone}>{notice.text}</Alert> : null}

      {isRecording ? (
        <Dialog title="Ghi thu" onClose={() => setIsRecording(false)}>
          <RecordPaymentForm
            tenantId={tenantId}
            onSaved={(payment) => {
              notify(`Đã ghi thu ${formatVndAmount(payment.amount)} của ${payment.tenantName}${payment.endsOn ? `, dùng đến hết ngày ${formatDate(payment.endsOn)}` : ""}.`);
              setIsRecording(false);
              void load();
            }}
          />
        </Dialog>
      ) : null}
      {viewing ? (
        <Dialog size="wide" title={`Phiếu thu ${viewing.code}`} fullHref={`/platform/payments/${viewing.id}`} onClose={() => setViewing(undefined)}>
          <PaymentReceipt id={viewing.id} />
        </Dialog>
      ) : null}

      {voiding ? (
        <Dialog variant="center" title={`Hủy khoản thu ${formatVndAmount(voiding.amount)} của ${voiding.tenantName}`} onClose={() => setVoiding(undefined)}>
          <form onSubmit={confirmVoid}>
            <p className="text-sm text-muted">Khoản thu vẫn nằm trong danh sách với trạng thái đã hủy. Gói trở về như trước nếu chưa bị đổi sau đó.</p>
            <label htmlFor="void-reason" className="mt-3 block text-sm font-semibold">Lý do</label>
            <select id="void-reason" className="mt-1 w-full md:w-72" value={reason} onChange={(event) => setReason(event.target.value as PaymentVoidReason)} disabled={isSubmitting}>
              {Object.entries(VOID_REASONS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
            {voidError ? <div className="mt-3"><ErrorNotice error={voidError} /></div> : null}
            <div className="mt-3 flex flex-wrap gap-3">
              <Button type="submit" variant="danger" icon="ban" disabled={isSubmitting}>{isSubmitting ? "Đang hủy…" : "Xác nhận hủy"}</Button>
              <Button variant="secondary" disabled={isSubmitting} onClick={() => setVoiding(undefined)}>Giữ lại</Button>
            </div>
          </form>
        </Dialog>
      ) : null}

      <div className="mt-5" aria-live="polite">
        {isLoading && !result ? <Spinner label="Đang tải thanh toán" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Chưa có khoản thu nào.</Alert> : null}
      </div>

      {!error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead>
                <tr><th>Trung tâm</th><th>Gói</th><th>Số tiền</th><th>Ngày nhận</th><th>Gói hết hạn</th><th>Người ghi</th><th>Trạng thái</th></tr>
              </thead>
              <tbody>
                {result.items.map((item) => (
                  <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                    <td>
                      <Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link>
                      {item.note ? <span className="block text-muted">{item.note}</span> : null}
                    </td>
                    <td>{item.planName}<span className="block text-muted">{item.months} tháng</span></td>
                    <td>
                      <span className={item.status === "VOIDED" ? "line-through" : "font-semibold"}>{formatVndAmount(item.amount)}</span>
                      <span className="block text-muted">{PAYMENT_METHOD_LABELS[item.method]}</span>
                    </td>
                    <td>{formatDate(item.receivedOn)}</td>
                    <td>{item.endsOn ? formatDate(item.endsOn) : "—"}</td>
                    <td>{item.recordedByName ?? "—"}<span className="block text-muted">{formatDateTime(item.recordedAt)}</span></td>
                    <td>
                      <DrawerLink className={buttonClass("ghost", "sm", "ui-button--icon mr-1")} href={`/platform/payments/${item.id}`} aria-label={`Phiếu thu ${item.code}`} title="Phiếu thu" onOpen={() => setViewing(item)}><Icon name="invoice" /></DrawerLink>
                      {item.status === "VOIDED" ? (
                        <><Badge tone="danger">Đã hủy</Badge><span className="block text-muted">{item.voidReason ? VOID_REASONS[item.voidReason] : ""}</span></>
                      ) : canVoid ? (
                        <IconButton icon="ban" label="Hủy khoản này" onClick={() => { setVoiding(item); setVoidError(undefined); setNotice(undefined); }} />
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="khoản" onPage={setPage} />
        </>
      ) : null}
    </div>
  );
}
