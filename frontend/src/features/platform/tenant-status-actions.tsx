"use client";

import { useState } from "react";

import { IconButton } from "@/components/ui/button";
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
  suspend: { label: "Tạm khóa", icon: "lock", done: "Đã tạm khóa trung tâm.", effect: "Mọi người của trung tâm mất quyền truy cập ngay. Dữ liệu giữ nguyên." },
  reactivate: { label: "Kích hoạt lại", icon: "unlock", done: "Đã mở lại trung tâm.", effect: "Người của trung tâm đăng nhập và làm việc lại được." },
  archive: { label: "Lưu trữ", icon: "archive", done: "Đã lưu trữ trung tâm.", effect: "Trung tâm ngừng hoạt động hẳn và không mở lại được từ màn này. Dữ liệu vẫn được giữ." },
} as const;

type StatusAction = keyof typeof ACTIONS;

/** Đổi trạng thái trung tâm bằng biểu tượng trên đầu hồ sơ: nêu hậu quả và bắt chọn lý do trước khi làm. */
export function TenantStatusActions({ tenant, onChanged, onError }: { tenant: TenantDetail; onChanged: (tenant: TenantDetail) => void; onError: (error: unknown) => void }) {
  const notify = useToast();
  const [confirming, setConfirming] = useState<StatusAction>();
  const [isRetrying, setIsRetrying] = useState(false);

  const available: StatusAction[] = [
    ...(tenant.status === "ACTIVE" ? ["suspend" as const] : []),
    ...(tenant.status === "SUSPENDED" ? ["reactivate" as const] : []),
    ...(["ACTIVE", "SUSPENDED", "FAILED"].includes(tenant.status) ? ["archive" as const] : []),
  ];

  async function retry() {
    onError(undefined);
    setIsRetrying(true);
    try {
      onChanged(await retryProvision(tenant.id));
      notify("Đã yêu cầu tạo lại dữ liệu.");
    } catch (failure) {
      onError(failure);
    } finally {
      setIsRetrying(false);
    }
  }

  return (
    <>
      {tenant.status === "FAILED" ? <IconButton icon="refresh" label="Thử lại provisioning" variant="secondary" disabled={isRetrying} onClick={() => void retry()} /> : null}
      {available.map((action) => (
        <IconButton key={action} icon={ACTIONS[action].icon} label={ACTIONS[action].label} variant={action === "archive" ? "danger" : "secondary"} onClick={() => setConfirming(action)} />
      ))}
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
    </>
  );
}
