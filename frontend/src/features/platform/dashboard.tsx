"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatDate } from "@/lib/utils";
import { completeFollowUp, getDueCareNotes } from "@/services/care-service";
import { getPlatformDashboard } from "@/services/dashboard-service";
import { getSystemHealth } from "@/services/system-service";
import { listSubscriptions } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_DIAGNOSTICS_MANAGE, PLATFORM_SUPPORT_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import type { DueCareNotes } from "@/types/care";
import type { PlatformDashboard } from "@/types/dashboard";
import type { SystemHealth } from "@/types/system";
import type { SubscriptionOverviewItem } from "@/types/tenant";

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

/** Lịch hẹn chăm sóc đã đến ngày mà chưa làm. */
function DueList({ due, onDone }: { due: DueCareNotes; onDone: () => void }) {
  const notify = useToast();
  const [error, setError] = useState<unknown>();

  async function complete(id: string) {
    setError(undefined);
    try {
      await completeFollowUp(id);
      notify("Đã đánh dấu làm xong.");
      onDone();
    } catch (failure) {
      setError(failure);
    }
  }

  return (
    <section aria-label="Việc đến hẹn">
      <h2 className="mt-5">Việc đến hẹn ({due.total})</h2>
      {error ? <ErrorNotice error={error} /> : null}
      <Card className="mt-2 p-3">
        <ul className="space-y-2">
          {due.items.map((note) => (
            <li key={note.id} className="flex flex-wrap items-center justify-between gap-2">
              <span className="min-w-0">
                <Link className="ui-link font-semibold" href={`/platform/tenants/${note.tenantId}?tab=care`}>{note.tenantName}</Link>
                <span className="text-sm"> · {note.body}</span>
                <span className="block text-xs text-muted">{note.followUpOn ? formatDate(note.followUpOn) : ""}{note.contactPhone ? ` · ${note.contactPhone}` : ""}</span>
              </span>
              <Button variant="ghost" size="sm" onClick={() => void complete(note.id)}>Đã làm</Button>
            </li>
          ))}
        </ul>
      </Card>
    </section>
  );
}

const isOlderThanADay = (at: string | null | undefined) => !at || Date.now() - new Date(at).getTime() > 24 * 60 * 60 * 1000;

function SubscriptionTable({ items, onChanged }: { items: SubscriptionOverviewItem[]; onChanged: () => void }) {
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
              <td><SubscriptionActions item={item} onChanged={onChanged} /></td>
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
  const canCare = usePlatformPermission(PLATFORM_SUPPORT_MANAGE);
  const [due, setDue] = useState<DueCareNotes>();

  const load = useCallback(() => {
    getPlatformDashboard().then(setData).catch(setError);
    getSystemHealth().then((value) => setHealth({ value, isBackupOld: isOlderThanADay(value.lastBackupAt) })).catch(setError);
    listSubscriptions({ state: "EXPIRED", page: 0, size: 10 }).then(setExpired).catch(setError);
    if (canCare) getDueCareNotes().then(setDue).catch(setError);
  }, [canCare]);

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

          {due?.total ? <DueList due={due} onDone={load} /> : null}

          {expired?.items.length ? (
            <>
              <h2 className="mt-5">Đã hết hạn, chưa gia hạn ({expired.totalItems})</h2>
              <SubscriptionTable items={expired.items} onChanged={load} />
              {expired.totalItems > expired.items.length ? <Link className="ui-link mt-2 inline-block text-sm" href="/platform/subscriptions?state=EXPIRED">Xem tất cả</Link> : null}
            </>
          ) : null}

          <h2 className="mt-5">Hết hạn sớm nhất</h2>
          {data.upcoming.length ? <SubscriptionTable items={data.upcoming} onChanged={load} /> : <p className="mt-2 text-sm text-muted">Không có thuê bao nào có ngày hết hạn.</p>}
        </>
      ) : null}
    </div>
  );
}
