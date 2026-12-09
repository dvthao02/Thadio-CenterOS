"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { buttonClass, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Icon } from "@/components/ui/icon";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { downloadBlob, formatVndAmount } from "@/lib/utils";
import { downloadReceivablesCsv, getReceivables } from "@/services/finance-service";
import type { ReceivablesReport } from "@/types/management";

import { StudentDetail } from "../students/student-detail";
import { PaymentDrawer } from "./payment-form";
import { ReminderDialog } from "./reminder-dialog";

export function Receivables() {
  const { membership } = useSelectedMembership();
  const [tenantId, setTenantId] = useState("");
  const [periodFrom, setPeriodFrom] = useState("");
  const [periodTo, setPeriodTo] = useState("");
  const [report, setReport] = useState<ReceivablesReport>();
  const [reminding, setReminding] = useState<{ studentId: string; studentName: string }>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [isExporting, setIsExporting] = useState(false);
  const [viewing, setViewing] = useState<{ studentId: string; studentName: string }>();
  const [paying, setPaying] = useState<string>();

  const load = useCallback(async (selected?: string) => {
    const active = selected || tenantId;
    if (!active) return;
    setIsLoading(true); setError(undefined);
    try { setReport(await getReceivables(active, { periodFrom, periodTo })); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [periodFrom, periodTo, tenantId]);

  useEffect(() => {
    const timer = setTimeout(() => {
      const selected = getSelectedTenantId();
      if (!selected) { setIsLoading(false); return; }
      setTenantId(selected); void load(selected);
    }, 0);
    return () => clearTimeout(timer);
  }, [load]);

  async function exportCsv() {
    setIsExporting(true); setError(undefined);
    try { downloadBlob(await downloadReceivablesCsv(tenantId, { periodFrom, periodTo }), "bao-cao-cong-no.csv"); }
    catch (reason) { setError(reason); }
    finally { setIsExporting(false); }
  }

  const can = (permission: string) => membership?.permissions.includes(permission) ?? false;

  return (
    <div>
      <PageHeader title="Công nợ học phí" actions={<IconButton icon="download" label={isExporting ? "Đang tải…" : "Tải CSV"} variant="secondary" disabled={isExporting} onClick={() => void exportCsv()} />} />
      <div className="flex flex-col gap-2 sm:flex-row sm:items-end">
        <label className="grid gap-1 text-sm font-semibold">Từ kỳ<Input type="month" value={periodFrom} onChange={(event) => setPeriodFrom(event.target.value)} /></label>
        <label className="grid gap-1 text-sm font-semibold">Đến kỳ<Input type="month" value={periodTo} onChange={(event) => setPeriodTo(event.target.value)} /></label>
      </div>
      {isLoading && !report ? <div className="mt-3"><Spinner label="Đang tải báo cáo công nợ" /></div> : null}
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {report ? (
        <>
          <div className="ui-kpi-grid mt-3">
            <div className="ui-kpi"><span>Học viên còn nợ</span><strong>{report.totals.studentCount}</strong></div>
            <div className="ui-kpi"><span>Tổng phải thu</span><strong>{formatVndAmount(report.totals.payableTotal)}</strong></div>
            <div className="ui-kpi"><span>Tổng còn phải thu</span><strong className="text-danger">{formatVndAmount(report.totals.outstandingTotal)}</strong></div>
          </div>
          {report.items.length === 0 ? <div className="mt-3"><Alert>Không có công nợ trong phạm vi đã chọn.</Alert></div> : (
            <div className="ui-table-wrap mt-3">
              <table className="ui-table ui-table--stack">
                <thead><tr><th>Học viên</th><th className="ui-num">Số hóa đơn</th><th>Kỳ cũ nhất</th><th className="ui-num">Còn phải thu</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
                <tbody>
                  {report.items.map((item) => (
                    <tr key={item.studentId} className="ui-row-open" onClick={rowOpen(() => setViewing(item))}>
                      <td data-label="Học viên"><DrawerLink className="ui-link" href={`/manage/students/${item.studentId}`} onOpen={() => setViewing(item)}>{item.studentName}</DrawerLink></td>
                      <td className="ui-num" data-label="Số hóa đơn">{item.invoiceCount}</td>
                      <td data-label="Kỳ cũ nhất">{item.oldestPeriod}</td>
                      <td className="ui-num font-semibold text-danger" data-label="Còn phải thu">{formatVndAmount(item.outstandingTotal)}</td>
                      <td className="ui-num">
                        <span className="inline-flex gap-2">
                          {can("tuition.read") ? <IconButton icon="bell" label="Nhắc phí" variant="secondary" onClick={() => setReminding(item)} /> : null}
                          {can("payment.record") ? <DrawerLink className={buttonClass("primary", "sm")} href={`/manage/payments?studentId=${item.studentId}`} onOpen={() => setPaying(item.studentId)}><Icon name="wallet" />Thu tiền</DrawerLink> : null}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {report.totalItems > report.items.length ? <p className="mt-2 text-sm text-muted">Đang hiện {report.items.length} học viên nợ nhiều nhất trong {report.totalItems}. Tải CSV để xem đủ.</p> : null}
        </>
      ) : null}
      {viewing ? (
        <Dialog size="wide" key={viewing.studentId} title={viewing.studentName} fullHref={`/manage/students/${viewing.studentId}`} onClose={() => { setViewing(undefined); void load(); }}>
          <StudentDetail studentId={viewing.studentId} />
        </Dialog>
      ) : null}
      {paying ? <PaymentDrawer tenantId={tenantId} studentId={paying} onRecorded={() => void load()} onClose={() => setPaying(undefined)} /> : null}
      {reminding ? <ReminderDialog tenantId={tenantId} studentId={reminding.studentId} studentName={reminding.studentName} canSeeGuardians={can("guardian.read")} onClose={() => setReminding(undefined)} /> : null}
    </div>
  );
}
