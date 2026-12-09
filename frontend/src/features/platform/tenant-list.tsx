"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { buttonClass, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Icon } from "@/components/ui/icon";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Pager } from "@/components/ui/pager";
import { Tabs } from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatDate, formatDateTime } from "@/lib/utils";
import { getPlatformDashboard } from "@/services/dashboard-service";
import { changeTenantStatus, downloadCentersCsv, listTenants } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_BILLING_RECORD, PLATFORM_TENANT_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import { TENANT_STATUSES, type ReasonCode, type TenantListItem, type TenantSort, type TenantStatus } from "@/types/tenant";

import { BillingDialog } from "./billing-dialogs";
import { CreateTenantForm } from "./create-tenant-form";
import { ExportButton } from "./export-button";
import { usePlatformPermission } from "./platform-access";
import { ReasonConfirm } from "./reason-confirm";
import { TenantDrawer } from "./tenant-drawer";
import { statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";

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
  const [viewing, setViewing] = useState<{ id: string; name: string }>();
  const [isCreating, setIsCreating] = useState(false);
  const [paying, setPaying] = useState<TenantListItem>();
  const notify = useToast();
  const canBill = usePlatformPermission(PLATFORM_BILLING_RECORD);
  const [draft, setDraft] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<TenantListItem>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const canRead = usePlatformPermission(PLATFORM_TENANT_READ);
  const [counts, setCounts] = useState<Partial<Record<TenantStatus, number>>>();

  // Số trên mỗi tab; không đọc được thì tab chỉ còn tên.
  useEffect(() => {
    if (!canRead) return;
    getPlatformDashboard()
      .then(({ tenants }) => setCounts({ ACTIVE: tenants.active, PROVISIONING: tenants.provisioning, FAILED: tenants.failed, SUSPENDED: tenants.suspended }))
      .catch(() => undefined);
  }, [canRead, result]);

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
        actions={(
          <>
            <ExportButton fileName="trung-tam.csv" load={() => downloadCentersCsv()} />
            {canManage ? <DrawerLink href="/platform/tenants/new" className={buttonClass()} onOpen={() => setIsCreating(true)}><Icon name="plus" />Tạo trung tâm</DrawerLink> : null}
          </>
        )}
      />

      <Tabs
        label="Trạng thái trung tâm"
        active={status || "ALL"}
        onChange={(next) => { setStatus(next === "ALL" ? "" : next); setPage(0); }}
        items={[
          { id: "ALL" as const, label: "Tất cả" },
          ...TENANT_STATUSES.map((value) => ({ id: value, label: counts && value in counts ? `${TENANT_STATUS_LABELS[value]} · ${counts[value]}` : TENANT_STATUS_LABELS[value] })),
        ]}
      />
      <div className="mt-3 flex flex-col gap-2 md:flex-row md:justify-between">
        <form
          role="search"
          className="flex gap-2 md:w-96"
          onSubmit={(event) => {
            event.preventDefault();
            setQuery(draft.trim());
            setPage(0);
          }}
        >
          <Input type="search" aria-label="Tìm trung tâm" maxLength={100} placeholder="Tên, đường dẫn, chủ, số điện thoại" value={draft} onChange={(event) => setDraft(event.target.value)} />
          <IconButton type="submit" icon="search" label="Tìm" variant="secondary" size="md" />
        </form>
        <select aria-label="Sắp xếp" value={sort} onChange={(event) => { setSort(event.target.value as TenantSort); setPage(0); }}>
          <option value="NEWEST">Mới tạo trước</option>
          <option value="OLDEST">Cũ trước</option>
          <option value="NAME">Tên A → Z</option>
          <option value="RECENTLY_UPDATED">Mới cập nhật</option>
        </select>
      </div>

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

      {isCreating ? (
        <Dialog title="Tạo trung tâm" onClose={() => setIsCreating(false)}>
          <CreateTenantForm onCancel={() => setIsCreating(false)} onCreated={(tenant) => { setIsCreating(false); setViewing({ id: tenant.id, name: tenant.name }); void load(); }} />
        </Dialog>
      ) : null}
      {viewing ? <TenantDrawer key={viewing.id} tenant={viewing} onClose={() => { setViewing(undefined); void load(); }} /> : null}
      {paying ? <BillingDialog task="pay" tenantId={paying.id} tenantName={paying.name} onClose={() => setPaying(undefined)} onPaid={() => void load()} /> : null}

      <div className="mt-5" aria-live="polite">
        {isLoading && !result ? <Spinner label="Đang tải danh sách trung tâm" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Chưa có trung tâm nào phù hợp với bộ lọc.</Alert> : null}
      </div>

      {!error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3 hidden md:block">
            <table className="ui-table">
              <thead>
                <tr><th>Trung tâm</th><th>Chủ</th><th>Gói</th><th>Trạng thái</th><th>Cập nhật</th><th><span className="sr-only">Thao tác</span></th></tr>
              </thead>
              <tbody>
                {result.items.map((tenant) => (
                  <tr key={tenant.id} className="ui-row-open" onClick={rowOpen(() => setViewing(tenant))}>
                    <td><DrawerLink className="ui-link font-semibold" href={`/platform/tenants/${tenant.id}`} onOpen={() => setViewing(tenant)}>{tenant.name}</DrawerLink><span className="block text-muted">{tenant.slug}</span></td>
                    <td>{ownerLabel(tenant)}</td>
                    <td>{planLabel(tenant)}</td>
                    <td><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge></td>
                    <td>{formatDateTime(tenant.updatedAt)}</td>
                    <td className="ui-num">
                      <div className="flex items-center justify-end gap-1">
                        {canBill && tenant.status !== "ARCHIVED" ? <IconButton icon="wallet" label="Ghi thu" onClick={() => setPaying(tenant)} /> : null}
                        {canManage && tenant.status === "ACTIVE" ? <IconButton icon="lock" label="Tạm khóa" onClick={() => setChanging(tenant)} /> : null}
                        {canManage && tenant.status === "SUSPENDED" ? <IconButton icon="unlock" label="Mở lại" onClick={() => setChanging(tenant)} /> : null}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-4 grid gap-3 md:hidden">
            {result.items.map((tenant) => (
                <Card key={tenant.id} className="p-4">
                  <div className="flex items-start justify-between gap-3"><div><DrawerLink className="ui-link font-semibold" href={`/platform/tenants/${tenant.id}`} onOpen={() => setViewing(tenant)}>{tenant.name}</DrawerLink><p className="text-sm text-muted">{tenant.slug}</p></div><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge></div>
                  <p className="mt-3 text-sm">{ownerLabel(tenant)} · {planLabel(tenant)}</p>
                  <p className="mt-1 text-xs text-muted">Cập nhật {formatDateTime(tenant.updatedAt)}</p>
                </Card>
            ))}
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="trung tâm" onPage={setPage} />
        </>
      ) : null}
    </div>
  );
}
