"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { Pager } from "@/components/ui/pager";
import { PageHeader } from "@/components/ui/page-header";
import { Tabs } from "@/components/ui/tabs";
import { Spinner } from "@/components/ui/spinner";
import { formatDate, formatPhone } from "@/lib/utils";
import { getPlatformDashboard } from "@/services/dashboard-service";
import { downloadCentersCsv, getPlatformSettings, listSubscriptions } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_BILLING_READ, PLATFORM_SUBSCRIPTION_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import type { PlatformDashboard } from "@/types/dashboard";
import type { SubscriptionFilter, SubscriptionOverviewItem } from "@/types/tenant";

import { usePlatformPermission } from "./platform-access";
import { TenantDrawer } from "./tenant-drawer";
import { ExportButton } from "./export-button";
import { SubscriptionActions } from "./subscription-actions";
import { SUBSCRIPTION_STATE_LABELS, subscriptionStateTone } from "./subscription-presenter";

const withCount = (label: string, count: number | undefined) => (count === undefined ? label : `${label} · ${count}`);

export function SubscriptionList({ initialState = "" }: { initialState?: SubscriptionFilter | "" }) {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const canBill = usePlatformPermission(PLATFORM_BILLING_READ);
  const canManage = usePlatformPermission(PLATFORM_SUBSCRIPTION_MANAGE);
  const [state, setState] = useState<SubscriptionFilter | "">(initialState);
  const [viewing, setViewing] = useState<{ id: string; name: string }>();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<SubscriptionOverviewItem>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [expiringDays, setExpiringDays] = useState<number>();
  const [counts, setCounts] = useState<PlatformDashboard["subscriptions"]>();

  useEffect(() => {
    if (!canView) return;
    // Chỉ để ghi nhãn bộ lọc; lỗi thì để nhãn không kèm số ngày.
    getPlatformSettings().then((settings) => setExpiringDays(settings.expiringDays)).catch(() => undefined);
  }, [canView]);

  // Số trên mỗi tab; không đọc được thì tab chỉ còn tên. Tải lại sau mỗi thao tác cùng danh sách.
  useEffect(() => {
    if (!canView) return;
    getPlatformDashboard().then((value) => setCounts(value.subscriptions)).catch(() => undefined);
  }, [canView, result]);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listSubscriptions({ state, page, size: 20 }));
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [page, state]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem đăng ký gói.</Alert>;

  return (
    <div>
      <PageHeader
        title="Đăng ký gói"
        meta={result ? `${result.totalItems} trung tâm` : undefined}
        actions={<ExportButton fileName="trung-tam.csv" load={() => downloadCentersCsv(state || undefined)} />}
      />

      <Tabs
        label="Tình trạng"
        active={state || "ALL"}
        onChange={(next) => { setState(next === "ALL" ? "" : next); setPage(0); }}
        items={[
          { id: "ALL" as const, label: "Tất cả" },
          { id: "EXPIRING" as const, label: withCount(expiringDays ? `Sắp hết hạn (≤ ${expiringDays} ngày)` : "Sắp hết hạn", counts?.expiring) },
          { id: "EXPIRED" as const, label: withCount("Đã hết hạn", counts?.expired) },
          { id: "TRIAL" as const, label: withCount("Đang dùng thử", counts?.trial) },
          { id: "ACTIVE" as const, label: withCount("Đang hoạt động", counts?.active) },
          { id: "NONE" as const, label: "Chưa có hoặc đã ngừng" },
        ]}
      />

      <div className="mt-5" aria-live="polite">
        {isLoading ? <Spinner label="Đang tải đăng ký gói" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Không có trung tâm nào phù hợp.</Alert> : null}
      </div>

      {!isLoading && !error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3">
            <table className="ui-table">
              <thead>
                <tr><th>Trung tâm</th><th>Gói</th><th>Tình trạng</th><th>Hết hạn</th><th>Liên hệ</th>{canBill || canManage ? <th>Thao tác</th> : null}</tr>
              </thead>
              <tbody>
                {result.items.map((item) => (
                  <tr key={item.tenantId} className="ui-row-open" onClick={rowOpen(() => setViewing({ id: item.tenantId, name: item.tenantName }))}>
                    <td>
                      <DrawerLink className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`} onOpen={() => setViewing({ id: item.tenantId, name: item.tenantName })}>{item.tenantName}</DrawerLink>
                      <span className="block text-muted">{item.slug}</span>
                    </td>
                    <td>{item.planName ?? "Miễn phí"}</td>
                    <td><Badge tone={subscriptionStateTone(item.state)}>{SUBSCRIPTION_STATE_LABELS[item.state]}</Badge></td>
                    <td>
                      {item.endsOn ? formatDate(item.endsOn) : "Không thời hạn"}
                      {item.daysLeft !== null ? <span className="block text-muted">còn {item.daysLeft} ngày</span> : null}
                    </td>
                    <td>
                      {item.contactName ? <span className="block">{item.contactName}</span> : null}
                      {item.contactPhone ? <a className="ui-link" href={`tel:${item.contactPhone.replace(/[^+0-9]/g, "")}`}>{formatPhone(item.contactPhone)}</a> : <span className="text-muted">Chưa có số</span>}
                    </td>
                    {canBill || canManage ? <td><SubscriptionActions item={item} onChanged={() => void load()} /></td> : null}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="trung tâm" onPage={setPage} />
        </>
      ) : null}
      {viewing ? <TenantDrawer tenant={viewing} tab="billing" onClose={() => setViewing(undefined)} /> : null}
    </div>
  );
}
