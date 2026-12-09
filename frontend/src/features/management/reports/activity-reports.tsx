"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { downloadBlob, formatVndAmount } from "@/lib/utils";
import { downloadAttendanceReportCsv, downloadCollectionsReportCsv, getAttendanceReport, getCollectionsReport } from "@/services/report-service";
import type { AttendanceReport, CollectionsReport } from "@/types/management";

import { formatReportMonth, validateReportDateRange } from "./report-presenter";

function isoDate(date: Date): string {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
}

/** Mặc định: từ đầu tháng hiện tại đến hôm nay (giờ máy người dùng). */
function defaultRange(): { from: string; to: string } {
  const today = new Date();
  return { from: isoDate(new Date(today.getFullYear(), today.getMonth(), 1)), to: isoDate(today) };
}

function ReportFrame<T>({ title, description, csvName, load, download, children }: {
  title: string; description: string; csvName: string;
  load: (tenantId: string, from: string, to: string) => Promise<T>;
  download: (tenantId: string, from: string, to: string) => Promise<Blob>;
  children: (data: T) => React.ReactNode;
}) {
  const [range, setRange] = useState(defaultRange);
  const [data, setData] = useState<T>();
  const [error, setError] = useState<unknown>();
  const [rangeError, setRangeError] = useState<string>();
  const [isBusy, setIsBusy] = useState(false);

  function check(): string | undefined {
    const problem = validateReportDateRange(range.from, range.to);
    setRangeError(problem);
    if (!getSelectedTenantId()) { setRangeError("Chưa chọn tổ chức."); return undefined; }
    return problem ? undefined : getSelectedTenantId() ?? undefined;
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    const tenantId = check();
    if (!tenantId) return;
    setIsBusy(true); setError(undefined);
    try { setData(await load(tenantId, range.from, range.to)); } catch (reason) { setError(reason); } finally { setIsBusy(false); }
  }

  async function exportCsv() {
    const tenantId = check();
    if (!tenantId) return;
    setIsBusy(true); setError(undefined);
    try { downloadBlob(await download(tenantId, range.from, range.to), csvName); } catch (reason) { setError(reason); } finally { setIsBusy(false); }
  }

  return (
    <div>
      <PageHeader title={title} />
      <p className="mb-3 text-muted">{description}</p>
      <form className="grid gap-3 sm:grid-cols-[1fr_1fr_auto_auto] sm:items-end" onSubmit={submit} noValidate>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="report-from">Từ ngày</label><Input id="report-from" type="date" value={range.from} onChange={(event) => setRange({ ...range, from: event.target.value })} /></div>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="report-to">Đến ngày</label><Input id="report-to" type="date" value={range.to} onChange={(event) => setRange({ ...range, to: event.target.value })} /></div>
        <Button type="submit" icon="eye" disabled={isBusy}>{isBusy ? "Đang tải…" : "Xem báo cáo"}</Button>
        <IconButton icon="download" label="Tải CSV" variant="secondary" size="md" disabled={isBusy} onClick={() => void exportCsv()} />
      </form>
      {rangeError ? <div className="mt-3"><Alert tone="danger">{rangeError}</Alert></div> : null}
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {isBusy && !data ? <div className="mt-5"><Spinner label="Đang tải báo cáo" /></div> : null}
      {data ? <div className="mt-5">{children(data)}</div> : null}
    </div>
  );
}

export function CollectionsReportScreen() {
  return (
    <ReportFrame<CollectionsReport>
      title="Thu tiền theo tháng" description="Tổng phiếu thu chưa hủy, chia theo tiền mặt và chuyển khoản, nhóm theo tháng của ngày thu."
      csvName="bao-cao-thu-tien.csv" load={getCollectionsReport} download={downloadCollectionsReportCsv}
    >
      {(report) => report.items.length === 0 ? <Alert>Không có khoản thu trong khoảng đã chọn.</Alert> : (
        <div className="ui-table-wrap">
          <table className="ui-table min-w-[560px]">
            <caption className="sr-only">Báo cáo thu tiền theo tháng</caption>
            <thead><tr><th>Tháng</th><th className="ui-num">Số phiếu</th><th className="ui-num">Tiền mặt</th><th className="ui-num">Chuyển khoản</th><th className="ui-num">Tổng</th></tr></thead>
            <tbody>
              {report.items.map((item) => <tr key={item.month}><td className="font-semibold">{formatReportMonth(item.month)}</td><td className="ui-num">{item.paymentCount}</td><td className="ui-num">{formatVndAmount(item.cashAmount)}</td><td className="ui-num">{formatVndAmount(item.bankTransferAmount)}</td><td className="ui-num font-semibold">{formatVndAmount(item.totalAmount)}</td></tr>)}
            </tbody>
            <tfoot><tr><td>Tổng cộng</td><td className="ui-num">{report.totals.paymentCount}</td><td className="ui-num">{formatVndAmount(report.totals.cashAmount)}</td><td className="ui-num">{formatVndAmount(report.totals.bankTransferAmount)}</td><td className="ui-num">{formatVndAmount(report.totals.totalAmount)}</td></tr></tfoot>
          </table>
        </div>
      )}
    </ReportFrame>
  );
}

export function AttendanceReportScreen() {
  return (
    <ReportFrame<AttendanceReport>
      title="Chuyên cần" description="Chỉ tính các buổi đã chốt điểm danh, theo từng học viên và lớp."
      csvName="bao-cao-chuyen-can.csv"
      load={(tenantId, from, to) => getAttendanceReport(tenantId, { from, to, size: 100 })}
      download={(tenantId, from, to) => downloadAttendanceReportCsv(tenantId, { from, to })}
    >
      {(report) => report.items.length === 0 ? <Alert>Không có buổi nào đã chốt trong khoảng đã chọn.</Alert> : (
        <>
          <div className="ui-table-wrap">
            <table className="ui-table min-w-[640px]">
              <caption className="sr-only">Báo cáo chuyên cần theo học viên và lớp</caption>
              <thead><tr><th>Học viên</th><th>Lớp</th><th className="ui-num">Có mặt</th><th className="ui-num">Muộn</th><th className="ui-num">Vắng có phép</th><th className="ui-num">Vắng không phép</th><th className="ui-num">Tổng buổi</th></tr></thead>
              <tbody>
                {report.items.map((item) => <tr key={`${item.studentId}-${item.classId}`}><td className="font-semibold">{item.studentName}</td><td>{item.className}</td><td className="ui-num">{item.present}</td><td className="ui-num">{item.late}</td><td className="ui-num">{item.absentExcused}</td><td className="ui-num">{item.absentUnexcused}</td><td className="ui-num font-semibold">{item.total}</td></tr>)}
              </tbody>
            </table>
          </div>
          {report.totalItems > report.items.length ? <p className="mt-2 text-sm text-muted">Đang hiển thị {report.items.length}/{report.totalItems} dòng đầu; hãy tải CSV để có đủ dữ liệu.</p> : null}
        </>
      )}
    </ReportFrame>
  );
}
