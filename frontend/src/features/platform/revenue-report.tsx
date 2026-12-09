"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { MonthlyBars, monthLabel } from "@/components/ui/monthly-bars";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatVndAmount } from "@/lib/utils";
import { getRevenue } from "@/services/billing-service";
import { listSubscriptions } from "@/services/tenant-service";
import { PLATFORM_BILLING_READ } from "@/types/auth";
import type { Revenue } from "@/types/billing";

import { usePlatformPermission } from "./platform-access";

/** CSV mở được bằng Excel (có BOM UTF-8). Chỉ chứa số tổng, không có tên trung tâm. */
export function revenueCsv(revenue: Revenue): string {
  return "﻿" + ["Tháng,Số khoản thu,Số tiền (đồng)", ...revenue.months.map((row) => `${monthLabel(row.month)},${row.payments},${row.amount}`)].join("\r\n");
}

export function RevenueReport() {
  const canView = usePlatformPermission(PLATFORM_BILLING_READ);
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
      <PageHeader title="Doanh thu" meta="Tiền thuê bao đã thu, theo ngày nhận" actions={revenue ? <IconButton icon="download" label="Tải CSV" variant="secondary" onClick={() => download(revenue)} /> : null} />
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
            <MonthlyBars label="Biểu đồ tiền thu theo tháng" months={revenue.months} emptyText="Chưa thu khoản nào trong khoảng này. Biểu đồ và bảng sẽ hiện khi có khoản thu đầu tiên." />
            {revenue.payments ? <div className="ui-table-wrap mt-3">
              <table className="ui-table">
                <thead><tr><th>Tháng</th><th>Số khoản</th><th>Số tiền</th></tr></thead>
                <tbody>
                  {[...revenue.months].reverse().map((row) => <tr key={row.month}><td>{monthLabel(row.month)}</td><td>{row.payments}</td><td>{formatVndAmount(row.amount)}</td></tr>)}
                </tbody>
              </table>
            </div> : null}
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
