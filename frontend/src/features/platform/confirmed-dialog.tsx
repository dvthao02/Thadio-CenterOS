"use client";

import { type FormEvent, type ReactNode, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import type { IdentityConfirmation } from "@/types/tenant";

import { EMPTY_CONFIRMATION, IdentityFields, toConfirmation } from "@/components/identity-fields";

/** Hộp xác nhận cho việc đổi quyền: nêu hậu quả, bắt nhập lại mật khẩu, lỗi hiện ngay trong hộp. */
export function ConfirmedDialog({ title, confirmLabel, tone = "primary", onConfirm, onClose, children }: {
  title: ReactNode;
  confirmLabel: string;
  tone?: "primary" | "danger";
  onConfirm: (confirmation: IdentityConfirmation) => Promise<void>;
  onClose: () => void;
  children: ReactNode;
}) {
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [error, setError] = useState<unknown>();
  const [isBusy, setIsBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(undefined);
    setIsBusy(true);
    try {
      await onConfirm(toConfirmation(confirmation));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsBusy(false);
    }
  }

  return (
    <Dialog variant="center" title={title} onClose={() => { if (!isBusy) onClose(); }}>
      <form onSubmit={submit}>
        <div className="text-sm">{children}</div>
        <IdentityFields id="confirmed" value={confirmation} onChange={setConfirmation} disabled={isBusy} />
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        <div className="mt-4 flex flex-wrap gap-3">
          <Button type="submit" variant={tone} disabled={isBusy}>{isBusy ? "Đang xử lý…" : confirmLabel}</Button>
          <Button variant="secondary" disabled={isBusy} onClick={onClose}>Không</Button>
        </div>
      </form>
    </Dialog>
  );
}

export function RoleNameField({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  return (
    <div className="mt-3">
      <label htmlFor="role-name" className="mb-1 block text-sm font-semibold">Tên vai</label>
      <Input id="role-name" required maxLength={60} value={value} onChange={(event) => onChange(event.target.value)} />
    </div>
  );
}
