"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, buttonClass } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { useCurrentUser } from "@/hooks/use-current-user";
import { formatDateTime } from "@/lib/utils";
import { listTenants } from "@/services/tenant-service";
import type { PageResponse } from "@/types/api";
import { PLATFORM_TENANT_MANAGE, hasPlatformPermission } from "@/types/auth";
import { TENANT_STATUSES, type TenantStatus, type TenantSummary } from "@/types/tenant";

import { PermissionNote } from "./permission-note";
import { statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";

export function TenantList() {
  const [status, setStatus] = useState<TenantStatus | "">("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<TenantSummary>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const { user } = useCurrentUser();
  const canManage = user ? hasPlatformPermission(user, PLATFORM_TENANT_MANAGE) : false;

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(undefined);
    try {
      setResult(await listTenants({ status, page, size: 10 }));
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [page, status]);

  useEffect(() => {
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [load]);

  return (
    <div>
      <PageHeader
        title="Tổ chức"
        meta={result ? `${result.totalItems} tổ chức` : undefined}
        actions={canManage ? <Link href="/platform/tenants/new" className={buttonClass()}>Tạo tổ chức</Link> : null}
      />

      {user && user.platformPermissions === undefined ? <PermissionNote /> : null}

      <Card className="p-3">
        <label htmlFor="tenant-status" className="block text-sm font-semibold">Lọc theo trạng thái</label>
        <select
          id="tenant-status"
          className="mt-1 w-full sm:max-w-xs"
          value={status}
          onChange={(event) => {
            setStatus(event.target.value as TenantStatus | "");
            setPage(0);
          }}
        >
          <option value="">Tất cả</option>
          {TENANT_STATUSES.map((value) => <option key={value} value={value}>{TENANT_STATUS_LABELS[value]}</option>)}
        </select>
      </Card>

      <div className="mt-5" aria-live="polite">
        {isLoading ? <Spinner label="Đang tải danh sách tổ chức" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>Chưa có tổ chức nào phù hợp với bộ lọc.</Alert> : null}
      </div>

      {!isLoading && !error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3 hidden md:block">
            <table className="ui-table">
              <thead>
                <tr><th>Tổ chức</th><th>Trạng thái</th><th>Cập nhật</th><th><span className="sr-only">Thao tác</span></th></tr>
              </thead>
              <tbody>
                {result.items.map((tenant) => (
                  <tr key={tenant.id}>
                    <td><span className="block font-semibold">{tenant.name}</span><span className="text-muted">{tenant.slug}</span></td>
                    <td><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge></td>
                    <td>{formatDateTime(tenant.updatedAt)}</td>
                    <td className="ui-num"><Link className="ui-link" href={`/platform/tenants/${tenant.id}`}>Xem chi tiết</Link></td>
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
                  <p className="mt-3 text-xs text-muted">Cập nhật {formatDateTime(tenant.updatedAt)}</p>
                </Card>
              </Link>
            ))}
          </div>
          <div className="mt-5 flex items-center justify-between">
            <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-sm text-muted">Trang {result.page + 1} · {result.totalItems} tổ chức</span>
            <Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}
    </div>
  );
}
