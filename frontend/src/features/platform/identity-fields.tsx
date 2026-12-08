"use client";

import { Input } from "@/components/ui/input";
import type { IdentityConfirmation } from "@/types/tenant";

export const EMPTY_CONFIRMATION: IdentityConfirmation = { password: "", mfaCode: "" };

/** Bỏ ô mã trống trước khi gửi. */
export function toConfirmation(value: IdentityConfirmation): IdentityConfirmation {
  const mfaCode = value.mfaCode?.trim();
  return mfaCode ? { password: value.password, mfaCode } : { password: value.password };
}

export function IdentityFields({ id, value, onChange, disabled }: { id: string; value: IdentityConfirmation; onChange: (value: IdentityConfirmation) => void; disabled?: boolean }) {
  return (
    <div className="mt-3 grid gap-3 sm:grid-cols-2">
      <div>
        <label htmlFor={`${id}-password`} className="mb-1 block text-sm font-semibold">Nhập lại mật khẩu của bạn</label>
        <Input id={`${id}-password`} type="password" autoComplete="current-password" required maxLength={200} value={value.password} onChange={(event) => onChange({ ...value, password: event.target.value })} disabled={disabled} />
      </div>
      <div>
        <label htmlFor={`${id}-mfa`} className="mb-1 block text-sm font-semibold">Mã xác thực hai lớp (nếu đã bật)</label>
        <Input id={`${id}-mfa`} inputMode="numeric" autoComplete="one-time-code" maxLength={32} value={value.mfaCode ?? ""} onChange={(event) => onChange({ ...value, mfaCode: event.target.value })} disabled={disabled} />
      </div>
    </div>
  );
}
