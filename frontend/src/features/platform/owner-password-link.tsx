"use client";

import { useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { issuePasswordLink } from "@/services/tenant-service";
import type { PasswordLink } from "@/types/tenant";

import { OneTimeLink } from "./one-time-link";

export function OwnerPasswordLink({ userId, name }: { userId: string; name: string }) {
  const [isConfirming, setIsConfirming] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [link, setLink] = useState<PasswordLink>();
  const [error, setError] = useState<unknown>();

  async function issue() {
    setIsSubmitting(true);
    setError(undefined);
    try {
      setLink(await issuePasswordLink(userId));
      setIsConfirming(false);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (link) return <OneTimeLink link={link} name={name} />;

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
