"use client";

import { Dialog } from "@/components/ui/dialog";
import { useToast } from "@/components/ui/toast";
import { formatDate, formatVndAmount } from "@/lib/utils";

import { FeeReminderPanel } from "./fee-reminder-panel";
import { RecordPaymentForm } from "./record-payment-form";

export type BillingTask = "pay" | "remind";

/** Ghi thu hoặc soạn tin nhắc phí trong ngăn trượt, không rời danh sách đang xem. */
export function BillingDialog({ task, tenantId, tenantName, onClose, onPaid }: {
  task: BillingTask;
  tenantId: string;
  tenantName: string;
  onClose: () => void;
  onPaid: () => void;
}) {
  const notify = useToast();
  return (
    <Dialog title={`${task === "pay" ? "Ghi thu" : "Nhắc phí"}: ${tenantName}`} onClose={onClose}>
      {task === "remind" ? <FeeReminderPanel tenantId={tenantId} /> : (
        <RecordPaymentForm
          tenantId={tenantId}
          onSaved={(payment) => {
            notify(`Đã ghi thu ${formatVndAmount(payment.amount)} của ${payment.tenantName}${payment.endsOn ? `, dùng đến hết ngày ${formatDate(payment.endsOn)}` : ""}.`);
            onClose();
            onPaid();
          }}
        />
      )}
    </Dialog>
  );
}
