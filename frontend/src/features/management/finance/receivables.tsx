"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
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
  return <div><PageHeader title="Công nợ học phí" actions={<Button variant="secondary" disabled={isExporting} onClick={() => void exportCsv()}>{isExporting ? "Đang tải…" : "Tải CSV"}</Button>} /><div className="grid gap-2 sm:max-w-lg sm:grid-cols-2"><Input aria-label="Từ kỳ" type="month" value={periodFrom} onChange={(event) => setPeriodFrom(event.target.value)} /><Input aria-label="Đến kỳ" type="month" value={periodTo} onChange={(event) => setPeriodTo(event.target.value)} /></div>{isLoading ? <div className="mt-5"><Spinner label="Đang tải báo cáo công nợ" /></div> : null}{error ? <div className="mt-5"><ErrorNotice error={error} /></div> : null}{report ? <><div className="ui-kpi-grid mt-3"><div className="ui-kpi"><span>Học viên còn nợ</span><strong>{report.totals.studentCount}</strong></div><div className="ui-kpi"><span>Tổng phải thu</span><strong>{formatVndAmount(report.totals.payableTotal)}</strong></div><div className="ui-kpi"><span>Tổng còn phải thu</span><strong className="text-danger">{formatVndAmount(report.totals.outstandingTotal)}</strong></div></div>{report.items.length === 0 ? <div className="mt-5"><Alert>Không có công nợ trong phạm vi đã chọn.</Alert></div> : <div className="ui-table-wrap mt-3"><table className="ui-table"><thead><tr><th>Học viên</th><th>Số hóa đơn</th><th>Kỳ cũ nhất</th><th className="ui-num">Còn phải thu</th></tr></thead><tbody>{report.items.map((item) => <tr key={item.studentId}><td className="font-semibold">{item.studentName}</td><td>{item.invoiceCount}</td><td>{item.oldestPeriod}</td><td className="ui-num font-semibold text-danger">{formatVndAmount(item.outstandingTotal)}</td></tr>)}</tbody></table></div>}</> : null}</div>;
}
