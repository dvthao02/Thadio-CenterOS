"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, buttonClass } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatDate, formatDateTime } from "@/lib/utils";
import { changeTenantStatus, listTenants } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_BILLING_MANAGE, PLATFORM_TENANT_MANAGE } from "@/types/auth";
import { TENANT_STATUSES, type ReasonCode, type TenantListItem, type TenantSort, type TenantStatus } from "@/types/tenant";

import { BillingDialog } from "./billing-dialogs";
import { usePlatformPermission } from "./platform-access";
import { ReasonConfirm } from "./reason-confirm";
import { statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";
import { TenantQuickView } from "./tenant-quick-view";

function ownerLabel(tenant: TenantListItem): string {
  if (!tenant.ownerName) return "—";
  return tenant.ownerCount > 1 ? `${tenant.ownerName} (+${tenant.ownerCount - 1})` : tenant.ownerName;
}

function planLabel(tenant: TenantListItem): string {
  if (!tenant.planName) return "—";
  if (tenant.subscriptionState === "EXPIRED") return `${tenant.planName} · hết hạn`;
  const kind = tenant.subscriptionState === "TRIAL" ? "dùng thử" : "đang dùng";
  return tenant.endsOn ? `${tenant.planName} · ${kind} đến ${formatDate(tenant.endsOn)}` : `${tenant.planName} · ${kind}`;
}

const STATUS_REASONS: { value: ReasonCode; label: string }[] = [
  { value: "NON_PAYMENT", label: "Chưa thanh toán" },
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ" },
  { value: "POLICY_VIOLATION", label: "Vi phạm chính sách" },
  { value: "OTHER", label: "Lý do khác" },
];

export function TenantList({ initialStatus = "" }: { initialStatus?: TenantStatus | "" }) {
  const [status, setStatus] = useState<TenantStatus | "">(initialStatus);
  const [sort, setSort] = useState<TenantSort>("NEWEST");
  const [changing, setChanging] = useState<TenantListItem>();
  const [viewing, setViewing] = useState<TenantListItem>();
  const [paying, setPaying] = useState<TenantListItem>();
  const notify = useToast();
  const canBill = usePlatformPermission(PLATFORM_BILLING_MANAGE);
  const [draft, setDraft] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<TenantListItem>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listTenants({ status, q: query, sort, page, size: 10 }));
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [page, query, sort, status]);

  useEffect(() => {
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [load]);

  return (
    <div>
      <PageHeader
        title="Trung tâm"
        meta={result ? `${result.totalItems} trung tâm` : undefined}
        actions={canManage ? <Link href="/platform/tenants/new" className={buttonClass()}>Tạo trung tâm</Link> : null}
      />

      <Card className="grid gap-3 p-3 md:grid-cols-[1fr_auto_auto]">
        <form
          role="search"
          onSubmit={(event) => {
            event.preventDefault();
            setQuery(draft.trim());
            setPage(0);
          }}
        >
          <label htmlFor="tenant-query" className="block text-sm font-semibold">Tìm trung tâm</label>
          <div className="mt-1 flex gap-2">
            <Input id="tenant-query" type="search" maxLength={100} placeholder="Tên, đường dẫn, chủ, số điện thoại" value={draft} onChange={(event) => setDraft(event.target.value)} />
            <Button type="submit" variant="secondary">Tìm</Button>
          </div>
        </form>
        <div>
          <label htmlFor="tenant-status" className="block text-sm font-semibold">Lọc theo trạng thái</label>
          <select
            id="tenant-status"
            className="mt-1 w-full md:w-52"
            value={status}
            onChange={(event) => {
              setStatus(event.target.value as TenantStatus | "");
              setPage(0);
            }}
          >
            <option value="">Tất cả</option>
            {TENANT_STATUSES.map((value) => <option key={value} value={value}>{TENANT_STATUS_LABELS[value]}</option>)}
          </select>
        </div>
        <div>
          <label htmlFor="tenant-sort" className="block text-sm font-semibold">Sắp xếp</label>
          <select id="tenant-sort" className="mt-1 w-full md:w-52" value={sort} onChange={(event) => { setSort(event.target.value as TenantSort); setPage(0); }}>
            <option value="NEWEST">Mới tạo trước</option>
            <option value="OLDEST">Cũ trước</option>
            <option value="NAME">Tên A → Z</option>
            <option value="RECENTLY_UPDATED">Mới cập nhật</option>
          </select>
        </div>
      </Card>

      {changing ? (
        <ReasonConfirm
          key={changing.id}
          title={`${changing.status === "ACTIVE" ? "Tạm khóa" : "Mở lại"} ${changing.name}`}
          reasons={STATUS_REASONS}
          onCancel={() => setChanging(undefined)}
          onConfirm={async (reason) => {
            await changeTenantStatus(changing.id, changing.status === "ACTIVE" ? "suspend" : "reactivate", reason);
            notify(changing.status === "ACTIVE" ? `Đã tạm khóa ${changing.name}.` : `Đã mở lại ${changing.name}.`);
            setChanging(undefined);
            await load();
          }}
        >
          {changing.status === "ACTIVE" ? "Mọi người của trung tâm mất quyền truy cập ngay. Dữ liệu giữ nguyên." : "Người của trung tâm đăng nhập và làm việc lại được."}
        </ReasonConfirm>
      ) : null}

      {viewing ? <TenantQuickView tenant={viewing} plan={planLabel(viewing)} owner={ownerLabel(viewing)} onClose={() => setViewing(undefined)} onChanged={() => { setViewing(undefined); void load(); }} /> : null}
      {paying ? <BillingDialog task="pay" tenantId={paying.id} tenantName={paying.name} onClose={() => setPaying(undefined)} onPaid={() => void load()} /> : null}

      <div className="mt-5" aria-live="polite">
        {isLoading ? <Spinner label="Đang tải danh sách trung tâm" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Chưa có trung tâm nào phù hợp với bộ lọc.</Alert> : null}
      </div>

      {!isLoading && !error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3 hidden md:block">
            <table className="ui-table">
              <thead>
                <tr><th>Trung tâm</th><th>Chủ</th><th>Gói</th><th>Trạng thái</th><th>Cập nhật</th><th><span className="sr-only">Thao tác</span></th></tr>
              </thead>
              <tbody>
                {result.items.map((tenant) => (
                  <tr key={tenant.id}>
                    <td><span className="block font-semibold">{tenant.name}</span><span className="text-muted">{tenant.slug}</span></td>
                    <td>{ownerLabel(tenant)}</td>
                    <td>{planLabel(tenant)}</td>
                    <td><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge></td>
                    <td>{formatDateTime(tenant.updatedAt)}</td>
                    <td className="ui-num">
                      <div className="flex flex-wrap items-center justify-end gap-2">
                        <Button variant="ghost" size="sm" onClick={() => setViewing(tenant)}>Xem nhanh</Button>
                        <Link className="ui-link" href={`/platform/tenants/${tenant.id}`}>Xem chi tiết</Link>
                        {canBill && tenant.status !== "ARCHIVED" ? <Button variant="secondary" size="sm" onClick={() => setPaying(tenant)}>Ghi thu</Button> : null}
                        {canManage && (tenant.status === "ACTIVE" || tenant.status === "SUSPENDED") ? (
                          <Button variant="ghost" size="sm" onClick={() => setChanging(tenant)}>{tenant.status === "ACTIVE" ? "Tạm khóa" : "Mở lại"}</Button>
                        ) : null}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-4 grid gap-3 md:hidden">
            {result.items.map((tenant) => (
              <Link key={tenant.id} href={`/platform/tenants/${tenant.id}`}>
                <Card className="p-4 hover:border-primary">
                  <div className="flex items-start justify-between gap-3"><div><p className="font-semibold">{tenant.name}</p><p className="text-sm text-muted">{tenant.slug}</p></div><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge></div>
                  <p className="mt-3 text-sm">{ownerLabel(tenant)} · {planLabel(tenant)}</p>
                  <p className="mt-1 text-xs text-muted">Cập nhật {formatDateTime(tenant.updatedAt)}</p>
                </Card>
              </Link>
            ))}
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
