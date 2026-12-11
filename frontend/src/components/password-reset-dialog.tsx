"use client";

import { type FormEvent, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { EMPTY_CONFIRMATION, IdentityFields, toConfirmation } from "@/components/identity-fields";
import { OneTimeLink } from "@/components/one-time-link";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import type { IdentityConfirmation, PasswordLink } from "@/types/tenant";

/** Trung tâm cấp lại mật khẩu: người cấp nhập lại mật khẩu của mình, rồi gửi link cho đúng người. */
export function PasswordResetDialog({ name, recipient, issue, onClose }: {
  name: string;
  recipient: "management" | "learning";
  issue: (confirmation: IdentityConfirmation) => Promise<PasswordLink>;
  onClose: () => void;
}) {
  const [confirmation, setConfirmation] = useState(EMPTY_CONFIRMATION);
  const [link, setLink] = useState<PasswordLink>();
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setIsSubmitting(true);
    setError(undefined);
    try {
      setLink(await issue(toConfirmation(confirmation)));
      setConfirmation(EMPTY_CONFIRMATION);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog variant="center" title={`Cấp lại mật khẩu cho ${name}`} onClose={onClose}>
      {link ? (
        <>
          <p className="text-sm">Gửi link này cho {name} qua Zalo hoặc tin nhắn. Mở link để đặt mật khẩu mới.</p>
          <OneTimeLink link={link} name={name} recipient={recipient} />
        </>
      ) : (
        <form onSubmit={submit}>
          <Alert>Ai có link sẽ đặt được mật khẩu mới cho {name}. Chỉ làm khi chính người đó yêu cầu.</Alert>
          <IdentityFields id="password-reset" value={confirmation} onChange={setConfirmation} disabled={isSubmitting} />
          <div className="mt-3 flex gap-2">
            <Button type="submit" icon="key" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo link"}</Button>
            <Button variant="secondary" disabled={isSubmitting} onClick={onClose}>Hủy</Button>
          </div>
        </form>
      )}
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
    </Dialog>
  );
}
