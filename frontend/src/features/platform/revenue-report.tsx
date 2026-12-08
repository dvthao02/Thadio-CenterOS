"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatVndAmount } from "@/lib/utils";
import { getRevenue } from "@/services/billing-service";
import { listSubscriptions } from "@/services/tenant-service";
import { PLATFORM_BILLING_MANAGE } from "@/types/auth";
import type { Revenue } from "@/types/billing";

import { usePlatformPermission } from "./platform-access";

const monthLabel = (month: string) => `${month.slice(5)}/${month.slice(0, 4)}`;

/** CSV mở được bằng Excel (có BOM UTF-8). Chỉ chứa số tổng, không có tên trung tâm. */
export function revenueCsv(revenue: Revenue): string {
  return "﻿" + ["Tháng,Số khoản thu,Số tiền (đồng)", ...revenue.months.map((row) => `${monthLabel(row.month)},${row.payments},${row.amount}`)].join("\r\n");
}

/** Cột một chuỗi, một màu; số liệu đầy đủ nằm ở bảng bên dưới. */
function MonthlyBars({ months }: { months: Revenue["months"] }) {
  const max = Math.max(...months.map((row) => Number(row.amount)), 0);
  return (
    <figure className="mt-3" aria-label="Biểu đồ tiền thu theo tháng">
      <p className="text-xs text-muted">Cao nhất: {formatVndAmount(String(max))}</p>
      <div className="mt-1 flex h-40 items-end gap-0.5 border-b border-line">
        {months.map((row) => (
          <div key={row.month} className="flex h-full flex-1 items-end justify-center" title={`${monthLabel(row.month)}: ${formatVndAmount(row.amount)}`}>
            <div className="w-full max-w-8 rounded-t bg-primary" style={{ height: max > 0 && Number(row.amount) > 0 ? `max(2px, ${(Number(row.amount) / max) * 100}%)` : 0 }} />
          </div>
        ))}
      </div>
      <div className="mt-1 flex justify-between text-xs text-muted">
        <span>{months.length ? monthLabel(months[0].month) : ""}</span>
        <span>{months.length ? monthLabel(months[months.length - 1].month) : ""}</span>
      </div>
    </figure>
  );
}

export function RevenueReport() {
  const canView = usePlatformPermission(PLATFORM_BILLING_MANAGE);
  const [months, setMonths] = useState(12);
  const [revenue, setRevenue] = useState<Revenue>();
  const [expired, setExpired] = useState<number>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canView) return;
    let isCurrent = true;
    getRevenue(months)
      .then((value) => { if (isCurrent) { setRevenue(value); setError(undefined); } })
      .catch((failure: unknown) => { if (isCurrent) setError(failure); });
    return () => { isCurrent = false; };
  }, [canView, months]);

  useEffect(() => {
    if (!canView) return;
    listSubscriptions({ state: "EXPIRED", page: 0, size: 1 }).then((page) => setExpired(page.totalItems)).catch(() => undefined);
  }, [canView]);

  function download(current: Revenue) {
    const url = URL.createObjectURL(new Blob([revenueCsv(current)], { type: "text/csv;charset=utf-8" }));
    const anchor = document.createElement("a");
    anchor.href = url;
    anchor.download = "doanh-thu-classos.csv";
    anchor.click();
    URL.revokeObjectURL(url);
  }

  if (!canView) return <Alert>Tài khoản không có quyền xem doanh thu.</Alert>;

  return (
    <div>
      <PageHeader title="Doanh thu" meta="Tiền thuê bao đã thu, theo ngày nhận" actions={revenue ? <Button variant="secondary" size="sm" onClick={() => download(revenue)}>Tải CSV</Button> : null} />
      <label htmlFor="revenue-months" className="block text-sm font-semibold">Khoảng thời gian</label>
      <select id="revenue-months" className="mt-1 w-48" value={months} onChange={(event) => setMonths(Number(event.target.value))}>
        {[3, 6, 12, 24].map((value) => <option key={value} value={value}>{value} tháng gần nhất</option>)}
      </select>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      {!revenue && !error ? <Spinner label="Đang tải doanh thu" /> : null}
      {revenue ? (
        <>
          <div className="mt-3 grid gap-3 sm:grid-cols-3">
            <Card className="p-4"><span className="block text-2xl font-semibold">{formatVndAmount(revenue.totalAmount)}</span><span className="text-sm text-muted">Tổng thu</span></Card>
            <Card className="p-4"><span className="block text-2xl font-semibold">{revenue.payments}</span><span className="text-sm text-muted">Khoản thu còn hiệu lực</span></Card>
            <Card className="p-4"><Link className="block" href="/platform/subscriptions?state=EXPIRED"><span className="block text-2xl font-semibold">{expired ?? "…"}</span><span className="text-sm text-muted">Trung tâm hết hạn chưa gia hạn</span></Link></Card>
          </div>
          <Card className="mt-3 p-4">
            <h2>Theo tháng</h2>
            <MonthlyBars months={revenue.months} />
            <div className="ui-table-wrap mt-3">
              <table className="ui-table">
                <thead><tr><th>Tháng</th><th>Số khoản</th><th>Số tiền</th></tr></thead>
                <tbody>
                  {[...revenue.months].reverse().map((row) => <tr key={row.month}><td>{monthLabel(row.month)}</td><td>{row.payments}</td><td>{formatVndAmount(row.amount)}</td></tr>)}
                </tbody>
              </table>
            </div>
          </Card>
          <Card className="mt-3 p-4">
            <h2>Theo gói</h2>
            {revenue.plans.length ? (
              <div className="ui-table-wrap mt-3">
                <table className="ui-table">
                  <thead><tr><th>Gói</th><th>Số khoản</th><th>Số tiền</th></tr></thead>
                  <tbody>
                    {revenue.plans.map((row) => <tr key={row.planCode}><td>{row.planName}</td><td>{row.payments}</td><td>{formatVndAmount(row.amount)}</td></tr>)}
                  </tbody>
                </table>
              </div>
            ) : <p className="mt-2 text-sm text-muted">Chưa thu khoản nào trong khoảng này.</p>}
          </Card>
        </>
      ) : null}
    </div>
  );
}
