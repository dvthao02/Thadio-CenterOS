"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { MonthlyBars } from "@/components/ui/monthly-bars";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatDate, formatPhone, formatVndAmount } from "@/lib/utils";
import { getRevenue } from "@/services/billing-service";
import { completeFollowUp, getDueCareNotes } from "@/services/care-service";
import { getPlatformDashboard } from "@/services/dashboard-service";
import { listRegistrations } from "@/services/registration-service";
import { getSystemHealth } from "@/services/system-service";
import { listSubscriptions } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_BILLING_READ, PLATFORM_DIAGNOSTICS_READ, PLATFORM_SUPPORT_MANAGE, PLATFORM_SUPPORT_READ, PLATFORM_SYSTEM_READ, PLATFORM_TENANT_READ } from "@/types/auth";
import type { DueCareNotes } from "@/types/care";
import type { Revenue } from "@/types/billing";
import type { PlatformDashboard } from "@/types/dashboard";
import type { SystemHealth } from "@/types/system";
import type { SubscriptionOverviewItem } from "@/types/tenant";

import { usePlatformPermission } from "./platform-access";
import { SubscriptionActions } from "./subscription-actions";

function Kpi({ label, value, note, href }: { label: string; value: string | number; note?: string; href?: string }) {
  const body = <><span>{label}</span><strong>{value}</strong>{note ? <span>{note}</span> : null}</>;
  return href ? <Link href={href} className="ui-kpi">{body}</Link> : <div className="ui-kpi">{body}</div>;
}

/** Số trung tâm theo từng tình trạng, mỗi dòng mở danh sách đã lọc đúng như vậy. */
function Breakdown({ title, rows }: { title: string; rows: Array<{ label: string; value: number; href: string }> }) {
  return (
    <Card>
      <div className="ui-card-header"><h2>{title}</h2></div>
      <ul className="divide-y divide-line">
        {rows.map((row) => (
          <li key={row.href}>
            <Link className="flex items-center justify-between gap-3 px-4 py-2 text-sm hover:underline" href={row.href}>
              <span>{row.label}</span>
              <span className={row.value ? "font-semibold" : "text-muted"}>{row.value}</span>
            </Link>
          </li>
        ))}
      </ul>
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
  const canWrite = usePlatformPermission(PLATFORM_SUPPORT_MANAGE);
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
      <h2>Việc đến hẹn ({due.total})</h2>
      {error ? <ErrorNotice error={error} /> : null}
      <Card className="mt-2 p-3">
        <ul className="space-y-2">
          {due.items.map((note) => (
            <li key={note.id} className="flex flex-wrap items-center justify-between gap-2">
              <span className="min-w-0">
                <Link className="ui-link font-semibold" href={`/platform/tenants/${note.tenantId}?tab=care`}>{note.tenantName}</Link>
                <span className="text-sm"> · {note.body}</span>
                <span className="block text-xs text-muted">{note.followUpOn ? formatDate(note.followUpOn) : ""}{note.contactPhone ? ` · ${formatPhone(note.contactPhone)}` : ""}</span>
              </span>
              {canWrite ? <IconButton icon="done" label="Đã làm" onClick={() => void complete(note.id)} /> : null}
            </li>
          ))}
        </ul>
      </Card>
    </section>
  );
}

const REVENUE_MONTHS = 6;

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
              <td>{[item.contactName, item.contactPhone ? formatPhone(item.contactPhone) : null].filter(Boolean).join(" · ")}</td>
              <td><SubscriptionActions item={item} onChanged={onChanged} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function Dashboard() {
  const canSeeErrors = usePlatformPermission(PLATFORM_DIAGNOSTICS_READ);
  const canSeeSystem = usePlatformPermission(PLATFORM_SYSTEM_READ);
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [data, setData] = useState<PlatformDashboard>();
  const [error, setError] = useState<unknown>();
  const [health, setHealth] = useState<{ value: SystemHealth; isBackupOld: boolean }>();
  const [expired, setExpired] = useState<PageResponse<SubscriptionOverviewItem>>();
  const canCare = usePlatformPermission(PLATFORM_SUPPORT_READ);
  const [due, setDue] = useState<DueCareNotes>();
  const canBill = usePlatformPermission(PLATFORM_BILLING_READ);
  const [revenue, setRevenue] = useState<Revenue>();
  const [waiting, setWaiting] = useState(0);

  const load = useCallback(() => {
    getPlatformDashboard().then(setData).catch(setError);
    // Chỉ để nhắc; đọc lỗi thì trang Đăng ký chờ duyệt sẽ báo.
    listRegistrations("PENDING", 0, 1).then((value) => setWaiting(value.totalItems)).catch(() => undefined);
    if (canSeeSystem) getSystemHealth().then((value) => setHealth({ value, isBackupOld: isOlderThanADay(value.lastBackupAt) })).catch(setError);
    listSubscriptions({ state: "EXPIRED", page: 0, size: 10 }).then(setExpired).catch(setError);
    if (canCare) getDueCareNotes().then(setDue).catch(setError);
    if (canBill) getRevenue(REVENUE_MONTHS).then(setRevenue).catch(setError);
  }, [canBill, canCare, canSeeSystem]);

  useEffect(() => {
    if (!canView) return;
    load();
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem số liệu.</Alert>;

  return (
    <div>
      <PageHeader title="Tổng quan" meta="Vận hành ClassOS" />
      {error ? <ErrorNotice error={error} /> : null}
      {!data && !error ? <Spinner label="Đang tải số liệu" /> : null}
      {waiting ? <Alert tone="warning" className="mb-3"><Link className="ui-link" href="/platform/registrations">{waiting} đăng ký dùng thử đang chờ duyệt</Link></Alert> : null}
      {health ? <Alerts health={health.value} isBackupOld={health.isBackupOld} canSeeErrors={canSeeErrors} /> : null}
      {data ? (
        <>
          <section className="ui-kpi-grid" aria-label="Chỉ số chính">
            {revenue ? <Kpi label="Đã thu tháng này" value={formatVndAmount(revenue.months[revenue.months.length - 1]?.amount ?? "0")} href="/platform/revenue" /> : null}
            {revenue ? <Kpi label={`Đã thu ${REVENUE_MONTHS} tháng`} value={formatVndAmount(revenue.totalAmount)} note={`${revenue.payments} khoản thu`} href="/platform/payments" /> : null}
            <Kpi label="Cần gia hạn" value={data.subscriptions.expired + data.subscriptions.expiring} note={`${data.subscriptions.expired} đã hết hạn · ${data.subscriptions.expiring} sắp hết`} />
            <Kpi label="Trung tâm đang hoạt động" value={data.tenants.active} note={`${data.tenants.createdLast30Days} trung tâm mới trong 30 ngày`} />
          </section>

          <div className="ui-dashboard mt-3">
            <div className="grid content-start gap-3">
              {revenue ? (
                <Card className="p-4">
                  <h2>Doanh thu {REVENUE_MONTHS} tháng</h2>
                  <MonthlyBars label="Biểu đồ tiền thu theo tháng" months={revenue.months} emptyText="Chưa thu khoản nào. Biểu đồ sẽ hiện khi ghi khoản thu đầu tiên." />
                </Card>
              ) : null}

              {due?.total ? <DueList due={due} onDone={load} /> : null}

              {expired?.items.length ? (
                <section>
                  <h2>Đã hết hạn, chưa gia hạn ({expired.totalItems})</h2>
                  <SubscriptionTable items={expired.items} onChanged={load} />
                  {expired.totalItems > expired.items.length ? <Link className="ui-link mt-2 inline-block text-sm" href="/platform/subscriptions?state=EXPIRED">Xem tất cả</Link> : null}
                </section>
              ) : null}

              <section>
                <h2>Hết hạn sớm nhất</h2>
                {data.upcoming.length ? <SubscriptionTable items={data.upcoming} onChanged={load} /> : <p className="mt-2 text-sm text-muted">Không có thuê bao nào có ngày hết hạn.</p>}
              </section>
            </div>
            <aside className="content-start">
              <Breakdown title="Đăng ký gói" rows={[
                { label: `Sắp hết hạn (≤ ${data.subscriptions.expiringDays} ngày)`, value: data.subscriptions.expiring, href: "/platform/subscriptions?state=EXPIRING" },
                { label: "Đã hết hạn", value: data.subscriptions.expired, href: "/platform/subscriptions?state=EXPIRED" },
                { label: "Đang dùng thử", value: data.subscriptions.trial, href: "/platform/subscriptions?state=TRIAL" },
                { label: "Đang hoạt động", value: data.subscriptions.active, href: "/platform/subscriptions?state=ACTIVE" },
              ]} />
              <Breakdown title="Trung tâm" rows={[
                { label: "Đang hoạt động", value: data.tenants.active, href: "/platform/tenants?status=ACTIVE" },
                { label: "Đang tạo dữ liệu", value: data.tenants.provisioning, href: "/platform/tenants?status=PROVISIONING" },
                { label: "Tạo lỗi", value: data.tenants.failed, href: "/platform/tenants?status=FAILED" },
                { label: "Tạm khóa", value: data.tenants.suspended, href: "/platform/tenants?status=SUSPENDED" },
              ]} />
            </aside>
          </div>
        </>
      ) : null}
    </div>
  );
}
