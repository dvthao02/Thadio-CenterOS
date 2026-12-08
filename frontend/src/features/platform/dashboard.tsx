"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDate } from "@/lib/utils";
import { getPlatformDashboard } from "@/services/dashboard-service";
import { PLATFORM_TENANT_READ } from "@/types/auth";
import type { PlatformDashboard } from "@/types/dashboard";

import { usePlatformPermission } from "./platform-access";

function Figure({ label, value, href }: { label: string; value: number; href?: string }) {
  const body = (
    <>
      <span className="block text-2xl font-semibold">{value}</span>
      <span className="block text-sm text-muted">{label}</span>
    </>
  );
  return (
    <Card className="p-4">
      {href ? <Link href={href} className="block">{body}</Link> : <div>{body}</div>}
    </Card>
  );
}

export function Dashboard() {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [data, setData] = useState<PlatformDashboard>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canView) return;
    getPlatformDashboard().then(setData).catch(setError);
  }, [canView]);

  if (!canView) return <Alert>Tài khoản không có quyền xem số liệu.</Alert>;

  return (
    <div>
      <PageHeader title="Dashboard" meta="Vận hành ClassOS" />
      {error ? <ErrorNotice error={error} /> : null}
      {!data && !error ? <Spinner label="Đang tải số liệu" /> : null}
      {data ? (
        <>
          <h2>Trung tâm</h2>
          <div className="mt-2 grid grid-cols-2 gap-3 lg:grid-cols-5">
            <Figure label="Đang hoạt động" value={data.tenants.active} href="/platform/tenants?status=ACTIVE" />
            <Figure label="Đang tạo dữ liệu" value={data.tenants.provisioning} href="/platform/tenants?status=PROVISIONING" />
            <Figure label="Tạo lỗi" value={data.tenants.failed} href="/platform/tenants?status=FAILED" />
            <Figure label="Tạm khóa" value={data.tenants.suspended} href="/platform/tenants?status=SUSPENDED" />
            <Figure label="Mới trong 30 ngày" value={data.tenants.createdLast30Days} />
          </div>

          <h2 className="mt-5">Đăng ký gói</h2>
          <div className="mt-2 grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Figure label="Đang dùng thử" value={data.subscriptions.trial} href="/platform/subscriptions?state=TRIAL" />
            <Figure label="Đang hoạt động" value={data.subscriptions.active} href="/platform/subscriptions?state=ACTIVE" />
            <Figure label={`Sắp hết hạn (≤ ${data.subscriptions.expiringDays} ngày)`} value={data.subscriptions.expiring} href="/platform/subscriptions?state=EXPIRING" />
            <Figure label="Đã hết hạn" value={data.subscriptions.expired} href="/platform/subscriptions?state=EXPIRED" />
          </div>

          <h2 className="mt-5">Hết hạn sớm nhất</h2>
          {data.upcoming.length ? (
            <div className="ui-table-wrap mt-2">
              <table className="ui-table">
                <thead>
                  <tr><th>Trung tâm</th><th>Gói</th><th>Hết hạn</th><th>Liên hệ</th></tr>
                </thead>
                <tbody>
                  {data.upcoming.map((item) => (
                    <tr key={item.tenantId}>
                      <td><Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link></td>
                      <td>{item.planName}</td>
                      <td>{item.endsOn ? formatDate(item.endsOn) : ""}{item.daysLeft !== null ? ` · còn ${item.daysLeft} ngày` : ""}</td>
                      <td>{[item.contactName, item.contactPhone].filter(Boolean).join(" · ")}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : <p className="mt-2 text-sm text-muted">Không có thuê bao nào có ngày hết hạn.</p>}
        </>
      ) : null}
    </div>
  );
}
