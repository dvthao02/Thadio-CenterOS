"use client";

import { useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { passwordLinkUrl } from "@/lib/portal";
import { formatDateTime } from "@/lib/utils";
import { issuePasswordLink } from "@/services/tenant-service";

export function OwnerPasswordLink({ userId, name }: { userId: string; name: string }) {
  const [isConfirming, setIsConfirming] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [link, setLink] = useState<{ url: string; expiresAt: string }>();
  const [message, setMessage] = useState("");
  const [error, setError] = useState<unknown>();

  async function issue() {
    setIsSubmitting(true);
    setError(undefined);
    setMessage("");
    try {
      const issued = await issuePasswordLink(userId);
      setLink({ url: passwordLinkUrl(window.location.origin, issued.token), expiresAt: issued.expiresAt });
      setIsConfirming(false);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  async function copy() {
    if (!link) return;
    try {
      await navigator.clipboard.writeText(link.url);
      setMessage("Đã chép link.");
    } catch {
      setMessage("Không chép tự động được. Hãy bôi đen link và chép tay.");
    }
  }

  if (link) {
    return (
      <div className="mt-2">
        <div className="flex gap-2">
          <Input aria-label={`Link đặt mật khẩu của ${name}`} readOnly value={link.url} onFocus={(event) => event.currentTarget.select()} />
          <Button variant="secondary" onClick={() => void copy()}>Chép</Button>
        </div>
        <p className="mt-1 text-xs text-muted">Dùng một lần, hết hạn {formatDateTime(link.expiresAt)}. Link chỉ hiện lần này; chỉ gửi cho đúng người.</p>
        {message ? <p className="mt-1 text-xs" role="status">{message}</p> : null}
      </div>
    );
  }

  return (
    <div className="mt-2">
      {isConfirming ? (
        <>
          <Alert>Ai có link sẽ đặt được mật khẩu mới cho {name}. Hãy chắc chắn chính chủ đang yêu cầu. Link cũ (nếu có) sẽ hết dùng được.</Alert>
          <div className="mt-2 flex gap-2">
            <Button disabled={isSubmitting} onClick={() => void issue()}>{isSubmitting ? "Đang tạo…" : "Xác nhận tạo link"}</Button>
            <Button variant="secondary" disabled={isSubmitting} onClick={() => setIsConfirming(false)}>Hủy</Button>
          </div>
        </>
      ) : (
        <Button variant="secondary" onClick={() => setIsConfirming(true)}>Tạo link đặt mật khẩu</Button>
      )}
      {error ? <div className="mt-2"><ErrorNotice error={error} /></div> : null}
    </div>
  );
}
