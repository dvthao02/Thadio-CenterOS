"use client";

import { useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { useToast } from "@/components/ui/toast";
import { changeTenantStatus, retryProvision } from "@/services/tenant-service";
import type { ReasonCode, TenantDetail } from "@/types/tenant";

import { ReasonConfirm } from "./reason-confirm";

const REASONS: { value: ReasonCode; label: string }[] = [
  { value: "REQUESTED_BY_OWNER", label: "Theo yêu cầu của chủ trung tâm" },
  { value: "NON_PAYMENT", label: "Chưa thanh toán dịch vụ" },
  { value: "POLICY_VIOLATION", label: "Vi phạm chính sách" },
  { value: "OTHER", label: "Lý do khác" },
];

const ACTIONS = {
  suspend: { label: "Tạm khóa", done: "Đã tạm khóa trung tâm.", effect: "Mọi người của trung tâm mất quyền truy cập ngay. Dữ liệu giữ nguyên." },
  reactivate: { label: "Kích hoạt lại", done: "Đã mở lại trung tâm.", effect: "Người của trung tâm đăng nhập và làm việc lại được." },
  archive: { label: "Lưu trữ", done: "Đã lưu trữ trung tâm.", effect: "Trung tâm ngừng hoạt động hẳn và không mở lại được từ màn này. Dữ liệu vẫn được giữ." },
} as const;

type StatusAction = keyof typeof ACTIONS;

/** Đổi trạng thái trung tâm: nêu hậu quả và bắt chọn lý do trước khi làm. */
export function TenantStatusActions({ tenant, onChanged }: { tenant: TenantDetail; onChanged: (tenant: TenantDetail) => void }) {
  const notify = useToast();
  const [confirming, setConfirming] = useState<StatusAction>();
  const [error, setError] = useState<unknown>();
  const [isRetrying, setIsRetrying] = useState(false);

  const available: StatusAction[] = [
    ...(tenant.status === "ACTIVE" ? ["suspend" as const] : []),
    ...(tenant.status === "SUSPENDED" ? ["reactivate" as const] : []),
    ...(["ACTIVE", "SUSPENDED", "FAILED"].includes(tenant.status) ? ["archive" as const] : []),
  ];

  async function retry() {
    setError(undefined);
    setIsRetrying(true);
    try {
      onChanged(await retryProvision(tenant.id));
      notify("Đã yêu cầu tạo lại dữ liệu.");
    } catch (failure) {
      setError(failure);
    } finally {
      setIsRetrying(false);
    }
  }

  return (
    <Card className="p-4">
      <h2>Thao tác quản trị</h2>
      <p className="mt-1 text-sm text-muted">Mọi thay đổi trạng thái được kiểm quyền và ghi nhật ký.</p>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-3 flex flex-wrap gap-3">
        {available.map((action) => (
          <Button key={action} variant={action === "archive" ? "danger" : "secondary"} onClick={() => setConfirming(action)}>{ACTIONS[action].label}</Button>
        ))}
        {tenant.status === "FAILED" ? <Button variant="secondary" disabled={isRetrying} onClick={() => void retry()}>Thử lại provisioning</Button> : null}
        {!available.length && tenant.status !== "FAILED" ? <p className="text-sm text-muted">Không có thao tác nào ở trạng thái này.</p> : null}
      </div>
      {confirming ? (
        <ReasonConfirm
          key={confirming}
          title={`${ACTIONS[confirming].label}: ${tenant.name}`}
          reasons={REASONS}
          onCancel={() => setConfirming(undefined)}
          onConfirm={async (reason) => {
            onChanged(await changeTenantStatus(tenant.id, confirming, reason));
            notify(ACTIONS[confirming].done);
            setConfirming(undefined);
          }}
        >
          {ACTIONS[confirming].effect}
        </ReasonConfirm>
      ) : null}
    </Card>
  );
}
