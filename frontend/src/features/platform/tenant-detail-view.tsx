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
import { changeTenantStatus, getTenant, retryProvision } from "@/services/tenant-service";
import { PLATFORM_TENANT_MANAGE, hasPlatformPermission } from "@/types/auth";
import type { ReasonCode, TenantDetail } from "@/types/tenant";

import { PermissionNote } from "./permission-note";
import { SubscriptionPanel } from "./subscription-panel";
import { PROVISION_ERROR_LABELS, statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";

const reasons: Array<{ value: ReasonCode; label: string }> = [
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ tổ chức" },
  { value: "NON_PAYMENT", label: "Chưa thanh toán dịch vụ" },
  { value: "POLICY_VIOLATION", label: "Vi phạm chính sách" },
  { value: "OTHER", label: "Lý do khác" },
];

export function TenantDetailView({ id }: { id: string }) {
  const [tenant, setTenant] = useState<TenantDetail>();
  const [reason, setReason] = useState<ReasonCode>("OTHER");
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [pendingAction, setPendingAction] = useState<string>();
  const { user } = useCurrentUser();
  const canManage = user ? hasPlatformPermission(user, PLATFORM_TENANT_MANAGE) : false;

  const load = useCallback(async () => {
    setIsLoading(true);
    try { setTenant(await getTenant(id)); } catch (reasonValue) { setError(reasonValue); } finally { setIsLoading(false); }
  }, [id]);

  useEffect(() => {
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [load]);

  async function runAction(action: "suspend" | "reactivate" | "archive" | "retry-provision") {
    setPendingAction(action);
    setError(undefined);
    try {
      setTenant(action === "retry-provision" ? await retryProvision(id) : await changeTenantStatus(id, action, reason));
    } catch (reasonValue) {
      setError(reasonValue);
    } finally {
      setPendingAction(undefined);
    }
  }

  if (isLoading) return <Spinner label="Đang tải chi tiết tổ chức" />;
  if (!tenant) return error ? <ErrorNotice error={error} /> : null;

  return (
    <div className="mx-auto max-w-5xl">
      <Link href="/platform/tenants" className="text-sm font-bold text-cyan-800 hover:underline">← Danh sách tổ chức</Link>
      <div className="mt-5 flex flex-wrap items-start justify-between gap-4"><div><h1 className="text-3xl font-black tracking-tight">{tenant.name}</h1><p className="mt-1 text-slate-500">{tenant.slug}</p></div><span className={`rounded-full px-3 py-1.5 text-sm font-bold ${statusTone(tenant.status)}`}>{TENANT_STATUS_LABELS[tenant.status]}</span></div>
      {user && user.platformPermissions === undefined ? <PermissionNote /> : null}
      {error ? <div className="mt-5"><ErrorNotice error={error} /></div> : null}

      <div className="mt-6 grid gap-5 lg:grid-cols-2">
        <Card className="p-5"><h2 className="text-lg font-bold">Thông tin</h2><dl className="mt-4 grid gap-3 text-sm"><div><dt className="text-slate-500">Mã tổ chức</dt><dd className="mt-1 break-all font-mono">{tenant.id}</dd></div><div><dt className="text-slate-500">Ngày tạo</dt><dd className="mt-1">{formatDateTime(tenant.createdAt)}</dd></div><div><dt className="text-slate-500">Cập nhật</dt><dd className="mt-1">{formatDateTime(tenant.updatedAt)}</dd></div></dl></Card>
        <Card className="p-5"><h2 className="text-lg font-bold">Chủ đang hoạt động</h2><ul className="mt-4 space-y-3">{tenant.owners.map((owner) => <li key={owner.userId}><span className="block font-semibold">{owner.displayName}</span><span className="break-all text-xs text-slate-500">{owner.userId}</span></li>)}</ul>{tenant.owners.length === 0 ? <p className="mt-3 text-sm text-slate-500">Chưa có chủ đang hoạt động.</p> : null}</Card>
        <Card className="p-5 lg:col-span-2"><h2 className="text-lg font-bold">Provisioning</h2>{tenant.provisioning ? <dl className="mt-4 grid gap-4 sm:grid-cols-3"><div><dt className="text-sm text-slate-500">Trạng thái job</dt><dd className="mt-1 font-bold">{tenant.provisioning.status}</dd></div><div><dt className="text-sm text-slate-500">Số lần nhận job</dt><dd className="mt-1 font-bold">{tenant.provisioning.attempts}</dd></div><div><dt className="text-sm text-slate-500">Lỗi</dt><dd className="mt-1 font-bold text-red-700">{tenant.provisioning.errorCode ? PROVISION_ERROR_LABELS[tenant.provisioning.errorCode] : "Không có"}</dd></div></dl> : <p className="mt-3 text-sm text-slate-500">Chưa có job provisioning.</p>}</Card>
      </div>

      <SubscriptionPanel tenantId={tenant.id} canManage={canManage} />

      {canManage ? (
        <Card className="mt-5 p-5"><h2 className="text-lg font-bold">Thao tác quản trị</h2><p className="mt-1 text-sm text-slate-600">Mọi thay đổi trạng thái được backend kiểm quyền và ghi audit.</p><label htmlFor="reason" className="mt-4 block text-sm font-semibold">Lý do</label><select id="reason" className="mt-2 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 sm:max-w-md" value={reason} onChange={(e) => setReason(e.target.value as ReasonCode)}>{reasons.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}</select><div className="mt-4 flex flex-wrap gap-3">{tenant.status === "ACTIVE" ? <Button disabled={!!pendingAction} onClick={() => void runAction("suspend")}>Tạm khóa</Button> : null}{tenant.status === "SUSPENDED" ? <Button disabled={!!pendingAction} onClick={() => void runAction("reactivate")}>Kích hoạt lại</Button> : null}{["ACTIVE", "SUSPENDED", "FAILED"].includes(tenant.status) ? <Button variant="danger" disabled={!!pendingAction} onClick={() => void runAction("archive")}>Lưu trữ</Button> : null}{tenant.status === "FAILED" ? <Button variant="secondary" disabled={!!pendingAction} onClick={() => void runAction("retry-provision")}>Thử lại provisioning</Button> : null}</div>{pendingAction ? <Alert className="mt-4">Đang xử lý thao tác…</Alert> : null}</Card>
      ) : null}
    </div>
  );
}
