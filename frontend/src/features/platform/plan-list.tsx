"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatVndAmount } from "@/lib/utils";
import { listSubscriptionPlans } from "@/services/tenant-service";
import { PLATFORM_TENANT_READ } from "@/types/auth";
import type { SubscriptionPlan } from "@/types/tenant";

import { usePlatformPermission } from "./platform-access";
import { studentLimitLabel } from "./subscription-presenter";

export function PlanList() {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const [plans, setPlans] = useState<SubscriptionPlan[]>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canView) return;
    listSubscriptionPlans().then(setPlans).catch(setError);
  }, [canView]);

  if (!canView) return <Alert>Tài khoản không có quyền xem gói dịch vụ.</Alert>;

  return (
    <div>
      <PageHeader title="Gói dịch vụ" meta={plans ? `${plans.length} gói` : undefined} />
      <Alert className="mb-3">
        Giá là giá tham khảo, tiền thuê bao đang thu thủ công. Đổi gói cho từng trung tâm ở trang chi tiết trung tâm. Hết hạn hoặc ngừng thì trung tâm về gói Miễn phí, dữ liệu giữ nguyên.
      </Alert>
      {error ? <ErrorNotice error={error} /> : null}
      {!plans && !error ? <Spinner label="Đang tải gói dịch vụ" /> : null}
      {plans?.length ? (
        <div className="ui-table-wrap">
          <table className="ui-table">
            <thead>
              <tr><th>Gói</th><th>Giá mỗi tháng</th><th>Giới hạn học viên</th></tr>
            </thead>
            <tbody>
              {plans.map((plan) => (
                <tr key={plan.code}>
                  <td><span className="block font-semibold">{plan.name}</span><span className="text-muted">{plan.code}</span></td>
                  <td>{formatVndAmount(plan.monthlyPrice)}</td>
                  <td>{studentLimitLabel(plan.studentLimit)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
    </div>
  );
}
