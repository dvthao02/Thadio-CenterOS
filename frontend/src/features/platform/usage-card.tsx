"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Card } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { formatDateTime } from "@/lib/utils";
import { getTenantUsage } from "@/services/care-service";
import type { TenantUsage } from "@/types/care";

/** Mức dùng của một trung tâm. Chỉ là con số tổng: quản trị không mở được hồ sơ học viên. */
export function UsageCard({ tenantId }: { tenantId: string }) {
  const [usage, setUsage] = useState<TenantUsage>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    let isCurrent = true;
    getTenantUsage(tenantId)
      .then((value) => { if (isCurrent) setUsage(value); })
      .catch((failure: unknown) => { if (isCurrent) setError(failure); });
    return () => { isCurrent = false; };
  }, [tenantId]);

  const { activeStudents, studentLimit } = usage ?? { activeStudents: null, studentLimit: null };
  const percent = activeStudents !== null && studentLimit ? Math.min(100, Math.round((activeStudents / studentLimit) * 100)) : null;

  return (
    <Card className="p-4">
      <h2>Mức dùng</h2>
      {error ? <div className="mt-2"><ErrorNotice error={error} /></div> : null}
      {!usage && !error ? <Spinner label="Đang tải mức dùng" /> : null}
      {usage ? (
        <dl className="mt-3 grid gap-3 sm:grid-cols-3">
          <div>
            <dt className="text-sm text-muted">Học viên đang học</dt>
            <dd className="mt-1 text-2xl font-semibold">
              {activeStudents === null ? "—" : activeStudents}
              <span className="text-sm font-normal text-muted"> / {studentLimit ?? "không giới hạn"}</span>
            </dd>
            {percent !== null ? <div className="ui-meter mt-2" role="meter" aria-label="Học viên so với hạn mức" aria-valuemin={0} aria-valuemax={100} aria-valuenow={percent}><span style={{ width: `${percent}%` }} /></div> : null}
            {percent !== null && percent >= 90 ? <p className="mt-1 text-sm text-warning">Sắp chạm hạn mức gói {usage.planName}.</p> : null}
            {activeStudents === null ? <p className="mt-1 text-xs text-muted">Chỉ đếm được khi trung tâm đang hoạt động và dữ liệu đọc được.</p> : null}
          </div>
          <div>
            <dt className="text-sm text-muted">Người đang có quyền vào</dt>
            <dd className="mt-1 text-2xl font-semibold">{usage.activeMembers}</dd>
          </div>
          <div>
            <dt className="text-sm text-muted">Đăng nhập gần nhất</dt>
            <dd className="mt-1 font-semibold">{usage.lastSignInAt ? formatDateTime(usage.lastSignInAt) : "Chưa ai đăng nhập"}</dd>
          </div>
        </dl>
      ) : null}
    </Card>
  );
}
