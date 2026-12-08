"use client";

import { useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";
import { formatDate } from "@/lib/utils";
import { changeTenantSubscription } from "@/services/tenant-service";
import { PLATFORM_BILLING_MANAGE, PLATFORM_TENANT_MANAGE } from "@/types/auth";
import type { SubscriptionOverviewItem } from "@/types/tenant";

import { BillingDialog, type BillingTask } from "./billing-dialogs";
import { usePlatformPermission } from "./platform-access";

const EXTRA_DAYS = 14;

/** Ngày hết hạn mới khi cho thêm dùng thử: nối từ ngày đang có nếu còn hạn, nếu đã hết thì từ hôm nay (giờ Việt Nam). */
export function extendedTrialEnd(endsOn: string | null, now = new Date()): string {
  const today = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(now);
  const base = new Date(`${endsOn && endsOn > today ? endsOn : today}T00:00:00Z`);
  base.setUTCDate(base.getUTCDate() + EXTRA_DAYS);
  return base.toISOString().slice(0, 10);
}

/** Việc làm ngay trên một dòng thuê bao. */
export function SubscriptionActions({ item, onChanged }: { item: SubscriptionOverviewItem; onChanged: () => void }) {
  const notify = useToast();
  const [task, setTask] = useState<BillingTask>();
  const canBill = usePlatformPermission(PLATFORM_BILLING_MANAGE);
  const canManage = usePlatformPermission(PLATFORM_TENANT_MANAGE);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const canExtend = canManage && item.planCode !== null && (item.state === "TRIAL" || item.state === "EXPIRED");

  async function extend() {
    if (!item.planCode) return;
    const endsOn = extendedTrialEnd(item.endsOn);
    if (!window.confirm(`Cho ${item.tenantName} dùng thử đến hết ngày ${formatDate(endsOn)}?`)) return;
    setError(undefined);
    setIsSubmitting(true);
    try {
      await changeTenantSubscription(item.tenantId, { planCode: item.planCode, status: "TRIAL", endsOn, note: "Cho thêm dùng thử" });
      notify(`${item.tenantName} được dùng thử đến hết ngày ${formatDate(endsOn)}.`);
      onChanged();
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="flex flex-wrap items-center gap-2">
      {canBill ? <Button variant="secondary" size="sm" onClick={() => setTask("pay")}>Ghi thu</Button> : null}
      {canBill ? <Button variant="ghost" size="sm" onClick={() => setTask("remind")}>Nhắc phí</Button> : null}
      {canExtend ? <Button variant="ghost" size="sm" disabled={isSubmitting} onClick={() => void extend()}>Thêm {EXTRA_DAYS} ngày thử</Button> : null}
      {error ? <ErrorNotice error={error} /> : null}
      {task ? <BillingDialog task={task} tenantId={item.tenantId} tenantName={item.tenantName} onClose={() => setTask(undefined)} onPaid={onChanged} /> : null}
    </div>
  );
}
