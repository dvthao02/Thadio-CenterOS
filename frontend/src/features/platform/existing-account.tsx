"use client";

import { useState } from "react";

import { ApiError } from "@/lib/api-error";

/**
 * Máy chủ từ chối khi email hoặc số điện thoại đã có tài khoản (`ACCOUNT_EXISTS`, kèm tên người đó). Lúc đó mới hiện ô xác nhận;
 * đổi sang số khác thì ô xác nhận mất hiệu lực.
 */
export function useExistingAccount(identifier: string) {
  const current = identifier.trim();
  const [askedFor, setAskedFor] = useState<string>();
  const [isChecked, setIsChecked] = useState(false);
  const isAsked = askedFor === current;

  return {
    /** Phần thêm vào request: chỉ có khi người dùng đã tích cho đúng số đang nhập. */
    request: isAsked && isChecked ? { useExistingAccount: true } : {},
    note(error: unknown) {
      if (error instanceof ApiError && error.code === "ACCOUNT_EXISTS") {
        setAskedFor(current);
        setIsChecked(false);
      }
    },
    field: isAsked ? (
      <label className="mt-3 flex items-center gap-2 text-sm font-semibold">
        <input type="checkbox" checked={isChecked} onChange={(event) => setIsChecked(event.target.checked)} />
        Dùng tài khoản này (đúng là cùng một người)
      </label>
    ) : null,
  };
}
