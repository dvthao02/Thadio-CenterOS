"use client";

import { useEffect, useState } from "react";

import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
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

export function SubscriptionBanner() {
  const [subscription, setSubscription] = useState<TenantSubscriptionUsage>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    let mounted = true;
    const timer = setTimeout(() => {
      const tenantId = getSelectedTenantId();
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
  }, []);

  if (isLoading) return <div className="mb-5"><Spinner label="Đang tải thông tin gói dịch vụ" /></div>;
  if (error) return <Alert className="mb-5" tone="danger">Không tải được thông tin gói dịch vụ. Các chức năng khác vẫn có thể sử dụng.</Alert>;
  if (!subscription) return null;

  const isTrialWarning = subscription.state === "TRIAL" && subscription.daysLeft !== null && subscription.daysLeft <= 7;
  const studentLimit = subscription.studentLimit;
  const progress = studentLimit !== null && studentLimit > 0
    ? Math.min(100, Math.round((subscription.activeStudents / studentLimit) * 100))
    : 0;

  return (
    <Alert className="mb-5" tone={isTrialWarning || subscription.state === "EXPIRED" ? "danger" : "info"}>
      <div className="flex flex-wrap items-center justify-between gap-2"><strong>{stateMessage(subscription)}</strong>{studentLimit !== null ? <span>{subscription.activeStudents}/{studentLimit} học viên</span> : null}</div>
      {studentLimit !== null ? <div className="mt-2 h-2 overflow-hidden rounded-full bg-white/80" role="progressbar" aria-label="Mức sử dụng hạn mức học viên" aria-valuemin={0} aria-valuemax={studentLimit} aria-valuenow={Math.min(subscription.activeStudents, studentLimit)} aria-valuetext={`${subscription.activeStudents}/${studentLimit} học viên`}><div className="h-full rounded-full bg-cyan-800" style={{ width: `${progress}%` }} /></div> : null}
    </Alert>
  );
}
