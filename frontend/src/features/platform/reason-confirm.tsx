"use client";

import { type ReactNode, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import type { ReasonCode } from "@/types/tenant";

/** Khung xác nhận cho thao tác ngay trên danh sách: nói rõ hậu quả, bắt chọn lý do (ghi vào nhật ký). */
export function ReasonConfirm({ title, children, reasons, onConfirm, onCancel }: {
  title: string;
  children: ReactNode;
  reasons: { value: ReasonCode; label: string }[];
  onConfirm: (reason: ReasonCode) => Promise<void>;
  onCancel: () => void;
}) {
  const [reason, setReason] = useState<ReasonCode>(reasons[0].value);
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function confirm() {
    setError(undefined);
    setIsSubmitting(true);
    try {
      await onConfirm(reason);
    } catch (failure) {
      setError(failure);
      setIsSubmitting(false);
    }
  }

  return (
    <Card className="mt-3 p-4" >
      <section aria-label={title}>
        <h2>{title}</h2>
        <p className="mt-1 text-sm">{children}</p>
        <label htmlFor="row-reason" className="mt-3 block text-sm font-semibold">Lý do</label>
        <select id="row-reason" className="mt-1 w-full sm:max-w-md" value={reason} onChange={(event) => setReason(event.target.value as ReasonCode)} disabled={isSubmitting}>
          {reasons.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
        </select>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-3 flex gap-2">
          <Button disabled={isSubmitting} onClick={() => void confirm()}>{isSubmitting ? "Đang xử lý…" : "Xác nhận"}</Button>
          <Button variant="secondary" disabled={isSubmitting} onClick={onCancel}>Hủy</Button>
        </div>
      </section>
    </Card>
  );
}
