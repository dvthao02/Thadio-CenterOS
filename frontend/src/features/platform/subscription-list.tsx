"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDate } from "@/lib/utils";
import { getPlatformSettings, listSubscriptions } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_BILLING_MANAGE, PLATFORM_TENANT_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import type { SubscriptionFilter, SubscriptionOverviewItem } from "@/types/tenant";

import { FeeReminderPanel } from "./fee-reminder-panel";
import { usePlatformPermission } from "./platform-access";
import { SubscriptionActions } from "./subscription-actions";
import { SUBSCRIPTION_STATE_LABELS, subscriptionStateTone } from "./subscription-presenter";

export function SubscriptionList({ initialState = "" }: { initialState?: SubscriptionFilter | "" }) {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const canBill = usePlatformPermission(PLATFORM_BILLING_MANAGE);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const [reminding, setReminding] = useState<string>();
  const [state, setState] = useState<SubscriptionFilter | "">(initialState);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<SubscriptionOverviewItem>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [expiringDays, setExpiringDays] = useState<number>();

  useEffect(() => {
    if (!canView) return;
    // Chỉ để ghi nhãn bộ lọc; lỗi thì để nhãn không kèm số ngày.
    getPlatformSettings().then((settings) => setExpiringDays(settings.expiringDays)).catch(() => undefined);
  }, [canView]);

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
      <PageHeader title="Đăng ký gói" meta={result ? `${result.totalItems} trung tâm` : undefined} />

      <Card className="p-3">
        <label htmlFor="subscription-filter" className="block text-sm font-semibold">Tình trạng</label>
        <select id="subscription-filter" className="mt-1 w-full md:w-72" value={state} onChange={(event) => { setState(event.target.value as SubscriptionFilter | ""); setPage(0); }}>
          <option value="">Tất cả</option>
          <option value="EXPIRING">{expiringDays ? `Sắp hết hạn (còn ${expiringDays} ngày trở xuống)` : "Sắp hết hạn"}</option>
          <option value="EXPIRED">Đã hết hạn</option>
          <option value="TRIAL">Đang dùng thử</option>
          <option value="ACTIVE">Đang hoạt động</option>
          <option value="NONE">Chưa có thuê bao hoặc đã ngừng</option>
        </select>
      </Card>

      {reminding ? <FeeReminderPanel key={reminding} tenantId={reminding} onClose={() => setReminding(undefined)} /> : null}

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
                  <tr key={item.tenantId}>
                    <td>
                      <Link className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}`}>{item.tenantName}</Link>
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
                      {item.contactPhone ? <a className="ui-link" href={`tel:${item.contactPhone.replace(/[^+0-9]/g, "")}`}>{item.contactPhone}</a> : <span className="text-muted">Chưa có số</span>}
                    </td>
                    {canBill || canManage ? <td><SubscriptionActions item={item} onRemind={setReminding} onChanged={() => void load()} /></td> : null}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-5 flex items-center justify-between">
            <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-sm text-muted">Trang {result.page + 1} · {result.totalItems} trung tâm</span>
            <Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}
    </div>
  );
}
