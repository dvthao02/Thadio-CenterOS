"use client";

import { type ReactNode, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";

import { Button } from "./button";
import { Dialog } from "./dialog";

/** Hỏi lại trước một thao tác: nêu hậu quả, lỗi hiện ngay trong hộp. Cha chỉ render khi đang hỏi và đóng hộp trong `onConfirm`. */
export function ConfirmDialog({ title, confirmLabel, tone = "primary", isBlocked = false, onConfirm, onCancel, children }: {
  title: ReactNode;
  confirmLabel: string;
  tone?: "primary" | "danger";
  isBlocked?: boolean;
  onConfirm: () => Promise<void> | void;
  onCancel: () => void;
  children: ReactNode;
}) {
  const [error, setError] = useState<unknown>();
  const [isBusy, setIsBusy] = useState(false);

  async function confirm() {
    setError(undefined);
    setIsBusy(true);
    try {
      await onConfirm();
    } catch (failure) {
      setError(failure);
    } finally {
      setIsBusy(false);
    }
  }

  return (
    <Dialog variant="center" title={title} onClose={() => { if (!isBusy) onCancel(); }}>
      <div className="text-sm">{children}</div>
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
      <div className="mt-4 flex flex-wrap gap-3">
        <Button variant={tone} icon={tone === "danger" ? undefined : "done"} disabled={isBusy || isBlocked} onClick={() => void confirm()}>{isBusy ? "Đang xử lý…" : confirmLabel}</Button>
        <Button variant="secondary" disabled={isBusy} onClick={onCancel}>Không</Button>
      </div>
    </Dialog>
  );
}
