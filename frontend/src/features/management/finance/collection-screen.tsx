"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, buttonClass, IconButton } from "@/components/ui/button";
import { Icon } from "@/components/ui/icon";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { formatDateTime, formatVndAmount, toLocalDateInput } from "@/lib/utils";
import { listClasses } from "@/services/class-service";
import { createInvoiceDraftBatch, getCollection, issueInvoiceBatch } from "@/services/finance-service";
import type { Classroom, Collection, CollectionItem, IssueBatchResult } from "@/types/management";

import { monthLabel, PAYMENT_STATUS_LABELS, PAYMENT_STATUS_TONES } from "./finance-presenter";
import { InvoiceDrawer } from "./invoice-detail";
import { NoticeDialog } from "./notice-dialog";
import { PaymentDrawer } from "./payment-form";

/** Hóa đơn chỉ phát hành được khi kỳ đã kết thúc, nên mặc định mở tháng trước. */
function previousMonth(): string {
  const now = new Date();
  return toLocalDateInput(new Date(now.getFullYear(), now.getMonth() - 1, 1)).slice(0, 7);
}

/** Thu học phí một kỳ: tính nháp, phát hành hàng loạt, rồi báo phí từng phụ huynh. */
export function CollectionScreen() {
  const { membership } = useSelectedMembership();
  const tenantId = membership?.tenantId;
  const can = (permission: string) => membership?.permissions.includes(permission) ?? false;
  const [period, setPeriod] = useState(previousMonth);
  const [classId, setClassId] = useState("");
  const [classes, setClasses] = useState<Classroom[]>([]);
  const [data, setData] = useState<Collection>();
  const [error, setError] = useState<unknown>();
  const [draftNote, setDraftNote] = useState("");
  const [issueResult, setIssueResult] = useState<IssueBatchResult>();
  const [confirming, setConfirming] = useState<"draft" | "issue">();
  const [queue, setQueue] = useState<{ ids: string[]; index: number }>();
  const [viewing, setViewing] = useState<{ id: string; studentName: string }>();
  const [paying, setPaying] = useState<string>();

  const load = useCallback(async () => {
    if (!tenantId || !period) return;
    setError(undefined);
    try { setData(await getCollection(tenantId, period, classId)); }
    catch (reason) { setData(undefined); setError(reason); }
  }, [classId, period, tenantId]);

  useEffect(() => { const timer = setTimeout(() => { void load(); }, 0); return () => clearTimeout(timer); }, [load]);
  useEffect(() => {
    if (!tenantId) return;
    listClasses(tenantId, { status: "ACTIVE", size: 100 }).then((value) => setClasses(value.items)).catch(() => undefined);
  }, [tenantId]);

  function changeFilter(next: () => void) {
    next();
    setData(undefined);
    setDraftNote("");
    setIssueResult(undefined);
  }

  const items = data?.items ?? [];
  const drafts = items.filter((item) => item.status === "DRAFT");
  const issued = items.filter((item) => item.status === "ISSUED");
  const unpaid = issued.filter((item) => item.paymentStatus !== "PAID");
  const notNotified = unpaid.filter((item) => !item.lastNotifiedAt);
  const needConfirmation = issueResult?.skipped.filter((item) => item.needsConfirmation) ?? [];
  const current = queue ? items.find((item) => item.id === queue.ids[queue.index]) : undefined;
  const scope = classes.find((item) => item.id === classId)?.name;
  const scopeLabel = scope ? `lớp ${scope}` : "tất cả lớp";

  async function draft() {
    const result = await createInvoiceDraftBatch(tenantId!, period, classId);
    setDraftNote(`Đã tạo ${result.created}, tính lại ${result.refreshed}, giữ nguyên ${result.skippedIssued} hóa đơn đã phát hành; ${result.skippedEmpty} học viên không có khoản tính.`);
    setIssueResult(undefined);
    setConfirming(undefined);
    await load();
  }

  async function issue(targets: CollectionItem[], acceptWarnings: boolean) {
    const result = await issueInvoiceBatch(tenantId!, targets.map((item) => ({ id: item.id, version: item.version })), acceptWarnings);
    setIssueResult(result);
    setDraftNote("");
    setConfirming(undefined);
    await load();
  }

  async function issueWithWarnings() {
    setError(undefined);
    try {
      await issue(drafts.filter((item) => needConfirmation.some((skipped) => skipped.invoiceId === item.id)), true);
    }
    catch (reason) { setError(reason); }
  }

  function recorded(invoiceId: string, notifiedAt: string) {
    setData((value) => value && { ...value, items: value.items.map((item) => item.id === invoiceId ? { ...item, lastNotifiedAt: notifiedAt } : item) });
  }

  function next() {
    setQueue((value) => value && value.index + 1 < value.ids.length ? { ids: value.ids, index: value.index + 1 } : undefined);
  }

  return (
    <div>
      <PageHeader title="Thu theo đợt" meta={`Kỳ ${monthLabel(period)}`} />
      <div className="grid gap-2 sm:max-w-md sm:grid-cols-2">
        <Input aria-label="Kỳ thu" type="month" value={period} onChange={(event) => { if (event.target.value) changeFilter(() => setPeriod(event.target.value)); }} />
        <select aria-label="Lớp" value={classId} onChange={(event) => changeFilter(() => setClassId(event.target.value))}>
          <option value="">Tất cả lớp</option>
          {classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select>
      </div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!data && !error ? <div className="mt-3"><Spinner label="Đang tải đợt thu" /></div> : null}

      {data ? (
        <>
          <Card className="mt-3 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2>1. Tính và phát hành</h2>
                <p className="mt-1 text-sm text-muted">{drafts.length} hóa đơn nháp · {issued.length} đã phát hành{data.periodEnded ? "" : " · Kỳ chưa kết thúc nên chưa phát hành được"}</p>
              </div>
              <div className="flex flex-wrap gap-2">
                {can("tuition.manage") ? <Button variant="secondary" icon="refresh" onClick={() => setConfirming("draft")}>Tính nháp</Button> : null}
                {can("tuition.finalize") ? <Button icon="done" disabled={!drafts.length || !data.periodEnded} onClick={() => setConfirming("issue")}>Phát hành {drafts.length} nháp</Button> : null}
              </div>
            </div>
            {draftNote ? <div className="mt-3"><Alert tone="success">{draftNote}</Alert></div> : null}
            {issueResult ? (
              <div className="mt-3 grid gap-2">
                <Alert tone="success">Đã phát hành {issueResult.issued} hóa đơn.</Alert>
                {issueResult.skipped.length ? (
                  <Alert tone="danger">
                    <strong>Chưa phát hành {issueResult.skipped.length} hóa đơn:</strong>
                    <ul className="mt-1">
                      {issueResult.skipped.map((item) => (
                        <li key={item.invoiceId}>
                          <DrawerLink className="ui-link" href={`/manage/invoices/${item.invoiceId}`} onOpen={() => setViewing({ id: item.invoiceId, studentName: item.studentName })}>{item.studentName}</DrawerLink>
                          {": "}{item.needsConfirmation ? "còn cảnh báo khi tính, mở hóa đơn để xem." : item.reason}
                        </li>
                      ))}
                    </ul>
                  </Alert>
                ) : null}
                {needConfirmation.length ? <div><Button variant="secondary" onClick={() => void issueWithWarnings()}>Vẫn phát hành {needConfirmation.length} hóa đơn có cảnh báo</Button></div> : null}
              </div>
            ) : null}
            {drafts.length ? (
              <div className="ui-table-wrap mt-3">
                <table className="ui-table ui-table--stack">
                  <thead><tr><th>Học viên</th><th className="ui-num">Số tiền</th></tr></thead>
                  <tbody>
                    {drafts.map((item) => (
                      <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                        <td data-label="Học viên"><DrawerLink className="ui-link" href={`/manage/invoices/${item.id}`} onOpen={() => setViewing(item)}>{item.studentName}</DrawerLink></td>
                        <td className="ui-num font-semibold" data-label="Số tiền">{formatVndAmount(item.payableTotal)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : null}
          </Card>

          <Card className="mt-3 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2>2. Báo phí phụ huynh</h2>
                <p className="mt-1 text-sm text-muted">{unpaid.length} chưa thu đủ · {notNotified.length} chưa báo · {issued.length - unpaid.length} đã thu đủ</p>
              </div>
              {notNotified.length ? <Button icon="send" onClick={() => setQueue({ ids: notNotified.map((item) => item.id), index: 0 })}>Báo lần lượt ({notNotified.length})</Button> : null}
            </div>
            {!issued.length ? <p className="mt-3 text-sm text-muted">Chưa có hóa đơn phát hành trong kỳ này.</p> : (
              <div className="ui-table-wrap mt-3">
                <table className="ui-table ui-table--stack">
                  <thead><tr><th>Học viên</th><th className="ui-num">Còn phải thu</th><th>Thanh toán</th><th>Báo phí</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
                  <tbody>
                    {issued.map((item) => (
                      <tr key={item.id} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                        <td data-label="Học viên"><DrawerLink className="ui-link" href={`/manage/invoices/${item.id}`} onOpen={() => setViewing(item)}>{item.studentName}</DrawerLink></td>
                        <td className="ui-num font-semibold" data-label="Còn phải thu">{formatVndAmount(item.outstandingTotal)}</td>
                        <td data-label="Thanh toán">{item.paymentStatus ? <Badge tone={PAYMENT_STATUS_TONES[item.paymentStatus]}>{PAYMENT_STATUS_LABELS[item.paymentStatus]}</Badge> : "—"}</td>
                        <td data-label="Báo phí">{item.lastNotifiedAt ? `Đã báo ${formatDateTime(item.lastNotifiedAt)}` : "Chưa báo"}</td>
                        <td>
                          {item.paymentStatus !== "PAID" ? (
                            <div className="flex flex-wrap justify-end gap-2">
                              <IconButton icon="send" label="Soạn tin" variant="secondary" onClick={() => setQueue({ ids: [item.id], index: 0 })} />
                              {can("payment.record") ? <DrawerLink className={buttonClass("primary", "sm")} href={`/manage/payments?studentId=${item.studentId}`} onOpen={() => setPaying(item.studentId)}><Icon name="wallet" />Thu tiền</DrawerLink> : null}
                            </div>
                          ) : null}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </>
      ) : null}

      {viewing ? <InvoiceDrawer key={viewing.id} invoiceId={viewing.id} title={viewing.studentName} onClose={() => { setViewing(undefined); void load(); }} /> : null}
      {paying && tenantId ? <PaymentDrawer tenantId={tenantId} studentId={paying} onRecorded={() => void load()} onClose={() => setPaying(undefined)} /> : null}
      {confirming === "draft" ? (
        <ConfirmDialog title="Tính hóa đơn nháp" confirmLabel="Tính nháp" onConfirm={draft} onCancel={() => setConfirming(undefined)}>
          <p>Tạo hoặc tính lại nháp kỳ {monthLabel(period)} cho {scopeLabel} từ điểm danh và chính sách học phí hiện tại. Hóa đơn đã phát hành giữ nguyên.</p>
        </ConfirmDialog>
      ) : null}
      {confirming === "issue" ? (
        <ConfirmDialog title="Phát hành hóa đơn" confirmLabel={`Phát hành ${drafts.length} hóa đơn`} onConfirm={() => issue(drafts, false)} onCancel={() => setConfirming(undefined)}>
          <p>Phát hành {drafts.length} hóa đơn nháp kỳ {monthLabel(period)} của {scopeLabel}. Sau khi phát hành không sửa được dòng phí; sai thì phải điều chỉnh hoặc hủy từng hóa đơn. Hóa đơn còn cảnh báo được giữ lại để bạn xem trước.</p>
        </ConfirmDialog>
      ) : null}
      {queue && current && tenantId ? (
        <NoticeDialog
          key={current.id}
          tenantId={tenantId}
          period={period}
          item={current}
          position={queue.ids.length > 1 ? `Người ${queue.index + 1} trong ${queue.ids.length}` : undefined}
          canSeeGuardians={can("guardian.read")}
          canUseQr={can("payment.read")}
          canRecord={can("tuition.manage")}
          onRecorded={recorded}
          onNext={queue.index + 1 < queue.ids.length ? next : undefined}
          onClose={() => setQueue(undefined)}
        />
      ) : null}
    </div>
  );
}
