"use client";

import { useState } from "react";

import { IconButton } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { passwordLinkUrl } from "@/lib/portal";
import { formatDateTime } from "@/lib/utils";
import type { PasswordLink } from "@/types/tenant";

/** Link đặt mật khẩu chỉ hiện đúng một lần: người vận hành chép và gửi cho đúng người. */
export function OneTimeLink({ link, name, recipient }: { link: PasswordLink; name: string; recipient?: "management" | "learning" }) {
  const [message, setMessage] = useState("");
  const url = passwordLinkUrl(window.location.origin, link.token, recipient);

  async function copy() {
    try {
      await navigator.clipboard.writeText(url);
      setMessage("Đã chép link.");
    } catch {
      setMessage("Không chép tự động được. Hãy bôi đen link và chép tay.");
    }
  }

  return (
    <div className="mt-2">
      <div className="flex gap-2">
        <Input aria-label={`Link đặt mật khẩu của ${name}`} readOnly value={url} onFocus={(event) => event.currentTarget.select()} />
        <IconButton icon="copy" label="Chép" variant="secondary" size="md" onClick={() => void copy()} />
      </div>
      <p className="mt-1 text-xs text-muted">Dùng một lần, hết hạn {formatDateTime(link.expiresAt)}. Link chỉ hiện lần này; chỉ gửi cho đúng người.</p>
      {message ? <p className="mt-1 text-xs" role="status">{message}</p> : null}
    </div>
  );
}
