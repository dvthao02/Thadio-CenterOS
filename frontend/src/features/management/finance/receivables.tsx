"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { downloadBlob, formatVndAmount } from "@/lib/utils";
import { downloadReceivablesCsv, getReceivables } from "@/services/finance-service";
import type { ReceivablesReport } from "@/types/management";

export function Receivables() {
  const [tenantId, setTenantId] = useState(""); const [periodFrom, setPeriodFrom] = useState(""); const [periodTo, setPeriodTo] = useState(""); const [report, setReport] = useState<ReceivablesReport>(); const [error, setError] = useState<unknown>(); const [isLoading, setIsLoading] = useState(true); const [isExporting, setIsExporting] = useState(false);
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; setIsLoading(true); setError(undefined); try { setReport(await getReceivables(active, { periodFrom, periodTo })); } catch (reason) { setError(reason); } finally { setIsLoading(false); } }, [periodFrom, periodTo, tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  async function exportCsv() { setIsExporting(true); setError(undefined); try { downloadBlob(await downloadReceivablesCsv(tenantId, { periodFrom, periodTo }), "bao-cao-cong-no.csv"); } catch (reason) { setError(reason); } finally { setIsExporting(false); } }
  return <div className="mx-auto max-w-6xl"><div className="flex flex-wrap items-end justify-between gap-3"><div><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Báo cáo</p><h1 className="mt-1 text-3xl font-black">Công nợ học phí</h1></div><Button variant="secondary" disabled={isExporting} onClick={() => void exportCsv()}>{isExporting ? "Đang tải…" : "Tải CSV"}</Button></div><div className="mt-5 grid gap-2 sm:grid-cols-2"><Input aria-label="Từ kỳ" type="month" value={periodFrom} onChange={(event) => setPeriodFrom(event.target.value)} /><Input aria-label="Đến kỳ" type="month" value={periodTo} onChange={(event) => setPeriodTo(event.target.value)} /></div>{isLoading ? <div className="mt-5"><Spinner label="Đang tải báo cáo công nợ" /></div> : null}{error ? <div className="mt-5"><ErrorNotice error={error} /></div> : null}{report ? <><div className="mt-5 grid gap-3 sm:grid-cols-3"><Card className="p-4"><p className="text-sm text-slate-500">Học viên còn nợ</p><p className="mt-1 text-2xl font-black">{report.totals.studentCount}</p></Card><Card className="p-4"><p className="text-sm text-slate-500">Tổng phải thu</p><p className="mt-1 text-2xl font-black">{formatVndAmount(report.totals.payableTotal)}</p></Card><Card className="p-4"><p className="text-sm text-slate-500">Tổng còn phải thu</p><p className="mt-1 text-2xl font-black text-red-800">{formatVndAmount(report.totals.outstandingTotal)}</p></Card></div>{report.items.length === 0 ? <div className="mt-5"><Alert>Không có công nợ trong phạm vi đã chọn.</Alert></div> : <div className="mt-5 overflow-x-auto rounded-2xl border border-slate-200 bg-white"><table className="min-w-full text-left text-sm"><thead className="bg-slate-50"><tr><th className="p-3">Học viên</th><th className="p-3">Số hóa đơn</th><th className="p-3">Kỳ cũ nhất</th><th className="p-3 text-right">Còn phải thu</th></tr></thead><tbody className="divide-y divide-slate-200">{report.items.map((item) => <tr key={item.studentId}><td className="p-3 font-semibold">{item.studentName}</td><td className="p-3">{item.invoiceCount}</td><td className="p-3">{item.oldestPeriod}</td><td className="p-3 text-right font-bold text-red-800">{formatVndAmount(item.outstandingTotal)}</td></tr>)}</tbody></table></div>}</> : null}</div>;
}
