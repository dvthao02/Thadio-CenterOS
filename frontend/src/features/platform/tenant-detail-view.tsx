"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Badge } from "@/components/ui/badge";
import { Button, buttonClass, IconButton } from "@/components/ui/button";
import { Icon } from "@/components/ui/icon";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs, type TabItem } from "@/components/ui/tabs";
import { getTenant } from "@/services/tenant-service";
import { PLATFORM_ANNOUNCEMENT_MANAGE, PLATFORM_AUDIT_READ, PLATFORM_BILLING_READ, PLATFORM_BILLING_RECORD, PLATFORM_SUBSCRIPTION_MANAGE, PLATFORM_SUPPORT_READ, PLATFORM_TENANT_MANAGE } from "@/types/auth";
import type { TenantDetail } from "@/types/tenant";

import { AuditLog } from "./audit-log";
import { BillingDialog, type BillingTask } from "./billing-dialogs";
import { CareNotes } from "./care-notes";
import { OwnerManager } from "./owner-manager";
import { PaymentList } from "./payment-list";
import { usePlatformPermission } from "./platform-access";
import { SubscriptionPanel } from "./subscription-panel";
import { TENANT_TABS, type TenantTab } from "./tenant-tabs";
import { TenantMembers } from "./tenant-members";
import { TenantProfileCard } from "./tenant-profile-card";
import { PROVISION_ERROR_LABELS, statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";
import { TenantStatusActions } from "./tenant-status-actions";
import { TenantSupportCases } from "./tenant-support-cases";
import { UsageCard } from "./usage-card";

/** Hồ sơ một trung tâm: mọi thứ liên quan nằm ở một chỗ, chia theo tab. */
export function TenantDetailView({ id, initialTab = "overview" }: { id: string; initialTab?: TenantTab }) {
  const [tenant, setTenant] = useState<TenantDetail>();
  const [tab, setTab] = useState<TenantTab>(initialTab);
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const [task, setTask] = useState<BillingTask>();
  // Đổi số này để các khối thuê bao và khoản thu tải lại sau khi ghi thu.
  const [billingRevision, setBillingRevision] = useState(0);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const canBill = usePlatformPermission(PLATFORM_BILLING_READ);
  const canRecord = usePlatformPermission(PLATFORM_BILLING_RECORD);
  const canSubscribe = usePlatformPermission(PLATFORM_SUBSCRIPTION_MANAGE);
  const canCare = usePlatformPermission(PLATFORM_SUPPORT_READ);
  const canAnnounce = usePlatformPermission(PLATFORM_ANNOUNCEMENT_MANAGE);
  const canAudit = usePlatformPermission(PLATFORM_AUDIT_READ);

  const load = useCallback(async () => {
    setIsLoading(true);
    try { setTenant(await getTenant(id)); } catch (failure) { setError(failure); } finally { setIsLoading(false); }
  }, [id]);

  useEffect(() => {
    // Hoãn một tick: load() đặt state ngay đầu hàm nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [load]);

  function selectTab(next: TenantTab) {
    setTab(next);
    // Giữ tab khi tải lại trang hoặc gửi đường dẫn, không thêm mục vào lịch sử trình duyệt.
    // Đang xem trong ngăn trên một danh sách thì không đụng đường dẫn của danh sách.
    if (window.location.pathname.endsWith(id)) window.history.replaceState(window.history.state, "", next === "overview" ? window.location.pathname : `?tab=${next}`);
  }

  if (isLoading) return <Spinner label="Đang tải chi tiết trung tâm" />;
  if (!tenant) return error ? <ErrorNotice error={error} /> : null;

  const allowed: Record<TenantTab, boolean> = { overview: true, billing: true, people: true, care: canCare, audit: canAudit };
  const tabs: TabItem<TenantTab>[] = TENANT_TABS.filter((item) => allowed[item.id]);
  const active = allowed[tab] ? tab : "overview";

  return (
    <div>
      <PageHeader back={{ href: "/platform/tenants", label: "Danh sách trung tâm" }} title={tenant.name} meta={tenant.slug} actions={<><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge>{canManage ? <TenantStatusActions tenant={tenant} onChanged={setTenant} onError={setError} /> : null}</>} />
      <Tabs label="Hồ sơ trung tâm" items={tabs} active={active} onChange={selectTab} />
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}

      <div className="mt-3 grid gap-3" role="tabpanel" aria-label={tabs.find((item) => item.id === active)?.label}>
        {active === "overview" ? (
          <>
            <UsageCard tenantId={tenant.id} />
            <div className="grid gap-3 lg:grid-cols-2">
              <TenantProfileCard tenant={tenant} canEdit={canManage && tenant.status !== "ARCHIVED"} onSaved={setTenant} />
              <Card className="p-4">
                <h2>Provisioning</h2>
                {tenant.provisioning ? (
                  <dl className="mt-4 grid gap-4 sm:grid-cols-3">
                    <div><dt className="text-sm text-muted">Trạng thái job</dt><dd className="mt-1 font-semibold">{tenant.provisioning.status}</dd></div>
                    <div><dt className="text-sm text-muted">Số lần nhận job</dt><dd className="mt-1 font-semibold">{tenant.provisioning.attempts}</dd></div>
                    <div><dt className="text-sm text-muted">Lỗi</dt><dd className={`mt-1 font-semibold ${tenant.provisioning.errorCode ? "text-danger" : ""}`}>{tenant.provisioning.errorCode ? PROVISION_ERROR_LABELS[tenant.provisioning.errorCode] : "Không có"}</dd></div>
                  </dl>
                ) : <p className="mt-3 text-sm text-muted">Chưa có job provisioning.</p>}
              </Card>
            </div>
          </>
        ) : null}

        {active === "billing" ? (
          <>
            {canBill && tenant.status !== "ARCHIVED" ? (
              <div className="flex flex-wrap gap-2">
                {canRecord ? <Button icon="wallet" onClick={() => setTask("pay")}>Ghi thu và gia hạn</Button> : null}
                <IconButton icon="bell" label="Nhắc phí" variant="secondary" size="md" onClick={() => setTask("remind")} />
              </div>
            ) : null}
            <SubscriptionPanel key={`subscription-${billingRevision}`} tenantId={tenant.id} canManage={canSubscribe} />
            {canBill ? <PaymentList key={`payments-${billingRevision}`} tenantId={tenant.id} embedded /> : null}
          </>
        ) : null}

        {active === "people" ? (
          <>
            <OwnerManager tenant={tenant} onChanged={setTenant} />
            <TenantMembers tenant={tenant} />
          </>
        ) : null}

        {active === "care" ? (
          <div className="grid items-start gap-3 lg:grid-cols-2">
            {canAnnounce && tenant.status !== "ARCHIVED" ? (
              <p className="text-sm lg:col-span-2"><Link className={buttonClass("secondary", "sm")} href={`/platform/announcements?tenant=${tenant.id}`}><Icon name="send" />Gửi thông báo đến trung tâm này</Link></p>
            ) : null}
            <CareNotes tenantId={tenant.id} />
            <TenantSupportCases tenantId={tenant.id} tenantName={tenant.name} />
          </div>
        ) : null}

        {active === "audit" ? <AuditLog tenantId={tenant.id} embedded /> : null}
      </div>

      {task ? <BillingDialog task={task} tenantId={tenant.id} tenantName={tenant.name} onClose={() => setTask(undefined)} onPaid={() => setBillingRevision((value) => value + 1)} /> : null}
    </div>
  );
}
