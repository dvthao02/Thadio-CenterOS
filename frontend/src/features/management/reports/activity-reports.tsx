"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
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
    <div className="mx-auto max-w-5xl">
      <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Báo cáo</p>
      <h1 className="mt-1 text-3xl font-black">{title}</h1>
      <p className="mt-2 text-slate-600">{description}</p>
      <form className="mt-5 grid gap-3 sm:grid-cols-[1fr_1fr_auto_auto] sm:items-end" onSubmit={submit} noValidate>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="report-from">Từ ngày</label><Input id="report-from" type="date" value={range.from} onChange={(event) => setRange({ ...range, from: event.target.value })} /></div>
        <div><label className="mb-1 block text-sm font-semibold" htmlFor="report-to">Đến ngày</label><Input id="report-to" type="date" value={range.to} onChange={(event) => setRange({ ...range, to: event.target.value })} /></div>
        <Button type="submit" disabled={isBusy}>{isBusy ? "Đang tải…" : "Xem báo cáo"}</Button>
        <Button variant="secondary" disabled={isBusy} onClick={() => void exportCsv()}>Tải CSV</Button>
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
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[560px] text-left text-sm">
            <caption className="sr-only">Báo cáo thu tiền theo tháng</caption>
            <thead className="bg-slate-50"><tr><th className="p-3">Tháng</th><th className="p-3 text-right">Số phiếu</th><th className="p-3 text-right">Tiền mặt</th><th className="p-3 text-right">Chuyển khoản</th><th className="p-3 text-right">Tổng</th></tr></thead>
            <tbody className="divide-y divide-slate-200">
              {report.items.map((item) => <tr key={item.month}><td className="p-3 font-semibold">{formatReportMonth(item.month)}</td><td className="p-3 text-right">{item.paymentCount}</td><td className="p-3 text-right">{formatVndAmount(item.cashAmount)}</td><td className="p-3 text-right">{formatVndAmount(item.bankTransferAmount)}</td><td className="p-3 text-right font-bold">{formatVndAmount(item.totalAmount)}</td></tr>)}
            </tbody>
            <tfoot className="border-t-2 bg-slate-50 font-bold"><tr><td className="p-3">Tổng cộng</td><td className="p-3 text-right">{report.totals.paymentCount}</td><td className="p-3 text-right">{formatVndAmount(report.totals.cashAmount)}</td><td className="p-3 text-right">{formatVndAmount(report.totals.bankTransferAmount)}</td><td className="p-3 text-right">{formatVndAmount(report.totals.totalAmount)}</td></tr></tfoot>
          </table>
        </Card>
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
          <Card className="overflow-x-auto">
            <table className="w-full min-w-[640px] text-left text-sm">
              <caption className="sr-only">Báo cáo chuyên cần theo học viên và lớp</caption>
              <thead className="bg-slate-50"><tr><th className="p-3">Học viên</th><th className="p-3">Lớp</th><th className="p-3 text-right">Có mặt</th><th className="p-3 text-right">Muộn</th><th className="p-3 text-right">Vắng có phép</th><th className="p-3 text-right">Vắng không phép</th><th className="p-3 text-right">Tổng buổi</th></tr></thead>
              <tbody className="divide-y divide-slate-200">
                {report.items.map((item) => <tr key={`${item.studentId}-${item.classId}`}><td className="p-3 font-semibold">{item.studentName}</td><td className="p-3">{item.className}</td><td className="p-3 text-right">{item.present}</td><td className="p-3 text-right">{item.late}</td><td className="p-3 text-right">{item.absentExcused}</td><td className="p-3 text-right">{item.absentUnexcused}</td><td className="p-3 text-right font-bold">{item.total}</td></tr>)}
              </tbody>
            </table>
          </Card>
          {report.totalItems > report.items.length ? <p className="mt-2 text-sm text-slate-600">Đang hiển thị {report.items.length}/{report.totalItems} dòng đầu; hãy tải CSV để có đủ dữ liệu.</p> : null}
        </>
      )}
    </ReportFrame>
  );
}
