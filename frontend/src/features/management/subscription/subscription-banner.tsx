"use client";

import { useEffect, useState } from "react";

import { Alert } from "@/components/ui/alert";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { getTenantSubscriptionUsage } from "@/services/tenant-service";
import type { TenantSubscriptionUsage } from "@/types/tenant";

function stateMessage(subscription: TenantSubscriptionUsage): string {
  switch (subscription.state) {
    case "TRIAL":
      return `Dùng thử còn ${subscription.daysLeft ?? 0} ngày`;
    case "EXPIRED":
      return "Gói đã hết hạn — đang dùng hạn mức gói miễn phí";
    case "ACTIVE":
      return `Gói ${subscription.planName} đang hoạt động`;
    default:
      return `Đang dùng gói ${subscription.planName}`;
  }
}

export interface SubscriptionUsageState {
  subscription?: TenantSubscriptionUsage;
  error?: unknown;
  isLoading: boolean;
}

export function useSubscriptionUsage(tenantId?: string): SubscriptionUsageState {
  const [subscription, setSubscription] = useState<TenantSubscriptionUsage>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    let mounted = true;
    const timer = setTimeout(() => {
      if (mounted) {
        setSubscription(undefined);
        setError(undefined);
        setIsLoading(true);
      }
      if (!tenantId) {
        if (mounted) setIsLoading(false);
        return;
      }
      getTenantSubscriptionUsage(tenantId)
        .then((value) => { if (mounted) setSubscription(value); })
        .catch((reason: unknown) => {
          if (mounted && !(reason instanceof ApiError && reason.status === 403)) setError(reason);
        })
        .finally(() => { if (mounted) setIsLoading(false); });
    }, 0);
    return () => { mounted = false; clearTimeout(timer); };
  }, [tenantId]);

  return { subscription, error, isLoading };
}

export function SubscriptionChip({ subscription }: { subscription?: TenantSubscriptionUsage }) {
  if (!subscription) return null;
  const usage = subscription.studentLimit === null ? null : `${subscription.activeStudents}/${subscription.studentLimit} học viên`;
  return <span className="ui-topbar__plan" title={`${stateMessage(subscription)}${usage ? ` · ${usage}` : ""}`}><strong>{subscription.planName}</strong>{usage ? <small>{usage}</small> : null}</span>;
}

export function SubscriptionBanner({ usage }: { usage?: SubscriptionUsageState } = {}) {
  const internal = useSubscriptionUsage(usage ? undefined : getSelectedTenantId() ?? undefined);
  const { subscription, error, isLoading } = usage ?? internal;

  if (isLoading) return null;
  if (error) return <Alert tone="danger">Không tải được thông tin gói dịch vụ. Các chức năng khác vẫn có thể sử dụng.</Alert>;
  if (!subscription) return null;

  const isTrialWarning = subscription.state === "TRIAL" && subscription.daysLeft !== null && subscription.daysLeft <= 7;
  const studentLimit = subscription.studentLimit;
  const isAtLimit = studentLimit !== null && subscription.activeStudents >= studentLimit;
  if (!isTrialWarning && subscription.state !== "EXPIRED" && !isAtLimit) return null;
  const progress = studentLimit !== null && studentLimit > 0
    ? Math.min(100, Math.round((subscription.activeStudents / studentLimit) * 100))
    : 0;

  return (
    <Alert tone={subscription.state === "EXPIRED" || (studentLimit !== null && subscription.activeStudents > studentLimit) ? "danger" : "warning"}>
      <div className="flex flex-wrap items-center justify-between gap-2"><strong>{subscription.state === "EXPIRED" ? stateMessage(subscription) : isAtLimit ? "Đã chạm hạn mức học viên" : stateMessage(subscription)}</strong>{studentLimit !== null ? <span>{subscription.activeStudents}/{studentLimit} học viên</span> : null}</div>
      {studentLimit !== null ? <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-surface" role="progressbar" aria-label="Mức sử dụng hạn mức học viên" aria-valuemin={0} aria-valuemax={studentLimit} aria-valuenow={Math.min(subscription.activeStudents, studentLimit)} aria-valuetext={`${subscription.activeStudents}/${studentLimit} học viên`}><div className="h-full rounded-full bg-primary" style={{ width: `${progress}%` }} /></div> : null}
    </Alert>
  );
}
