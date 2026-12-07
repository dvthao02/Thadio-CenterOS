"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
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
    <div className="mx-auto max-w-6xl">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Platform</p>
          <h1 className="mt-2 text-3xl font-black tracking-tight">Tổ chức</h1>
          <p className="mt-2 text-slate-600">Theo dõi vòng đời và trạng thái khởi tạo tenant.</p>
        </div>
        {canManage ? (
          <Link href="/platform/tenants/new" className="inline-flex min-h-11 items-center justify-center rounded-xl bg-cyan-800 px-4 py-2 text-sm font-bold text-white hover:bg-cyan-900">
            Tạo tổ chức
          </Link>
        ) : null}
      </div>

      {user && user.platformPermissions === undefined ? <PermissionNote /> : null}

      <Card className="mt-6 p-4 sm:p-5">
        <label htmlFor="tenant-status" className="block text-sm font-semibold">Lọc theo trạng thái</label>
        <select
          id="tenant-status"
          className="mt-2 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 sm:max-w-xs"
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
          <div className="mt-4 hidden overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm md:block">
            <table className="w-full border-collapse text-left text-sm">
              <thead className="bg-slate-50 text-slate-600">
                <tr><th className="p-4">Tổ chức</th><th className="p-4">Trạng thái</th><th className="p-4">Cập nhật</th><th className="p-4"><span className="sr-only">Thao tác</span></th></tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {result.items.map((tenant) => (
                  <tr key={tenant.id}>
                    <td className="p-4"><span className="block font-bold">{tenant.name}</span><span className="text-slate-500">{tenant.slug}</span></td>
                    <td className="p-4"><span className={`rounded-full px-2.5 py-1 text-xs font-bold ${statusTone(tenant.status)}`}>{TENANT_STATUS_LABELS[tenant.status]}</span></td>
                    <td className="p-4 text-slate-600">{formatDateTime(tenant.updatedAt)}</td>
                    <td className="p-4 text-right"><Link className="font-bold text-cyan-800 hover:underline" href={`/platform/tenants/${tenant.id}`}>Xem chi tiết</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-4 grid gap-3 md:hidden">
            {result.items.map((tenant) => (
              <Link key={tenant.id} href={`/platform/tenants/${tenant.id}`}>
                <Card className="p-4 hover:border-cyan-400">
                  <div className="flex items-start justify-between gap-3"><div><p className="font-bold">{tenant.name}</p><p className="text-sm text-slate-500">{tenant.slug}</p></div><span className={`rounded-full px-2 py-1 text-xs font-bold ${statusTone(tenant.status)}`}>{TENANT_STATUS_LABELS[tenant.status]}</span></div>
                  <p className="mt-3 text-xs text-slate-500">Cập nhật {formatDateTime(tenant.updatedAt)}</p>
                </Card>
              </Link>
            ))}
          </div>
          <div className="mt-5 flex items-center justify-between">
            <Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-sm text-slate-600">Trang {result.page + 1} · {result.totalItems} tổ chức</span>
            <Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}
    </div>
  );
}
