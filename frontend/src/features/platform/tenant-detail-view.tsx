"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { changeTenantStatus, getTenant, retryProvision } from "@/services/tenant-service";
import { PLATFORM_TENANT_MANAGE, PLATFORM_USER_MANAGE } from "@/types/auth";
import type { ReasonCode, TenantDetail } from "@/types/tenant";

import { OwnerPasswordLink } from "./owner-password-link";
import { usePlatformPermission } from "./platform-access";
import { SubscriptionPanel } from "./subscription-panel";
import { TenantProfileCard } from "./tenant-profile-card";
import { PROVISION_ERROR_LABELS, statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";

const reasons: Array<{ value: ReasonCode; label: string }> = [
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ trung tâm" },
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
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const canSupportAccounts = usePlatformPermission(PLATFORM_USER_MANAGE);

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

  if (isLoading) return <Spinner label="Đang tải chi tiết trung tâm" />;
  if (!tenant) return error ? <ErrorNotice error={error} /> : null;

  return (
    <div>
      <PageHeader back={{ href: "/platform/tenants", label: "Danh sách trung tâm" }} title={tenant.name} meta={tenant.slug} actions={<Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge>} />
      <Link className="ui-link mb-3 inline-block text-sm" href={`/platform/audit?tenantId=${tenant.id}`}>Xem nhật ký của trung tâm</Link>
      {error ? <div className="mt-5"><ErrorNotice error={error} /></div> : null}

      <div className="grid gap-3 lg:grid-cols-2">
        <TenantProfileCard tenant={tenant} canEdit={canManage && tenant.status !== "ARCHIVED"} onSaved={setTenant} />
        <Card className="p-4"><h2>Chủ đang hoạt động</h2>{tenant.status === "PROVISIONING" ? <p className="mt-2 text-sm text-muted">Chủ chỉ đăng nhập được sau khi trung tâm chuyển sang Hoạt động.</p> : null}<ul className="mt-4 space-y-3">{tenant.owners.map((owner) => <li key={owner.userId}>{canSupportAccounts ? <Link className="ui-link block font-semibold" href={`/platform/accounts/${owner.userId}`}>{owner.displayName}</Link> : <span className="block font-semibold">{owner.displayName}</span>}<span className="break-all text-xs text-muted">{owner.userId}</span>{owner.hasSignedIn === false ? <p className="mt-1 text-sm text-warning">Chưa đăng nhập lần nào. Tạo link đặt mật khẩu và gửi cho chủ.</p> : null}{canSupportAccounts ? <OwnerPasswordLink userId={owner.userId} name={owner.displayName} /> : null}</li>)}</ul>{tenant.owners.length === 0 ? <p className="mt-3 text-sm text-muted">Chưa có chủ đang hoạt động.</p> : null}</Card>
        <Card className="p-4 lg:col-span-2"><h2>Provisioning</h2>{tenant.provisioning ? <dl className="mt-4 grid gap-4 sm:grid-cols-3"><div><dt className="text-sm text-muted">Trạng thái job</dt><dd className="mt-1 font-semibold">{tenant.provisioning.status}</dd></div><div><dt className="text-sm text-muted">Số lần nhận job</dt><dd className="mt-1 font-semibold">{tenant.provisioning.attempts}</dd></div><div><dt className="text-sm text-muted">Lỗi</dt><dd className={`mt-1 font-semibold ${tenant.provisioning.errorCode ? "text-danger" : ""}`}>{tenant.provisioning.errorCode ? PROVISION_ERROR_LABELS[tenant.provisioning.errorCode] : "Không có"}</dd></div></dl> : <p className="mt-3 text-sm text-muted">Chưa có job provisioning.</p>}</Card>
      </div>

      <SubscriptionPanel tenantId={tenant.id} canManage={canManage} />

      {canManage ? (
        <Card className="mt-3 p-4"><h2>Thao tác quản trị</h2><p className="mt-1 text-sm text-muted">Mọi thay đổi trạng thái được backend kiểm quyền và ghi audit.</p><label htmlFor="reason" className="mt-4 block text-sm font-semibold">Lý do</label><select id="reason" className="mt-1 w-full sm:max-w-md" value={reason} onChange={(e) => setReason(e.target.value as ReasonCode)}>{reasons.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}</select><div className="mt-4 flex flex-wrap gap-3">{tenant.status === "ACTIVE" ? <Button disabled={!!pendingAction} onClick={() => void runAction("suspend")}>Tạm khóa</Button> : null}{tenant.status === "SUSPENDED" ? <Button disabled={!!pendingAction} onClick={() => void runAction("reactivate")}>Kích hoạt lại</Button> : null}{["ACTIVE", "SUSPENDED", "FAILED"].includes(tenant.status) ? <Button variant="danger" disabled={!!pendingAction} onClick={() => void runAction("archive")}>Lưu trữ</Button> : null}{tenant.status === "FAILED" ? <Button variant="secondary" disabled={!!pendingAction} onClick={() => void runAction("retry-provision")}>Thử lại provisioning</Button> : null}</div>{pendingAction ? <Alert className="mt-4">Đang xử lý thao tác…</Alert> : null}</Card>
      ) : null}
    </div>
  );
}
