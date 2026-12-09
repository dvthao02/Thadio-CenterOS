"use client";

import { useState } from "react";

import { IconButton } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { useToast } from "@/components/ui/toast";
import { formatDate } from "@/lib/utils";
import { changeTenantSubscription } from "@/services/tenant-service";
import { PLATFORM_BILLING_READ, PLATFORM_BILLING_RECORD, PLATFORM_SUBSCRIPTION_MANAGE } from "@/types/auth";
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
  const canBill = usePlatformPermission(PLATFORM_BILLING_READ);
  const canRecord = usePlatformPermission(PLATFORM_BILLING_RECORD);
  const canManage = usePlatformPermission(PLATFORM_SUBSCRIPTION_MANAGE);
  const [extendTo, setExtendTo] = useState<string>();
  const canExtend = canManage && item.planCode !== null && (item.state === "TRIAL" || item.state === "EXPIRED");

  async function extend(endsOn: string) {
    if (!item.planCode) return;
    await changeTenantSubscription(item.tenantId, { planCode: item.planCode, status: "TRIAL", endsOn, note: "Cho thêm dùng thử" });
    setExtendTo(undefined);
    notify(`${item.tenantName} được dùng thử đến hết ngày ${formatDate(endsOn)}.`);
    onChanged();
  }

  return (
    <div className="flex items-center justify-end gap-1">
      {canRecord ? <IconButton icon="wallet" label="Ghi thu" onClick={() => setTask("pay")} /> : null}
      {canBill ? <IconButton icon="bell" label="Nhắc phí" onClick={() => setTask("remind")} /> : null}
      {canExtend ? <IconButton icon="plus" label={`Thêm ${EXTRA_DAYS} ngày thử`} onClick={() => setExtendTo(extendedTrialEnd(item.endsOn))} /> : null}
      {extendTo ? (
        <ConfirmDialog title={`Cho thêm dùng thử: ${item.tenantName}`} confirmLabel="Cho thêm" onCancel={() => setExtendTo(undefined)} onConfirm={() => extend(extendTo)}>
          Trung tâm được dùng thử đến hết ngày {formatDate(extendTo)}. Thao tác này thay thuê bao hiện tại.
        </ConfirmDialog>
      ) : null}
      {task ? <BillingDialog task={task} tenantId={item.tenantId} tenantName={item.tenantName} onClose={() => setTask(undefined)} onPaid={onChanged} /> : null}
    </div>
  );
}
