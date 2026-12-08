"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDate } from "@/lib/utils";
import { getPlatformDashboard } from "@/services/dashboard-service";
import { getSystemHealth } from "@/services/system-service";
import { listSubscriptions } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_DIAGNOSTICS_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import type { PlatformDashboard } from "@/types/dashboard";
import type { SystemHealth } from "@/types/system";
import type { SubscriptionOverviewItem } from "@/types/tenant";

import { FeeReminderPanel } from "./fee-reminder-panel";
import { usePlatformPermission } from "./platform-access";
import { SubscriptionActions } from "./subscription-actions";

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

/** Những việc đang chờ người vận hành xử lý; không có gì thì không hiện. */
function Alerts({ health, canSeeErrors, isBackupOld }: { health: SystemHealth; canSeeErrors: boolean; isBackupOld: boolean }) {
  const alerts: { key: string; text: string; href: string }[] = [];
  if (!health.worker?.isAlive) alerts.push({ key: "worker", text: "Worker tạo database đang không chạy", href: "/platform/system" });
  if (health.jobs.failed) alerts.push({ key: "jobs", text: `${health.jobs.failed} trung tâm tạo dữ liệu bị lỗi`, href: "/platform/system" });
  if (canSeeErrors && health.openErrors) alerts.push({ key: "errors", text: `${health.openErrors} loại lỗi kỹ thuật đang mở`, href: "/platform/errors" });
  if (isBackupOld) alerts.push({ key: "backup", text: health.lastBackupAt ? "Đã hơn 24 giờ chưa sao lưu thành công" : "Chưa có bản sao lưu thành công nào", href: "/platform/backup" });
  if (!alerts.length) return null;
  return (
    <Alert tone="warning" className="mb-3">
      <p className="font-semibold">Cần chú ý</p>
      <ul className="mt-1">
        {alerts.map((alert) => <li key={alert.key}><Link className="ui-link" href={alert.href}>{alert.text}</Link></li>)}
      </ul>
    </Alert>
  );
}

const isOlderThanADay = (at: string | null | undefined) => !at || Date.now() - new Date(at).getTime() > 24 * 60 * 60 * 1000;

function SubscriptionTable({ items, onRemind, onChanged }: { items: SubscriptionOverviewItem[]; onRemind: (tenantId: string) => void; onChanged: () => void }) {
  return (
    <div className="ui-table-wrap mt-2">
      <table className="ui-table">
        <thead>
          <tr><th>Trung tâm</th><th>Gói</th><th>Hết hạn</th><th>Liên hệ</th><th>Thao tác</th></tr>
        </thead>
        <tbody>
          {items.map((item) => (
            <tr key={item.tenantId}>
              <td><Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link></td>
              <td>{item.planName}</td>
              <td>{item.endsOn ? formatDate(item.endsOn) : ""}{item.daysLeft !== null ? ` · còn ${item.daysLeft} ngày` : ""}</td>
              <td>{[item.contactName, item.contactPhone].filter(Boolean).join(" · ")}</td>
              <td><SubscriptionActions item={item} onRemind={onRemind} onChanged={onChanged} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function Dashboard() {
  const canSeeErrors = usePlatformPermission(PLATFORM_DIAGNOSTICS_MANAGE);
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [data, setData] = useState<PlatformDashboard>();
  const [error, setError] = useState<unknown>();
  const [health, setHealth] = useState<{ value: SystemHealth; isBackupOld: boolean }>();
  const [expired, setExpired] = useState<PageResponse<SubscriptionOverviewItem>>();
  const [reminding, setReminding] = useState<string>();

  const load = useCallback(() => {
    getPlatformDashboard().then(setData).catch(setError);
    getSystemHealth().then((value) => setHealth({ value, isBackupOld: isOlderThanADay(value.lastBackupAt) })).catch(setError);
    listSubscriptions({ state: "EXPIRED", page: 0, size: 10 }).then(setExpired).catch(setError);
  }, []);

  useEffect(() => {
    if (!canView) return;
    load();
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem số liệu.</Alert>;

  return (
    <div>
      <PageHeader title="Dashboard" meta="Vận hành ClassOS" />
      {error ? <ErrorNotice error={error} /> : null}
      {!data && !error ? <Spinner label="Đang tải số liệu" /> : null}
      {health ? <Alerts health={health.value} isBackupOld={health.isBackupOld} canSeeErrors={canSeeErrors} /> : null}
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

          {reminding ? <FeeReminderPanel key={reminding} tenantId={reminding} onClose={() => setReminding(undefined)} /> : null}

          {expired?.items.length ? (
            <>
              <h2 className="mt-5">Đã hết hạn, chưa gia hạn ({expired.totalItems})</h2>
              <SubscriptionTable items={expired.items} onRemind={setReminding} onChanged={load} />
              {expired.totalItems > expired.items.length ? <Link className="ui-link mt-2 inline-block text-sm" href="/platform/subscriptions?state=EXPIRED">Xem tất cả</Link> : null}
            </>
          ) : null}

          <h2 className="mt-5">Hết hạn sớm nhất</h2>
          {data.upcoming.length ? <SubscriptionTable items={data.upcoming} onRemind={setReminding} onChanged={load} /> : <p className="mt-2 text-sm text-muted">Không có thuê bao nào có ngày hết hạn.</p>}
        </>
      ) : null}
    </div>
  );
}
