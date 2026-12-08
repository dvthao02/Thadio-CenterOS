"use client";

import Link from "next/link";
import { useState } from "react";

import { Badge } from "@/components/ui/badge";
import { Button, buttonClass } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { PLATFORM_BILLING_READ, PLATFORM_BILLING_RECORD } from "@/types/auth";
import type { TenantListItem } from "@/types/tenant";

import { BillingDialog, type BillingTask } from "./billing-dialogs";
import { usePlatformPermission } from "./platform-access";
import { statusTone, TENANT_STATUS_LABELS } from "./tenant-presenter";
import { UsageCard } from "./usage-card";

/** Xem nhanh một trung tâm ngay trên danh sách. Việc nhiều bước thì mở hồ sơ đầy đủ. */
export function TenantQuickView({ tenant, plan, owner, onClose, onChanged }: {
  tenant: TenantListItem;
  plan: string;
  owner: string;
  onClose: () => void;
  onChanged: () => void;
}) {
  const canBill = usePlatformPermission(PLATFORM_BILLING_READ);
  const canRecord = usePlatformPermission(PLATFORM_BILLING_RECORD);
  const [task, setTask] = useState<BillingTask>();

  // Mỗi lúc một ngăn: đang ghi thu hoặc nhắc phí thì thay chỗ phần xem nhanh.
  if (task) return <BillingDialog task={task} tenantId={tenant.id} tenantName={tenant.name} onClose={() => setTask(undefined)} onPaid={onChanged} />;

  return (
    <Dialog title={tenant.name} onClose={onClose}>
      <p className="flex flex-wrap items-center gap-2 text-sm"><Badge tone={statusTone(tenant.status)}>{TENANT_STATUS_LABELS[tenant.status]}</Badge><span className="text-muted">{tenant.slug}</span></p>
      <dl className="my-3 grid gap-3 sm:grid-cols-2">
        <div><dt className="text-sm text-muted">Chủ</dt><dd className="font-semibold">{owner}</dd></div>
        <div><dt className="text-sm text-muted">Gói</dt><dd className="font-semibold">{plan}</dd></div>
      </dl>
      <UsageCard tenantId={tenant.id} />
      <div className="mt-4 flex flex-wrap gap-2">
        <Link className={buttonClass("primary")} href={`/platform/tenants/${tenant.id}`}>Mở hồ sơ đầy đủ</Link>
        {canRecord && tenant.status !== "ARCHIVED" ? <Button variant="secondary" onClick={() => setTask("pay")}>Ghi thu</Button> : null}
        {canBill && tenant.status !== "ARCHIVED" ? <Button variant="secondary" onClick={() => setTask("remind")}>Nhắc phí</Button> : null}
      </div>
    </Dialog>
  );
}
